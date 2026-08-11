# 第四十五轮审查结果（预约来访与餐饮管理系统深度审计）

> 本轮重点：预约管理全流程（添加/更新/取消/删除/查询/过期）、来访管理全流程、菜品管理、套餐管理、点餐管理、IDOR归属校验机制、金额防篡改机制。

---

## 一、预约管理模块审计

### 1.1 预约实体

**文件**：`Reservation.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| name | String | 预约人姓名 |
| mobile | String | 预约人手机号 |
| time | LocalDateTime | 预约时间 |
| visitor | String | 探访人 |
| type | Integer | 预约类型（0参观预约/1探访预约） |
| status | Integer | 预约状态（0待报道/1已完成/2取消/3过期） |

### 1.2 预约状态枚举

**文件**：`ReservationStatus.java`

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 0 | PENDING | 待报道 |
| 1 | COMPLETED | 已完成 |
| 2 | CANCELED | 取消 |
| 3 | EXPIRED | 过期 |

**关键代码**：

```java
public enum ReservationStatus {
    PENDING("待报道", 0),
    COMPLETED("已完成", 1),
    CANCELED("取消", 2),
    EXPIRED("过期", 3);

    private String name;
    @JsonValue
    private Integer ordinal;

    // ...
}
```

### 1.3 预约添加（add）

**文件**：`ReservationServiceImpl.java:51-84`

**业务逻辑**：

```
预约添加
    ↓
校验老人状态（type=1时）
    ↓ 退住中/已退住
抛出异常
    ↓ 正常
获取当前用户ID
    ↓
查询当天取消次数
    ↓ ≥ 3次
抛出异常："今天取消次数已达上限"
    ↓ < 3次
插入预约记录
    ↓ 失败（唯一索引冲突）
抛出异常："此手机号已预约该时间"
```

**关键代码**：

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
    } catch (Exception e) {
        log.info(e +"");
        throw new BaseException("此手机号已预约该时间");
    }
}
```

**设计亮点**：
- ✅ 老人状态校验（退住中/已退住不可预约）
- ✅ 取消次数限制（防止恶意预约）
- ✅ 唯一索引兜底并发冲突

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **取消次数限制硬编码 3 次** | 业务规则变更需修改代码 | 改为可配置 |
| 2 | **取消次数按天计算，但未考虑跨天场景** | 凌晨 00:01 预约，前一天 23:59 取消，可能误判 | 使用 24 小时滑动窗口 |
| 3 | **type=0（参观预约）时不校验老人状态** | 参观预约可能关联老人 | 确认业务合理性 |

### 1.4 预约更新（update）

**文件**：`ReservationServiceImpl.java:89-98`

**关键代码**：

```java
@Override
public void update(Long id, ReservationDto dto) {
    Reservation reservation = reservationMapper.findById(id);
    if (reservation != null) {
        BeanUtils.copyProperties(dto, reservation);
        reservation.setId(id);
        reservation.setUpdateTime(LocalDateTime.now());
        reservationMapper.update(reservation);
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **预约更新无 IDOR 防护** 🔴 | 攻击者可修改他人预约 | 添加 `assertOwnedByCurrentMember` 校验 |
| 2 | **更新时未保留原创建人** | `BeanUtils.copyProperties` 会覆盖 createBy | 手动保留原 createBy |
| 3 | **更新时未校验状态** | 已完成的预约可被修改 | 添加状态校验 |

### 1.5 预约取消（cancelReservation）

**文件**：`ReservationServiceImpl.java:103-111`

**关键代码**：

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
```

**设计亮点**：
- ✅ **已添加 IDOR 防护**：调用 `assertOwnedByCurrentMember`
- ✅ 注释清晰说明修复原因

### 1.6 预约删除（deleteById）

**文件**：`ReservationServiceImpl.java:116-123`

**关键代码**：

```java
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
```

**设计亮点**：
- ✅ **已添加 IDOR 防护**

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **物理删除** | 删除后无法追溯历史预约 | 改为逻辑删除 |

### 1.7 预约详情查询（findById）

**文件**：`ReservationServiceImpl.java:128-136`

**关键代码**：

