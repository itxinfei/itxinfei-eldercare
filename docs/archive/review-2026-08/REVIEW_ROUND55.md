# 第五十五轮审查结果（设备管理与IoT数据消费系统 + 预约来访与餐饮管理系统深度审计）

> 本轮重点：设备数据消费服务（DeviceDataServiceImpl）、阿里云IoT AMQP客户端（AmqpClient）、来访服务（VisitServiceImpl）、预约服务（ReservationServiceImpl）、菜品服务（DishServiceImpl）、点餐服务（DiningOrderServiceImpl）的IDOR防护、并发安全、事务边界、金额计算、消息消费幂等性。

---

## 一、设备数据消费服务模块审计

### 1.1 设备数据服务概览

**文件**：`DeviceDataServiceImpl.java`（94行）

**核心方法**：
- `createDeviceData` - 创建设备数据
- `readDeviceData` - 读取设备数据
- `updateDeviceData` - 更新设备数据
- `deleteDeviceData` - 删除设备数据
- `getDeviceDataPage` - 分页查询设备数据
- `getDeviceWeekDataPage` - 周数据分页查询

### 1.2 设备数据服务IDOR防护缺失

**文件**：`DeviceDataServiceImpl.java:50-79`

```java
@Override
public DeviceDataVo readDeviceData(Long id) {
    DeviceData deviceData = deviceDataMapper.selectByPrimaryKey(id);
    if (deviceData == null) {
        return null;
    }
    return BeanUtil.toBean(deviceData, com.zzyl.vo.DeviceDataVo.class);
}

@Override
public void updateDeviceData(Long id, DeviceDataDto deviceDataDto) {
    DeviceData deviceData = BeanUtil.toBean(deviceDataDto, DeviceData.class);
    //从当前线程中获取用户数据
    String subject = UserThreadLocal.getSubject();
    if (cn.hutool.core.util.StrUtil.isNotBlank(subject)) {
        User user = JSON.parseObject(subject, User.class);
        if (user != null) {
            deviceData.setProcessor(user.getRealName());
        }
    }
    deviceData.setStatus("3");  // 魔法数字
    deviceData.setId(id);
    deviceDataMapper.updateByPrimaryKeySelective(deviceData);
}

@Override
public void deleteDeviceData(Long id) {
    deviceDataMapper.deleteByPrimaryKey(id);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **readDeviceData 无IDOR防护** | 任何人可读取任意设备数据（含老人健康数据隐私） | 添加归属校验或管理员权限校验 |
| 2 | **updateDeviceData 无IDOR防护** | 任何人可更新任意设备数据 | 添加归属校验或管理员权限校验 |
| 3 | **deleteDeviceData 无IDOR防护** | 任何人可删除任意设备数据 | 添加归属校验或管理员权限校验 |
| 4 | **updateDeviceData 硬编码 status="3"** | 魔法数字，可读性差 | 抽取为常量 `DeviceDataStatus.PROCESSED` |

### 1.3 设备数据创建防御

**文件**：`DeviceDataServiceImpl.java:42-48`

```java
@Override
public void createDeviceData(DeviceDataDto deviceDataDto) {
    // 修改点：防御 null 入参，避免 BeanUtil.toBean(null) 产生的空实体直接落库
    if (deviceDataDto == null) {
        throw new com.zzyl.exception.BaseException("设备数据不能为空");
    }
    deviceDataMapper.insert(BeanUtil.toBean(deviceDataDto, DeviceData.class));
}
```

**设计亮点**：
- ✅ **null防御**：防止空实体直接落库

---

## 二、阿里云IoT AMQP客户端模块审计

### 2.1 AMQP客户端概览

**文件**：`AmqpClient.java`（513行）

**核心功能**：
- `start` - 启动AMQP客户端（4个连接）
- `messageListener` - 消息监听器
- `processMessage` - 消息处理设备
- `alertFilter` - 告警过滤（含沉默周期、持续周期、采样聚合）
- `parseSilentMinutes` - 安全解析沉默周期

### 2.2 消息消费ACK机制

**文件**：`AmqpClient.java:142-151`

```java
private MessageListener messageListener = message -> {
    try {
        // 修改点：CLIENT_ACKNOWLEDGE 模式下 message.acknowledge() 必须在与消费相同的 session 线程调用，
        // 提交到线程池异步处理会导致跨线程 ack（IllegalStateException / 未定义行为）且无法可靠重投。
        // 改为同步处理（processMessage 内仅做 DB/Redis 写入，耗时可控），保证 ack 语义正确。
        processMessage(message);
    } catch (Exception e) {
        logger.error("processMessage occurs exception ", e);
    }
};
```

**设计亮点**：
- ✅ **CLIENT_ACKNOWLEDGE模式**：业务处理成功后再手动ack，失败时不予确认触发重投
- ✅ **同步处理**：避免跨线程ack导致的IllegalStateException

### 2.3 设备不存在时丢弃消息

**文件**：`AmqpClient.java:182-189`

```java
List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(c.getIotId()));
if (ObjectUtil.isEmpty(devices)) {
    // 修改点：iotId 在本地设备表查不到（脏数据/设备已删除）时直接 ack 丢弃，
    // 否则 CLIENT_ACKNOWLEDGE 模式下消息永不被确认，Broker 会无限重投，占用消费线程形成死循环。
    logger.warn("设备不存在，丢弃消息, iotId={}", c.getIotId());
    message.acknowledge();
    return;
}
```

**设计亮点**：
- ✅ **设备不存在时ack丢弃**：避免Broker无限重投形成死循环

### 2.4 告警过滤逻辑

**文件**：`AmqpClient.java:240-406`

```java
private Integer alertFilter(String key, Content.Item value, Content content) {
    //线程安全的原子类，数据状态 (0:正常  1:异常  2:待处理  3:已处理）
    AtomicReference<Integer> finalStatus = new AtomicReference<>(0);

    //查询产品下所有的设备报警规则
    List<AlertRule> alertRules = alertRuleMapper.selectByFunctionId(key, content.getIotId(), content.getProductKey());
    List<AlertRule> allDeviceAlertRules = alertRuleMapper.selectByFunctionId(key, "-1", content.getProductKey());
    alertRules.addAll(allDeviceAlertRules);

    //遍历告警规则，检索当前数据是否符合告警规则
    alertRules.forEach(alertRule -> {
        // ... 复杂过滤逻辑 ...
        // 修改点：① getDuration() 为 null 时拆箱会 NPE，中断告警链；先判空给默认 1 次。
        Integer duration = alertRule.getDuration();
        if (duration == null) {
            duration = 1;
        }
        if (count < duration) {
            // ...
        }
        // ...
    });
    return finalStatus.get();
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **AtomicReference在串行forEach中无意义** | `alertRules.forEach` 是串行流，`AtomicReference` 无并发保护意义，增加理解成本 | 改为普通 `int` 变量 |
| 2 | **告警阈值比较 float vs double 精度问题** | `alertRule.getValue().compareTo((float) value.getValue())` 存在float/double转换精度损失 | 统一使用 `BigDecimal` 或 `double` |
| 3 | **循环内单条插入设备数据** | `c.getItems().forEach` 中每条数据都调用 `deviceDataMapper.insert`，高并发时性能瓶颈 | 改为批量插入 `batchInsert` |
| 4 | **循环内调用WebSocket推送** | `webSocketServer.sendToAllClient(strings[0])` 在循环内调用，多次推送 | 循环结束后统一推送一次 |

### 2.5 沉默周期安全解析

**文件**：`AmqpClient.java:415-426`

```java
private int parseSilentMinutes(String remark, Long ruleId) {
    if (ObjectUtil.isEmpty(remark)) {
        return DEFAULT_SILENT_MINUTES;
    }
    try {
        int minutes = Integer.parseInt(remark.trim());
        return minutes > 0 ? minutes : DEFAULT_SILENT_MINUTES;
    } catch (NumberFormatException e) {
        logger.warn("告警沉默周期配置非法，回退默认{}分钟, ruleId={}, remark={}", DEFAULT_SILENT_MINUTES, ruleId, remark);
        return DEFAULT_SILENT_MINUTES;
    }
}
```

**设计亮点**：
- ✅ **安全解析**：空值/非法值回退默认值，不中断告警链

### 2.6 启动异常捕获

**文件**：`AmqpClient.java:489-497`

```java
@Override
public void run(ApplicationArguments args) {
    // 修改点：捕获启动异常，避免消息中间件（阿里云 IoT AMQP）暂不可用时导致整个应用上下文启动失败
    try {
        start();
    } catch (Exception e) {
        logger.error("AMQP 客户端启动失败，IoT 设备数据接收已停用", e);
    }
}
```

**设计亮点**：
- ✅ **启动异常捕获**：避免AMQP暂不可用时导致整个应用启动失败

### 2.7 连接泄漏防护

**文件**：`AmqpClient.java:499-512`

```java
/**
 * 容器销毁时统一关闭所有 AMQP 连接，避免连接泄漏
 */
@PreDestroy
public void destroy() {
    for (Connection connection : connections) {
        try {
            connection.close();
        } catch (JMSException e) {
            logger.error("关闭 AMQP 连接失败", e);
        }
    }
    connections.clear();
}
```

**设计亮点**：
- ✅ **@PreDestroy统一关闭**：避免连接泄漏

---

## 三、来访服务模块审计

### 3.1 来访服务概览

**文件**：`VisitServiceImpl.java`（141行）

**核心方法**：
- `add` - 添加来访登记
- `update` - 更新来访
- `cancelVisit` - 取消来访
- `deleteById` - 删除来访
- `findById` - 根据ID查询
- `findAll` - 按手机号和时间范围查询
- `findByPage` - 分页查询

### 3.2 来访服务IDOR防护缺失

**文件**：`VisitServiceImpl.java:57-101`

```java
@Override
public void update(Long id, VisitDto dto) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        BeanUtils.copyProperties(dto, visit);
        visit.setId(id);
        visit.setUpdateTime(LocalDateTime.now());
        visitMapper.update(visit);
    }
}

@Override
public void cancelVisit(Long id) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        visit.setStatus(ReservationStatus.CANCELED.getOrdinal());
        visit.setUpdateTime(LocalDateTime.now());
        Long userId = UserThreadLocal.getMgtUserId();;
        visit.setUpdateBy(userId);
        visitMapper.update(visit);
    }
}

@Override
public void deleteById(Long id) {
    visitMapper.deleteById(id);
}

@Override
public VisitVo findById(Long id) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        return BeanConv.toBean(visit, VisitVo.class);
    }
    return null;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **update 无IDOR防护** | 攻击者可修改他人来访记录 | 添加归属校验（create_by == 当前用户） |
| 2 | **cancelVisit 无IDOR防护** | 攻击者可取消他人来访记录 | 添加归属校验 |
| 3 | **deleteById 无IDOR防护** | 攻击者可删除他人来访记录 | 添加归属校验 |
| 4 | **findById 无IDOR防护** | 攻击者可查看他人来访记录 | 添加归属校验 |

### 3.3 来访添加异常处理

**文件**：`VisitServiceImpl.java:38-52`

```java
@Override
public void add(VisitDto dto) {
    Visit visit = new Visit();
    BeanUtils.copyProperties(dto, visit);
    visit.setStatus(ReservationStatus.PENDING.getOrdinal());
    Long userId = UserThreadLocal.getMgtUserId();;
    visit.setCreateBy(userId);
    try {
        visitMapper.insert(visit);
    }
    catch (Exception e) {
        log.info(e +"");  // 不规范日志
        throw new BaseException("此手机号已来访该时间");
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **捕获所有Exception** | 非唯一索引异常也会被误判为"手机号已来访" | 只捕获 `DuplicateKeyException` |
| 2 | **日志不规范** | `log.info(e +"")` 使用字符串拼接，非占位符 | 改为 `log.info("添加来访失败", e)` |

### 3.4 来访查询无用户过滤

**文件**：`VisitServiceImpl.java:110-116`

```java
@Override
public List<VisitVo> findAll(String mobile, LocalDateTime time) {
    LocalDateTime endTime = time.plusHours(24);
    List<Visit> visits = visitMapper.findAll(mobile, time, endTime);
    return BeanConv.toBeanList(visits, VisitVo.class);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **findAll 无userId过滤** | 任何人可按手机号查询他人来访记录（隐私泄露） | 添加当前用户ID过滤或管理员权限校验 |

---

## 四、预约服务模块审计

### 4.1 预约服务概览

**文件**：`ReservationServiceImpl.java`（270行）

**核心方法**：
- `add` - 添加预约
- `update` - 更新预约
- `cancelReservation` - 取消预约
- `deleteById` - 删除预约
- `findById` - 根据ID查询
- `findAll` - 按手机号和时间范围查询
- `findByPage` - 分页查询
- `visit` - 来访（预约转来访）
- `updateVisitReservationStatusToExpiredIfNotCompleted` - 更新过期状态
- `countReservationsForEachTimeWithinTimeRange` - 统计时间段预约次数
- `getCancelledReservationCount` - 获取取消预约次数

### 4.2 预约服务IDOR防护（部分修复）

**文件**：`ReservationServiceImpl.java:104-162`

```java
/**
 * 修改点：取消预约前校验归属（create_by == 当前用户），防止越权取消他人预约（IDOR）。
 */
@Override
public void cancelReservation(Long id) {
    Reservation reservation = reservationMapper.findById(id);
    if (reservation != null) {
        assertOwnedByCurrentMember(reservation);
        reservation.setStatus(ReservationStatus.CANCELED.getOrdinal());
        reservationMapper.update(reservation);
    }
}

/**
 * 修改点：删除预约前校验归属（create_by == 当前用户），防止越权删除他人预约（IDOR）。
 */
@Override
public void deleteById(Long id) {
    Reservation reservation = reservationMapper.findById(id);
    if (reservation != null) {
        assertOwnedByCurrentMember(reservation);
    }
    reservationMapper.deleteById(id);
}

/**
 * 修改点：查询预约详情前校验归属（create_by == 当前用户），防止越权查看他人预约（IDOR）。
 */
@Override
public void findById(Long id) {
    Reservation reservation = reservationMapper.findById(id);
    if (reservation != null) {
        assertOwnedByCurrentMember(reservation);
        return BeanConv.toBean(reservation, ReservationVo.class);
    }
    return null;
}

/**
 * 校验指定预约是否由当前登录会员创建，不属于则抛出越权异常。
 * 修改点：原实现直接 UserThreadLocal.getUserId()，但后台路径（/reservation/**）走 UserTokenIntercept，
 * 只填充 mgtUserId，getUserId() 恒为 null，导致后台 deleteById/cancelReservation/findById 必 NPE。
 * 现改为：优先取 C 端会员 userId；为 null 时回退取管理端 mgtUserId；若处于管理端（mgtUserId != null）
 * 则跳过 create_by 归属校验（管理员本应可管理全部预约，由后台权限体系管控）。
 */
private void assertOwnedByCurrentMember(Reservation reservation) {
    Long currentUserId = UserThreadLocal.getUserId();
    Long mgtUserId = UserThreadLocal.getMgtUserId();
    // 管理端调用：跳过会员归属校验（管理员可操作全部预约）
    if (currentUserId == null && mgtUserId != null) {
        return;
    }
    if (currentUserId == null) {
        throw new BaseException("未获取到登录用户信息");
    }
    if (!currentUserId.equals(reservation.getCreateBy())) {
        throw new BaseException("无权操作该预约");
    }
}
```

**设计亮点**：
- ✅ **cancelReservation/deleteById/findById已添加IDOR防护**
- ✅ **管理端/C端双路径兼容**：管理端跳过会员归属校验

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **update 无IDOR防护** | 攻击者可修改他人预约 | 添加归属校验 |
| 2 | **visit 无IDOR防护** | 攻击者可操作他人预约转来访 | 添加归属校验 |

### 4.3 预约添加业务规则

**文件**：`ReservationServiceImpl.java:53-85`

```java
@Override
public void add(ReservationDto dto) {
    if (dto.getType().equals(1)) {
        ElderVo elderVo = elderService.selectByPrimaryKey(dto.getElderId());
        if (elderVo.getStatus() == 3) {
            throw new BaseException("退住中，不可预约");
        }
        if (elderVo.getStatus() == 5) {
            throw new BaseException("已退住，不可预约");
        }
    }
    Long userId = UserThreadLocal.getUserId();

    // 取消次数大于3次的也不能预约
    int cancelledReservationCount = getCancelledReservationCount(userId);

    // 如果已经预约的次数超过3次，则不需要再进行预约
    if (cancelledReservationCount >= 3) {
        throw new BaseException("今天取消次数已达上限，不可进行预约");
    }

    // 否则，允许添加预约
    Reservation reservation = new Reservation();
    BeanUtils.copyProperties(dto, reservation);
    reservation.setStatus(ReservationStatus.PENDING.getOrdinal());
    reservation.setCreateBy(userId);
    try {
        reservationMapper.insert(reservation);
    }
    catch (Exception e) {
        log.info(e +"");
        throw new BaseException("此手机号已预约该时间");
    }
}
```

**设计亮点**：
- ✅ **老人状态校验**：退住中/已退住不可预约
- ✅ **取消次数限制**：防止恶意预约

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **取消次数限制硬编码3次** | 可配置性差 | 改为配置文件或数据库配置 |
| 2 | **捕获所有Exception** | 非唯一索引异常也会被误判 | 只捕获 `DuplicateKeyException` |

### 4.4 预约过期状态更新

**文件**：`ReservationServiceImpl.java:212-225`

```java
@Override
public void updateVisitReservationStatusToExpiredIfNotCompleted(Long id) {
    Reservation visitReservation = reservationMapper.findById(id);
    if (visitReservation.getStatus().equals(ReservationStatus.COMPLETED.getOrdinal())
            || visitReservation.getStatus().equals(ReservationStatus.CANCELED.getOrdinal()) ) {
        return;
    }
    LocalDateTime reservationTime = visitReservation.getTime();
    LocalDateTime currentTime = LocalDateTime.now();
    if (currentTime.isAfter(reservationTime.plusHours(1))) {
        visitReservation.setStatus(ReservationStatus.EXPIRED.getOrdinal());
        reservationMapper.update(visitReservation);
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **visitReservation可能为null** | `reservationMapper.findById(id)` 返回null时NPE | 添加null判断 |
| 2 | **过期时间硬编码1小时** | 可配置性差 | 改为配置文件或数据库配置 |

---

## 五、菜品服务模块审计

### 5.1 菜品服务概览

**文件**：`DishServiceImpl.java`（65行）

**核心方法**：
- `page` - 分页查询
- `insert` - 新增菜品
- `update` - 更新菜品
- `delete` - 删除菜品
- `detail` - 详情查询
- `listAllEnabled` - 查询所有启用菜品

### 5.2 菜品服务IDOR防护（低风险）

**文件**：`DishServiceImpl.java:42-58`

```java
@Override
public void update(Long id, DishDto dishDto) {
    // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人菜品
    Dish dish = BeanUtil.toBean(dishDto, Dish.class);
    dish.setId(id);
    dishMapper.updateById(dish);
}

@Override
public void delete(Long id) {
    dishMapper.deleteById(id);
}

@Override
public DishVo detail(Long id) {
    Dish dish = dishMapper.selectById(id);
    return BeanUtil.toBean(dish, DishVo.class);
}
```

**设计亮点**：
- ✅ **update 路径id覆盖请求体id**：防止请求体id被篡改

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **delete 无IDOR防护** | 管理员操作应校验权限（菜品为公共数据，风险较低） | 添加管理员权限校验 |
| 2 | **detail 无IDOR防护** | 菜品为公共数据，风险较低 | 可接受，但建议统一添加权限校验 |

---

## 六、点餐服务模块审计

### 6.1 点餐服务概览

**文件**：`DiningOrderServiceImpl.java`（131行）

**核心方法**：
- `page` - 分页查询
- `insert` - 新增点餐（后端回填单价、计算金额）
- `updateStatus` - 更新状态
- `delete` - 删除点餐
- `detail` - 详情查询

### 6.2 点餐服务防金额篡改

**文件**：`DiningOrderServiceImpl.java:63-72`

```java
@Override
public void insert(DiningOrderDto diningOrderDto) {
    DiningOrder diningOrder = BeanUtil.toBean(diningOrderDto, DiningOrder.class);
    // 单价由后端按菜品/套餐价格回填，禁止信任前端传入金额
    BigDecimal unitPrice = resolveUnitPrice(diningOrderDto);
    diningOrder.setUnitPrice(unitPrice);
    diningOrder.setTotalAmount(unitPrice.multiply(BigDecimal.valueOf(diningOrderDto.getQuantity())));
    diningOrder.setOrderNo(generateOrderNo());
    diningOrder.setStatus(0);
    diningOrderMapper.insert(diningOrder);
}
```

**设计亮点**：
- ✅ **后端回填单价**：禁止信任前端传入金额，防止前端篡改

### 6.3 单价解析

**文件**：`DiningOrderServiceImpl.java:99-121`

```java
private BigDecimal resolveUnitPrice(DiningOrderDto diningOrderDto) {
    if (ORDER_TYPE_DISH.equals(diningOrderDto.getOrderType())) {
        if (diningOrderDto.getDishId() == null) {
            throw new BaseException("点餐类型为菜品时必须指定菜品");
        }
        Dish dish = dishMapper.selectById(diningOrderDto.getDishId());
        if (dish == null) {
            throw new BaseException("菜品不存在");
        }
        return dish.getPrice();
    }
    if (ORDER_TYPE_PACKAGE.equals(diningOrderDto.getOrderType())) {
        if (diningOrderDto.getPackageId() == null) {
            throw new BaseException("点餐类型为套餐时必须指定套餐");
        }
        MealPackage mealPackage = mealPackageMapper.selectById(diningOrderDto.getPackageId());
        if (mealPackage == null) {
            throw new BaseException("套餐不存在");
        }
        return mealPackage.getPrice();
    }
    throw new BaseException("点餐类型不合法");
}
```

**设计亮点**：
- ✅ **按类型解析单价**：菜品/套餐分别查询对应价格
- ✅ **参数校验**：dishId/packageId为空时抛出异常

### 6.4 点餐服务IDOR防护缺失

**文件**：`DiningOrderServiceImpl.java:75-91`

```java
@Override
public void updateStatus(Long id, Integer status) {
    DiningOrder diningOrder = new DiningOrder();
    diningOrder.setId(id);
    diningOrder.setStatus(status);
    diningOrderMapper.updateById(diningOrder);
}

@Override
public void delete(Long id) {
    diningOrderMapper.deleteById(id);
}

@Override
public DiningOrderVo detail(Long id) {
    DiningOrder diningOrder = diningOrderMapper.selectById(id);
    return BeanUtil.toBean(diningOrder, DiningOrderVo.class);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **updateStatus 无IDOR防护** | 攻击者可修改任意点餐状态 | 添加归属校验或管理员权限校验 |
| 2 | **delete 无IDOR防护** | 攻击者可删除任意点餐记录（财务数据） | 添加归属校验或管理员权限校验 |
| 3 | **detail 无IDOR防护** | 攻击者可查看他人点餐记录（含老人隐私） | 添加归属校验或管理员权限校验 |

### 6.5 金额计算精度问题

**文件**：`DiningOrderServiceImpl.java:68`

```java
diningOrder.setTotalAmount(unitPrice.multiply(BigDecimal.valueOf(diningOrderDto.getQuantity())));
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **金额计算未指定舍入模式** | `0.1 * 3 = 0.30000000000000004`，存在精度丢失风险 | 使用 `setScale(2, RoundingMode.HALF_UP)` 标准化 |

### 6.6 点餐单号生成

**文件**：`DiningOrderServiceImpl.java:128-130`

```java
private String generateOrderNo() {
    return ORDER_NO_PREFIX + System.currentTimeMillis() + StrUtil.sub(Math.random() + "", 2, 6);
}
```

**设计亮点**：
- ✅ **时间戳+随机数**：保证单号唯一性

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | readDeviceData/updateDeviceData/deleteDeviceData 无IDOR防护 | `DeviceDataServiceImpl.java:50-79` | 越权操作设备数据 |
| ⚠️ P2 | updateDeviceData 硬编码 status="3" | `DeviceDataServiceImpl.java:71` | 可读性差 |
| ⚠️ P2 | alertFilter 中 AtomicReference 在串行 forEach 中无意义 | `AmqpClient.java:243` | 代码理解成本高 |
| ⚠️ P2 | 告警阈值比较 float vs double 精度问题 | `AmqpClient.java:290` | 精度损失 |
| ⚠️ P2 | 循环内单条插入设备数据 | `AmqpClient.java:207` | 性能瓶颈 |
| ⚠️ P2 | 循环内调用 WebSocket 推送 | `AmqpClient.java:215` | 多次推送 |
| ⚠️ P2 | 来访服务所有操作均无IDOR防护 | `VisitServiceImpl.java:57-101` | 越权操作他人来访记录 |
| ⚠️ P2 | 来访添加异常处理捕获所有Exception | `VisitServiceImpl.java:48-51` | 掩盖真实错误 |
| ⚠️ P2 | 来访添加日志不规范 | `VisitServiceImpl.java:49` | 非占位符日志 |
| ⚠️ P2 | 来访查询无userId过滤 | `VisitServiceImpl.java:110-116` | 隐私泄露 |
| ⚠️ P2 | 预约更新/visit无IDOR防护 | `ReservationServiceImpl.java:91-98,255-264` | 越权操作 |
| ⚠️ P2 | 预约取消次数限制硬编码3次 | `ReservationServiceImpl.java:68` | 可配置性差 |
| ⚠️ P2 | 预约过期状态更新无null检查 | `ReservationServiceImpl.java:212-225` | NPE风险 |
| ⚠️ P2 | 点餐记录操作无IDOR防护 | `DiningOrderServiceImpl.java:75-91` | 越权操作他人点餐记录 |
| ⚠️ P2 | 点餐金额计算未指定舍入模式 | `DiningOrderServiceImpl.java:68` | 精度丢失 |
| ✅ 通过 | AmqpClient CLIENT_ACKNOWLEDGE 同步处理 | `AmqpClient.java:142-151` | ✅ ACK语义正确 |
| ✅ 通过 | 设备不存在时ack丢弃 | `AmqpClient.java:182-189` | ✅ 避免死循环 |
| ✅ 通过 | 沉默周期安全解析 | `AmqpClient.java:415-426` | ✅ 不中断告警链 |
| ✅ 通过 | 启动异常捕获 | `AmqpClient.java:489-497` | ✅ 避免启动失败 |
| ✅ 通过 | @PreDestroy统一关闭连接 | `AmqpClient.java:499-512` | ✅ 避免连接泄漏 |
| ✅ 通过 | 预约cancel/delete/findById已添加IDOR防护 | `ReservationServiceImpl.java:104-162` | ✅ 管理端/C端双路径兼容 |
| ✅ 通过 | 点餐单价后端回填 | `DiningOrderServiceImpl.java:63-72` | ✅ 防止前端篡改 |

### 7.2 设备管理与IoT检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **设备数据IDOR防护** | ❌ 缺失 | readDeviceData/updateDeviceData/deleteDeviceData无归属校验 |
| **status魔法数字** | ❌ 失败 | 硬编码"3"应改为常量 |
| **消息消费ACK** | ✅ 通过 | CLIENT_ACKNOWLEDGE同步处理 |
| **设备不存在丢弃** | ✅ 通过 | 避免死循环 |
| **告警过滤逻辑** | ⚠️ 部分 | float/double精度问题、AtomicReference无意义 |
| **批量插入** | ❌ 缺失 | 循环内单条插入 |
| **WebSocket推送** | ⚠️ 部分 | 循环内多次推送 |

### 7.3 预约来访与餐饮检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **来访IDOR防护** | ❌ 缺失 | 所有操作均无归属校验 |
| **预约IDOR防护** | ⚠️ 部分 | cancel/delete/findById已修复，update/visit未修复 |
| **点餐IDOR防护** | ❌ 缺失 | 所有操作均无归属校验 |
| **金额计算精度** | ⚠️ 部分 | 未指定舍入模式 |
| **点餐单价回填** | ✅ 通过 | 后端回填防止篡改 |
| **异常处理** | ❌ 失败 | 捕获所有Exception、日志不规范 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **修复来访服务IDOR防护**：update/cancelVisit/deleteById/findById添加归属校验
- [ ] **修复点餐服务IDOR防护**：updateStatus/delete/detail添加归属校验
- [ ] **修复设备数据服务IDOR防护**：readDeviceData/updateDeviceData/deleteDeviceData添加归属校验
- [ ] **修复异常处理**：VisitServiceImpl/ReservationServiceImpl只捕获DuplicateKeyException
- [ ] **修复金额计算精度**：DiningOrderServiceImpl使用setScale(2, RoundingMode.HALF_UP)

### 8.2 短期（1-2 周）

- [ ] **修复预约update/visit IDOR防护**：添加归属校验
- [ ] **修复DeviceDataServiceImpl status魔法数字**：抽取为常量
- [ ] **优化AmqpClient告警过滤**：AtomicReference改为int，统一使用BigDecimal比较
- [ ] **优化AmqpClient批量插入**：循环内单条插入改为批量插入
- [ ] **优化AmqpClient WebSocket推送**：循环结束后统一推送一次
- [ ] **添加预约过期状态null检查**：updateVisitReservationStatusToExpiredIfNotCompleted

### 8.3 中期（1-2 月）

- [ ] **配置化取消次数限制**：ReservationServiceImpl取消次数从配置文件读取
- [ ] **配置化预约过期时间**：ReservationServiceImpl过期时间从配置文件读取
- [ ] **统一日志格式**：所有Service使用占位符日志
- [ ] **来访查询添加用户过滤**：findAll方法添加userId过滤

### 8.4 长期（2-3 月）

- [ ] **设备数据服务抽取基类**：统一IDOR防护逻辑
- [ ] **来访/预约/点餐服务抽取基类**：统一IDOR防护逻辑
- [ ] **添加设备数据批量操作接口**：支持批量插入/更新
- [ ] **添加点餐状态机校验**：明确点餐状态流转规则

---

_本轮审查方式：设备数据消费服务模块审计（DeviceDataServiceImpl 94行全量审计）、阿里云IoT AMQP客户端模块审计（AmqpClient 513行全量审计）、来访服务模块审计（VisitServiceImpl 141行全量审计）、预约服务模块审计（ReservationServiceImpl 270行全量审计）、菜品服务模块审计（DishServiceImpl 65行全量审计）、点餐服务模块审计（DiningOrderServiceImpl 131行全量审计）。_