```java
/**
 * 修改点：查询预约详情前校验归属（create_by == 当前用户），防止越权查看他人预约（IDOR）。
 */
@Override
public ReservationVo findById(Long id) {
    Reservation reservation = reservationMapper.findById(id);
    if (reservation != null) {
        assertOwnedByCurrentMember(reservation);
        return convertToVO(reservation);
    }
    return null;
}
```

**设计亮点**：
- ✅ **已添加 IDOR 防护**

### 1.8 归属校验（assertOwnedByCurrentMember）

**文件**：`ReservationServiceImpl.java:147-160`

**关键代码**：

```java
/**
 * 校验指定预约是否由当前登录会员创建，不属于则抛出越权异常。
 * 预约通过 create_by 字段绑定创建会员 id。
 * 修改点：原实现直接 UserThreadLocal.getUserId()，但后台路径（/reservation/**）走 UserTokenIntercept，
 * 只填充 mgtUserId，getUserId() 恒为 null，导致后台 deleteById/cancelReservation/findById 必 NPE。
 * 现改为：优先取 C 端会员 userId；为 null 时回退取管理端 mgtUserId；若处于管理端（mgtUserId != null）
 * 则跳过 create_by 归属校验（管理员本应可管理全部预约，由后台权限体系管控）。
 * @param reservation 预约实体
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
- ✅ **C 端/管理端分离**：管理端跳过会员归属校验
- ✅ **清晰的注释说明**：解释修复原因和逻辑
- ✅ **防御性编程**：处理 userId 为 null 的情况

### 1.9 预约过期处理

**文件**：`ReservationServiceImpl.java:223-236`

**业务逻辑**：

```
预约过期检查
    ↓
查询预约记录
    ↓
已取消或已完成？
    ↓ 是
跳过
    ↓ 否
当前时间 > 预约时间 + 1小时？
    ↓ 是
更新状态为过期
```

**关键代码**：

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

**批量过期更新**：

```sql
UPDATE reservation SET status = 3 WHERE status = 0 AND time <= #{minusDays}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **过期时间硬编码 1 小时** | 业务规则变更需修改代码 | 改为可配置 |
| 2 | **批量过期更新未考虑时区** | 时区差异可能导致过期时间不准确 | 统一使用 UTC 时间 |

### 1.10 预约次数统计

**文件**：`ReservationServiceImpl.java:254-258`

**关键代码**：

```java
@Override
public int getCancelledReservationCount(Long updateBy) {
    return reservationMapper.countCancelledReservationsWithinTimeRange(
        LocalDateTime.now().withHour(0).withMinute(0).withSecond(0),
        LocalDateTime.now().withHour(23).withMinute(59).withSecond(59), updateBy);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **使用 LocalDateTime.now()** | 测试困难 | 注入 Clock 或使用可配置的时间源 |
| 2 | **时间范围按天计算** | 跨天场景可能不准确 | 使用 24 小时滑动窗口 |

---

## 二、来访管理模块审计

### 2.1 来访实体

**文件**：`Visit.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| name | String | 来访人姓名 |
| mobile | String | 来访人手机号 |
| time | LocalDateTime | 来访时间 |
| visitor | String | 探访人 |
| type | Integer | 来访类型（0参观来访/1探访来访） |
| status | Integer | 来访状态（0待报道/1已完成/2取消/3过期） |

### 2.2 来访添加（add）

**文件**：`VisitServiceImpl.java:36-51`

**关键代码**：

```java
@Override
public void add(VisitDto dto) {
    Visit visit = new Visit();
    BeanUtils.copyProperties(dto, visit);
    visit.setStatus(ReservationStatus.PENDING.getOrdinal());
    Long userId = UserThreadLocal.getMgtUserId();
    visit.setCreateBy(userId);
    try {
        visitMapper.insert(visit);
    } catch (Exception e) {
        log.info(e +"");
        throw new BaseException("此手机号已来访该时间");
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **来访添加无状态校验** | 重复添加来访记录 | 添加状态校验 |

### 2.3 来访更新（update）

**文件**：`VisitServiceImpl.java:56-65`

**关键代码**：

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
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **来访更新无 IDOR 防护** 🔴 | 攻击者可修改他人来访记录 | 添加 IDOR 防护 |

### 2.4 来访取消（cancelVisit）

**文件**：`VisitServiceImpl.java:70-80`

**关键代码**：

```java
@Override
public void cancelVisit(Long id) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        visit.setStatus(ReservationStatus.CANCELED.getOrdinal());
        visit.setUpdateTime(LocalDateTime.now());
        Long userId = UserThreadLocal.getMgtUserId();
        visit.setUpdateBy(userId);
        visitMapper.update(visit);
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **来访取消无 IDOR 防护** 🔴 | 攻击者可取消他人来访记录 | 添加 IDOR 防护 |
| 2 | **取消时无状态校验** | 已完成的来访可被取消 | 添加状态校验 |

### 2.5 来访删除（deleteById）

**文件**：`VisitServiceImpl.java:85-88`

**关键代码**：

```java
@Override
public void deleteById(Long id) {
    visitMapper.deleteById(id);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **来访删除无 IDOR 防护** 🔴 | 攻击者可删除他人来访记录 | 添加 IDOR 防护 |

### 2.6 来访详情查询（findById）

**文件**：`VisitServiceImpl.java:93-101`

**关键代码**：

```java
@Override
public VisitVo findById(Long id) {
    Visit visit = visitMapper.findById(id);
    if (visit != null) {
        return convertToVO(visit);
    }
    return null;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **来访查询无 IDOR 防护** 🔴 | 攻击者可查看他人来访记录 | 添加 IDOR 防护 |

---

## 三、餐饮管理模块审计

### 3.1 菜品实体

**文件**：`Dish.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| dishName | String | 菜品名称 |
| category | String | 菜品分类（早/午/晚/加餐） |
| price | BigDecimal | 单价（元） |
| status | Integer | 状态（0停用/1启用） |

### 3.2 套餐实体

**文件**：`MealPackage.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| packageName | String | 套餐名称 |
| price | BigDecimal | 套餐售价（元） |
| dishIds | String | 包含菜品ID（英文逗号分隔） |
| status | Integer | 状态（0停用/1启用） |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **dish_ids 使用 VARCHAR 存储** | 违反 1NF，查询困难 | 拆分为关联表 |

### 3.3 点餐记录实体

**文件**：`DiningOrder.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| orderNo | String | 点餐单号 |
| elderId | Long | 老人ID |
| elderName | String | 老人姓名 |
| mealTime | String | 餐次（早/午/晚/加餐） |
| orderType | Integer | 点餐类型（1菜品/2套餐） |
| dishId | Long | 菜品ID（orderType=1时） |
| packageId | Long | 套餐ID（orderType=2时） |
| quantity | Integer | 数量 |
| unitPrice | BigDecimal | 单价（元） |
| totalAmount | BigDecimal | 金额合计（元） |
| status | Integer | 状态（0待确认/1已确认/2已完成/3已取消） |

### 3.4 菜品管理（DishServiceImpl）

**文件**：`DishServiceImpl.java`

**核心方法**：

```java
@Override
public void insert(DishDto dishDto) {
    Dish dish = BeanUtil.toBean(dishDto, Dish.class);
    dish.setStatus(dish.getStatus() == null ? 1 : dish.getStatus());
    dishMapper.insert(dish);
}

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
```

**设计亮点**：
- ✅ **更新时已添加 IDOR 防护**：强制使用路径参数 id
- ✅ **默认状态处理**：status 为 null 时默认为 1（启用）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **删除菜品无关联校验** | 删除已关联套餐的菜品导致套餐数据不一致 | 添加关联校验或逻辑删除 |

### 3.5 套餐管理（MealPackageServiceImpl）

**文件**：`MealPackageServiceImpl.java`

**核心方法**：

```java
@Override
public void insert(MealPackageDto mealPackageDto) {
    MealPackage mealPackage = BeanUtil.toBean(mealPackageDto, MealPackage.class);
    mealPackage.setStatus(mealPackage.getStatus() == null ? 1 : mealPackage.getStatus());
    mealPackageMapper.insert(mealPackage);
}

@Override
public void update(Long id, MealPackageDto mealPackageDto) {
    // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人套餐
    MealPackage mealPackage = BeanUtil.toBean(mealPackageDto, MealPackage.class);
    mealPackage.setId(id);
    mealPackageMapper.updateById(mealPackage);
}
```

**设计亮点**：
- ✅ **更新时已添加 IDOR 防护**

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **删除套餐无关联校验** | 删除已关联点餐记录的套餐导致数据不一致 | 添加关联校验或逻辑删除 |

### 3.6 点餐管理（DiningOrderServiceImpl）

**文件**：`DiningOrderServiceImpl.java`

**核心方法**：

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

/**
 * 按点餐类型解析单价。
 */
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

/**
 * 生成点餐单号：前缀 + 时间戳 + 随机数。
 */
private String generateOrderNo() {
    return ORDER_NO_PREFIX + System.currentTimeMillis() + StrUtil.sub(Math.random() + "", 2, 6);
}
```

**设计亮点**：
- ✅ **单价由后端回填**：禁止信任前端传入金额，防止资金篡改
- ✅ **金额计算**：`totalAmount = unitPrice * quantity`，后端计算
- ✅ **点餐单号生成**：前缀 + 时间戳 + 随机数，唯一性保障
- ✅ **类型校验**：点餐类型不合法时抛出异常

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **删除点餐记录无关联校验** | 删除已确认的点餐记录导致财务数据不一致 | 添加关联校验或逻辑删除 |
| 2 | **更新状态无状态机校验** | 已取消的订单可被确认 | 添加状态机校验 |
| 3 | **点餐单号随机数可能重复** | 高并发时可能重复 | 使用 UUID 或自增序列 |

---

## 四、总结

### 4.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 来访管理所有操作均无 IDOR 防护（update/cancelVisit/deleteById/findById） | `VisitServiceImpl.java` | 越权操作他人来访记录 |
| ⚠️ P2 | 预约更新无 IDOR 防护，攻击者可修改他人预约 | `ReservationServiceImpl.java:89-98` | 越权操作 |
| ⚠️ P2 | 预约取消次数限制硬编码 3 次 | `ReservationServiceImpl.java:68` | 可配置性差 |
| ⚠️ P2 | 预约过期时间硬编码 1 小时 | `ReservationServiceImpl.java:232` | 可配置性差 |
| ⚠️ P2 | 来访更新无 IDOR 防护 | `VisitServiceImpl.java:56-65` | 越权操作 |
| ⚠️ P2 | 来访取消无 IDOR 防护 | `VisitServiceImpl.java:70-80` | 越权操作 |
| ⚠️ P2 | 来访删除无 IDOR 防护 | `VisitServiceImpl.java:85-88` | 越权操作 |
| ⚠️ P2 | 来访查询无 IDOR 防护 | `VisitServiceImpl.java:93-101` | 越权查看 |
| ⚠️ P2 | 套餐 dish_ids 使用 VARCHAR 存储（违反 1NF） | `MealPackage.java:31` | 查询困难 |
| ⚠️ P2 | 删除菜品无关联校验 | `DishServiceImpl.java:50-52` | 数据不一致 |
| ⚠️ P2 | 删除套餐无关联校验 | `MealPackageServiceImpl.java:49-51` | 数据不一致 |
| ⚠️ P2 | 点餐记录删除无关联校验 | `DiningOrderServiceImpl.java:83-85` | 财务数据不一致 |
| ⚠️ P2 | 点餐状态更新无状态机校验 | `DiningOrderServiceImpl.java:75-80` | 状态不一致 |
| ⚠️ P2 | 预约/来访物理删除 | ReservationServiceImpl / VisitServiceImpl | 无法追溯历史 |
| — | 预约管理 IDOR 防护完善（cancel/delete/findById） | `ReservationServiceImpl.java` | ✅ 安全 |
| ✅ 通过 | 归属校验逻辑清晰（C 端/管理端分离） | `ReservationServiceImpl.java:147-160` | ✅ 安全 |
| ✅ 通过 | 点餐单价由后端回填，防止前端篡改 | `DiningOrderServiceImpl.java:66-68` | ✅ 资金安全 |
| ✅ 通过 | 菜品/套餐更新已添加 IDOR 防护 | DishServiceImpl / MealPackageServiceImpl | ✅ 安全 |
| ✅ 通过 | 预约取消次数限制（防恶意预约） | `ReservationServiceImpl.java:65-70` | ✅ 业务安全 |

### 4.2 预约来访与餐饮检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **预约添加** | ✅ 通过 | 老人状态校验、取消次数限制、唯一索引兜底 |
| **预约更新** | ❌ 失败 | 无 IDOR 防护 |
| **预约取消** | ✅ 通过 | 已添加 IDOR 防护 |
| **预约删除** | ⚠️ 部分 | 已添加 IDOR 防护，但物理删除 |
| **预约查询** | ✅ 通过 | 已添加 IDOR 防护 |
| **来访添加** | ⚠️ 部分 | 无状态校验 |
| **来访更新** | ❌ 失败 | 无 IDOR 防护 |
| **来访取消** | ❌ 失败 | 无 IDOR 防护、无状态校验 |
| **来访删除** | ❌ 失败 | 无 IDOR 防护 |
| **来访查询** | ❌ 失败 | 无 IDOR 防护 |
| **菜品管理** | ✅ 通过 | 更新已添加 IDOR 防护 |
| **套餐管理** | ✅ 通过 | 更新已添加 IDOR 防护 |
| **点餐管理** | ✅ 通过 | 单价后端回填、金额后端计算 |
| **归属校验** | ✅ 通过 | C 端/管理端分离，逻辑清晰 |

---

## 五、优化建议

### 5.1 立即（部署前必须）

- [ ] **来访管理添加 IDOR 防护**：参照 ReservationServiceImpl 的 `assertOwnedByCurrentMember` 方法
- [ ] **预约更新添加 IDOR 防护**：防止越权修改他人预约
- [ ] **预约过期时间改为可配置**：`${zzyl.reservation.expire-hours:1}`
- [ ] **取消次数限制改为可配置**：`${zzyl.reservation.max-cancel-count:3}`

### 5.2 短期（1-2 周）

- [ ] **预约/来访改为逻辑删除**：保留历史记录
- [ ] **来访取消添加状态校验**：仅待报道状态可取消
- [ ] **点餐状态更新添加状态机校验**：防止状态回退
- [ ] **删除菜品/套餐添加关联校验**：防止数据不一致

### 5.3 中期（1-2 月）

- [ ] **套餐 dish_ids 拆分为关联表**：符合 1NF，便于查询
- [ ] **点餐单号使用 UUID 或自增序列**：避免高并发重复
- [ ] **预约/来访添加操作日志**：便于审计
- [ ] **引入 Clock 注入**：便于测试时间相关逻辑

### 5.4 长期（2-3 月）

- [ ] **引入预约提醒功能**：短信/微信提醒预约时间
- [ ] **引入餐饮费用结算**：与账单系统集成
- [ ] **引入餐饮营养分析**：分析老人营养摄入
- [ ] **引入来访预约联动**：来访后自动关联预约记录

---

## 六、附录：核心业务实体关系

### 6.1 预约-来访关系

```
Reservation（预约）
  ↓ 来访
Visit（来访记录）
```

### 6.2 菜品-套餐-点餐关系

```
Dish（菜品）
  ↑ 组合
MealPackage（套餐）
  ↓ 点餐
DiningOrder（点餐记录）
  ├── elderId → Elder（老人）
  ├── dishId → Dish（菜品，orderType=1）
  └── packageId → MealPackage（套餐，orderType=2）
```

### 6.3 预约状态流转

```
待报道 → 已完成（visit）
待报道 → 取消（cancelReservation）
待报道 → 过期（updateReservationStatus）
```

---

_本轮审查方式：预约管理模块审计（添加/更新/取消/删除/查询/过期全流程、IDOR 归属校验、取消次数限制）+ 来访管理模块审计（添加/更新/取消/删除/查询全流程、IDOR 防护缺失）+ 餐饮管理模块审计（菜品/套餐/点餐记录 CRUD、金额防篡改机制）+ 点餐管理模块审计（单价后端回填、金额后端计算、单号生成）。_
