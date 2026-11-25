# 第四十四轮审查结果（设备管理与IoT数据消费系统深度审计）

> 本轮重点：设备注册/更新/删除/查询全流程、告警规则管理、设备数据消费（AMQP）、告警过滤逻辑、设备数据清理任务、Redis缓存策略、WebSocket告警推送。

---

## 一、设备管理模块审计

### 1.1 设备注册（registerDevice）

**文件**：`DeviceServiceImpl.java:37-72`

**业务逻辑**：

```
设备注册
    ↓
调用阿里云IoT API注册设备
    ↓
注册成功？
    ↓ 是
保存设备信息到本地数据库
    ↓ 失败（Exception）
回滚：删除阿里云设备
    ↓
抛出异常："该老人/位置已绑定该产品"
    ↓ 否
抛出异常："设备名称已存在"
```

**关键代码**：

```java
@Override
public void registerDevice(DeviceDto deviceDto) throws Exception {
    RegisterDeviceRequest request = deviceDto.getRegisterDeviceRequest();
    request.setIotInstanceId(iotInstanceId);
    RegisterDeviceResponse response = client.registerDevice(request);
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        // 保存位置
        Device device = BeanUtil.toBean(deviceDto, Device.class);
        device.setDeviceId(response.getBody().getData().getIotId());
        device.setProductId(request.getProductKey());
        device.setNoteName(request.getNickname());
        // ... 查询产品名称 ...
        if (device.getLocationType().equals(0)) {
            device.setPhysicalLocationType(-1);
        }
        try {
            deviceMapper.insert(device);
        } catch (Exception e) {
            // 回滚：删除阿里云设备
            DeleteDeviceRequest deleteDeviceRequest = new DeleteDeviceRequest();
            deleteDeviceRequest.setIotInstanceId(iotInstanceId);
            deleteDeviceRequest.setDeviceName(device.getDeviceName());
            deleteDeviceRequest.setIotId(device.getDeviceId());
            deleteDeviceRequest.setProductKey(device.getProductId());
            client.deleteDevice(deleteDeviceRequest);
            throw new BaseException("该老人/位置已绑定该产品，请重新选择");
        }
        return;
    }
    throw new BaseException("设备名称已存在，请重新输入");
}
```

**设计亮点**：
- ✅ 注册失败时自动回滚阿里云设备，避免孤儿设备
- ✅ 使用 `getLocationType().equals(0)` 而非 `== 0`，避免 NPE

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **本地数据库插入失败时回滚阿里云设备，但回滚可能也失败** | 阿里云设备已注册但本地无记录，形成孤儿设备 | 添加补偿任务清理孤儿设备 |
| 2 | **设备注册无关联校验** | 注册时未检查老人/位置是否存在 | 添加关联校验 |
| 3 | **设备注册无事务保护** | 阿里云设备已注册但本地数据库插入失败时，回滚可能失败 | 使用 Saga 模式或最终一致性 |

### 1.2 设备更新（updateDevice）

**文件**：`DeviceServiceImpl.java:74-104`

**业务逻辑**：

```
设备更新
    ↓
调用阿里云API更新设备昵称
    ↓
更新成功？
    ↓ 是
查询本地设备是否存在
    ↓ 不存在
插入新设备记录
    ↓ 存在
更新本地设备记录
    ↓ 失败
抛出异常："该老人/位置已绑定该产品"
```

**关键代码**：

```java
@Override
public void updateDevice(DeviceDto deviceDto) throws Exception {
    BatchUpdateDeviceNicknameRequest request = new BatchUpdateDeviceNicknameRequest();
    request.setIotInstanceId(iotInstanceId);
    BatchUpdateDeviceNicknameRequest.BatchUpdateDeviceNicknameRequestDeviceNicknameInfo nicknameInfo = 
        BeanUtil.toBean(deviceDto, BatchUpdateDeviceNicknameRequest.BatchUpdateDeviceNicknameRequestDeviceNicknameInfo.class);
    request.setDeviceNicknameInfo(Lists.newArrayList(nicknameInfo));
    BatchUpdateDeviceNicknameResponse response = client.batchUpdateDeviceNickname(request);
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        Device device = BeanUtil.toBean(deviceDto, Device.class);
        device.setProductId(deviceDto.getProductKey());
        device.setNoteName(deviceDto.getNickname());
        Device device1 = deviceMapper.selectByPrimaryKey(device.getId());
        if (ObjectUtil.isEmpty(device1)) {
            // 不存在时插入
            device.setDeviceId(deviceDto.getIotId());
            device.setNoteName(deviceDto.getNickname());
            device.setProductId(deviceDto.getProductKey());
            device.setDeviceId(deviceDto.getIotId());
            deviceMapper.insert(device);
            return;
        }
        try {
            deviceMapper.updateByPrimaryKeySelective(device);
        } catch (Exception e) {
            throw new BaseException("该老人/位置已绑定该产品，请重新选择");
        }
        return;
    }
    throw new BaseException(response.getBody().getErrorMessage());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **设备更新无IDOR防护** | 攻击者可通过修改deviceDto.id更新任意设备 | 添加归属校验 |
| 2 | **更新失败时阿里云已更新但本地未更新** | 阿里云与本地数据不一致 | 添加补偿任务同步 |
| 3 | **重复设置deviceId** | `device.setDeviceId(deviceDto.getIotId())` 设置两次 | 删除重复代码 |

### 1.3 设备删除（deleteDevice）

**文件**：`DeviceServiceImpl.java:153-162`

**业务逻辑**：

```
设备删除
    ↓
调用阿里云API删除设备
    ↓
删除成功？
    ↓ 是
删除本地设备记录
    ↓ 失败
抛出异常
```

**关键代码**：

```java
@Override
public void deleteDevice(DeleteDeviceRequest request) throws Exception {
    request.setIotInstanceId(iotInstanceId);
    DeleteDeviceResponse response = client.deleteDevice(request);
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        deviceMapper.deleteByDeviceId(request.getIotId());
        return;
    }
    throw new BaseException(response.getBody().getErrorMessage());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **设备删除无关联校验** | 删除设备时未检查是否有老人绑定该位置，导致老人位置信息悬空 | 添加关联校验，删除前检查绑定关系 |
| 2 | **删除失败时阿里云已删除但本地未删除** | 本地存在已删除设备的记录，查询时可能报错 | 添加补偿任务清理 |

### 1.4 设备查询（queryDevice / queryDeviceDetail）

**文件**：`DeviceServiceImpl.java:106-151`

**业务逻辑**：

```
设备查询
    ↓
调用阿里云API查询设备列表
    ↓
查询本地数据库获取设备详情（位置、备注等）
    ↓
合并数据返回
```

**关键代码**：

```java
@Override
public PageResponse<DeviceVo> queryDevice(QueryDeviceRequest request) throws Exception {
    request.setIotInstanceId(iotInstanceId);
    QueryDeviceResponse queryDeviceResponse = client.queryDevice(request);
    QueryDeviceResponseBody body = queryDeviceResponse.getBody();
    if (Boolean.TRUE.equals(body.getSuccess()) && body.getData() != null) {
        List<QueryDeviceResponseBody.QueryDeviceResponseBodyDataDeviceInfo> deviceInfo = body.getData().getDeviceInfo();
        if (CollUtil.isEmpty(deviceInfo)) {
            return null;
        }
        // 提取设备ID列表
        List<String> list = deviceInfo.stream()
            .map(QueryDeviceResponseBody.QueryDeviceResponseBodyDataDeviceInfo::getIotId)
            .collect(Collectors.toList());
        
        // 批量查询本地设备详情
        List<DeviceVo> devices = deviceMapper.selectByDeviceIds(list);
        Map<String, DeviceVo> deviceMap = devices.stream()
            .collect(Collectors.toMap(DeviceVo::getDeviceId, v -> v));
        
        // 合并数据
        List<DeviceVo> vos = deviceInfo.stream().map(v -> {
            DeviceVo deviceVo = BeanUtil.toBean(v, DeviceVo.class);
            deviceVo.setDeviceId(v.getIotId());
            if (ObjectUtil.isNotEmpty(deviceMap) && ObjectUtil.isNotEmpty(deviceMap.get(v.getIotId()))) {
                DeviceVo device = deviceMap.get(v.getIotId());
                BeanUtil.copyProperties(device, deviceVo);
                deviceVo.setIotId(deviceVo.getDeviceId());
            }
            return deviceVo;
        }).collect(Collectors.toList());
        return PageResponse.of(vos, body.getPage(), body.getPageSize(), (long)body.getPageCount(), (long)body.getTotal());
    }
    return null;
}
```

**设计亮点**：
- ✅ 使用批量查询（`selectByDeviceIds`）避免 N+1 问题
- ✅ 使用 Map 合并数据，时间复杂度 O(n)

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **查询结果为空时返回 null** | 调用方需要额外判空 | 返回空 PageResponse |
| 2 | **阿里云查询失败时无降级** | 阿里云不可用时无法查询本地缓存数据 | 添加本地缓存降级 |

---

## 二、告警规则管理模块审计

### 2.1 告警规则实体

**文件**：`AlertRule.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| alertRuleName | String | 告警规则名称 |
| productId | String | 产品key |
| productName | String | 产品名称 |
| functionId | String | 功能标识 |
| functionName | String | 功能名称 |
| relatedDevice | String | 接入设备（"-1"表示全部设备） |
| operator | String | 运算符（">=" / "<"） |
| value | Float | 阈值 |
| duration | Integer | 持续周期 |
| alertEffectivePeriod | String | 报警生效时段（格式：HH:mm~HH:mm） |
| alertSilentPeriod | Integer | 报警沉默周期 |
| dataAggregationPeriod | Integer | 数据聚合周期 |
| status | Integer | 状态（0禁用/1启用） |
| remark | String | 备注（存放沉默周期分钟数） |

### 2.2 告警规则分页查询（getAlertRulePage）

**文件**：`AlertRuleServiceImpl.java:22-31`

**业务逻辑**：

```
告警规则分页查询
    ↓
分页查询告警规则
    ↓
遍历结果，组装展示字段
    - productKey = productId
    - deviceId = relatedDevice
    - rules = 规则描述字符串
```

**关键代码**：

```java
@Override
public PageResponse<AlertRuleVo> getAlertRulePage(Integer pageNum, Integer pageSize, String alertRuleName, String productId, String functionName) {
    PageHelper.startPage(pageNum, pageSize);
    Page<AlertRuleVo> page = alertRuleMapper.page(alertRuleName, productId, functionName);
    page.getResult().forEach(v -> {
        v.setProductKey(v.getProductId());
        v.setDeviceId(v.getRelatedDevice());
        v.setRules(new StringBuilder("ThingModelPropertyDeviceValue ")
            .append(v.getOperator())
            .append(v.getValue())
            .append("持续触发")
            .append(v.getDuration())
            .append("个周期时发生报警")
            .toString());
    });
    return PageResponse.of(page, AlertRuleVo.class);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **规则描述字符串硬编码** | 规则格式变更需修改代码 | 使用模板引擎或配置化 |

### 2.3 告警规则更新（updateAlertRule）

**文件**：`AlertRuleServiceImpl.java:39-49`

**关键代码**：

```java
@Override
public void updateAlertRule(Long id, AlertRuleDto alertRuleDto) {
    // 修改点：原实现完全未使用路径参数 id，实际写入的 id 来自请求体 AlertRuleDto.id（继承自 BaseDto），
    // 导致攻击者可借 PUT /alert-rule/update/1 + body {"id":999} 越权改他人规则；body 不带 id 时则 where id=null 静默失败。
    // 现以路径参数为准覆盖 body 的 id，保证"URL 即权限边界"。
    AlertRule alertRule = BeanUtil.toBean(alertRuleDto, AlertRule.class);
    alertRule.setId(id);  // 强制使用路径参数id
    alertRule.setProductId(alertRuleDto.getProductKey());
    alertRule.setRelatedDevice(alertRuleDto.getDeviceId());
    alertRuleMapper.updateByPrimaryKeySelective(alertRule);
}
```

**设计亮点**：
- ✅ **已修复 IDOR 问题**：强制使用路径参数 id，忽略 body 中的 id
- ✅ 注释清晰说明修复原因

### 2.4 告警规则删除（deleteAlertRule）

**文件**：`AlertRuleServiceImpl.java:34-37`

**关键代码**：

```java
@Override
public void deleteAlertRule(Long id) {
    alertRuleMapper.deleteByPrimaryKey(id);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **删除告警规则无关联校验** | 删除时未检查是否有未处理的告警 | 添加关联校验或逻辑删除 |
| 2 | **物理删除** | 删除后无法追溯历史规则 | 改为逻辑删除 |

### 2.5 告警规则启用/禁用（enableOrDisable）

**文件**：`AlertRuleServiceImpl.java:69-72`

**关键代码**：

```java
@Override
public void enableOrDisable(Long id, Integer status) {
    alertRuleMapper.updateStatus(id, status);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无状态校验** | 当前状态已经是目标状态时仍执行更新 | 添加状态校验，避免无效更新 |
| 2 | **无CAS乐观锁** | 并发启用/禁用可能导致状态不一致 | 添加CAS乐观锁 |

---

## 三、设备数据消费模块审计（AMQP）

### 3.1 AMQP 连接管理

**文件**：`AmqpClient.java:51-139`

**业务逻辑**：

```
应用启动
    ↓
创建4个AMQP连接（connectionCount=4）
    ↓
每个连接：
    - 组装 userName（包含 clientId、签名方法、时间戳等）
    - 计算签名（hmacsha1）
    - 创建连接
    - 添加连接监听器
    - 创建会话（CLIENT_ACKNOWLEDGE 模式）
    - 创建消费者，设置消息监听器
```

**关键代码**：

```java
@Component
public class AmqpClient implements ApplicationRunner {
    
    // 连接数：建议每500QPS增加一个连接，最大64个
    private static int connectionCount = 4;
    
    // 持有所有连接，便于容器销毁时统一关闭
    private final List<Connection> connections = new ArrayList<>();
    
    static {
        try {
            // 修改点：追加进程 PID，避免同一主机多实例部署时 clientId 冲突
            String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
            clientId = InetAddress.getLocalHost().getHostAddress() + "-" + pid;
        } catch (UnknownHostException e) {
            logger.error("获取本地 IP 失败，clientId 将不含主机地址", e);
        }
    }
    
    // 消息监听器：CLIENT_ACKNOWLEDGE 模式下同步处理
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
    
    @Override
    public void run(ApplicationArguments args) {
        // 修改点：捕获启动异常，避免消息中间件暂不可用时导致整个应用上下文启动失败
        try {
            start();
        } catch (Exception e) {
            logger.error("AMQP 客户端启动失败，IoT 设备数据接收已停用", e);
        }
    }
    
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
}
```

**设计亮点**：
- ✅ **CLIENT_ACKNOWLEDGE 模式**：业务处理成功后再手动 `message.acknowledge()`，失败时不予确认，由 Broker 重投
- ✅ **同步处理**：避免跨线程 ack 导致的 IllegalStateException
- ✅ **clientId 包含 PID**：避免同一主机多实例部署时 clientId 冲突
- ✅ **启动失败不影响应用**：捕获异常，仅停用 IoT 设备数据接收
- ✅ **容器销毁时统一关闭连接**：避免连接泄漏
- ✅ **4个连接**：支持约 2000 QPS 消费速率

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **连接数硬编码** | 业务量变化时需修改代码 | 改为可配置 |
| 2 | **无连接重试机制** | 连接失败后不会自动重试 | 添加重试机制 |

### 3.2 消息处理（processMessage）

**文件**：`AmqpClient.java:170-230`

**业务逻辑**：

```
接收消息
    ↓
解析消息体（JSON → Content 对象）
    ↓
查询本地设备是否存在
    ↓ 不存在
直接 ack 丢弃，避免无限重投
    ↓ 存在
遍历设备上报数据项（items）
    ↓
告警过滤（alertFilter）
    ↓
保存设备数据到数据库
    ↓
如果是告警且设备绑定位置
    ↓
WebSocket 推送告警到前端
    ↓
更新 Redis 缓存（最新数据）
    ↓
手动 ack 确认消息
```

**关键代码**：

```java
private void processMessage(Message message) {
    try {
        byte[] body = message.getBody(byte[].class);
        String content = new String(body);
        String topic = message.getStringProperty("topic");
        String messageId = message.getStringProperty("messageId");
        logger.info("receive message,\n topic = {},\n messageId = {},\n content = {}", topic, messageId, content);
        
        Content c = JSONUtil.toBean(content, Content.class);
        
        // 查询本地设备是否存在
        List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(c.getIotId()));
        if (ObjectUtil.isEmpty(devices)) {
            // 修改点：iotId 在本地设备表查不到时直接 ack 丢弃，否则会无限重投
            logger.warn("设备不存在，丢弃消息, iotId={}", c.getIotId());
            message.acknowledge();
            return;
        }
        
        DeviceVo device = devices.get(0);
        List<DeviceDataVo> list = new ArrayList<>();
        
        c.getItems().forEach((key, value) -> {
            // 过滤上报数据，是否符合报警规则
            Integer status = alertFilter(key, value, c);
            
            DeviceData build = DeviceData.builder()
                .alarmTime(LocalDateTimeUtil.of(value.getTime()))
                .deviceName(c.getDeviceName())
                .iotId(c.getIotId())
                .productId(c.getProductKey())
                .functionName(key)
                .dataValue(value.getValue() + "")
                .noteName(device.getNickname())
                .productName(device.getProductName())
                .accessLocation(device.getRemark())
                .status(status + "").build();
            
            deviceDataMapper.insert(build);
            
            // 如果是告警且设备绑定位置，WebSocket 推送
            if (Integer.valueOf(2).equals(status) && Integer.valueOf(1).equals(device.getLocationType())) {
                String deviceDescription = device.getDeviceDescription();
                if (ObjectUtil.isNotEmpty(deviceDescription)) {
                    String[] strings = deviceDescription.split(",");
                    webSocketServer.sendToAllClient(strings[0]);
                } else {
                    logger.warn("设备缺少位置描述，无法推送楼层告警, iotId={}", c.getIotId());
                }
            }
            
            DeviceDataVo deviceDataVo = BeanUtil.toBean(build, DeviceDataVo.class);
            list.add(deviceDataVo);
        });
        
        // 更新 Redis 缓存（最新数据）
        redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, c.getIotId(), JSONUtil.toJsonStr(list));
        
        // 业务处理成功后手动确认消息
        message.acknowledge();
    } catch (Exception e) {
        logger.error("processMessage occurs error ", e);
    }
}
```

**设计亮点**：
- ✅ **设备不存在时直接 ack 丢弃**：避免无限重投占用消费线程
- ✅ **WebSocket 推送有防空处理**：`deviceDescription` 为空时记录告警
- ✅ **Redis 缓存最新数据**：供前端实时查询

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **设备数据无幂等性保障** | 重复消息会重复插入数据库 | 添加唯一键（iotId + functionName + alarmTime） |
| 2 | **告警规则无缓存** | 每条消息都查询数据库 | 缓存告警规则到 Redis |
| 3 | **Redis 缓存无 TTL** | `DEVICE_LASTDATA_CACHE_KEY` 内存无限增长 | 定期清理或设置 TTL |
| 4 | **WebSocket 推送无错误处理** | 推送失败时静默吞异常 | 添加错误处理和重试 |
| 5 | **告警过滤逻辑复杂** | 单条消息可能触发多条规则，性能可能成为瓶颈 | 优化告警过滤逻辑 |

### 3.3 告警过滤（alertFilter）

**文件**：`AmqpClient.java:240-406`

**业务逻辑**：

```
告警过滤
    ↓
查询产品下所有告警规则（包括全局规则）
    ↓
遍历告警规则
    ↓
检查生效时段
    ↓ 不在生效时段
跳过
    ↓ 在生效时段
比较阈值
    ↓ 未触发阈值
跳过
    ↓ 触发阈值
检查沉默周期
    ↓ 在沉默周期内
跳过
    ↓ 不在沉默周期内
检查持续周期
    ↓ 不满足持续周期
更新采样数据，返回正常
    ↓ 满足持续周期
设置沉默周期缓存，返回待处理
```

**关键代码**：

```java
private Integer alertFilter(String key, Content.Item value, Content content) {
    // 线程安全的原子类，数据状态 (0:正常  1:异常  2:待处理  3:已处理）
    AtomicReference<Integer> finalStatus = new AtomicReference<>(0);
    
    // 查询产品下所有的设备报警规则
    List<AlertRule> alertRules = alertRuleMapper.selectByFunctionId(key, content.getIotId(), content.getProductKey());
    List<AlertRule> allDeviceAlertRules = alertRuleMapper.selectByFunctionId(key, "-1", content.getProductKey());
    alertRules.addAll(allDeviceAlertRules);
    
    // 如果告警规则数据为空，所有数据正常
    if (CollUtil.isEmpty(alertRules)) {
        return finalStatus.get();
    }
    
    // 遍历告警规则
    alertRules.forEach(alertRule -> {
        Integer status = 0;
        
        // 检查生效时段
        String alertEffectivePeriod = alertRule.getAlertEffectivePeriod();
        if (ObjectUtil.isEmpty(alertEffectivePeriod) || !alertEffectivePeriod.contains("~")) {
            logger.warn("告警规则生效时段配置非法，已跳过, ruleId={}, period={}", alertRule.getId(), alertEffectivePeriod);
            return;
        }
        String[] aepArr = alertEffectivePeriod.split("~");
        if (aepArr.length < 2) {
            logger.warn("告警规则生效时段配置非法，已跳过, ruleId={}, period={}", alertRule.getId(), alertEffectivePeriod);
            return;
        }
        
        LocalDateTime time = LocalDateTimeUtil.of(value.getTime());
        LocalDateTime startTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[0], DateTimeFormatter.ISO_LOCAL_TIME));
        LocalDateTime endTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[1], DateTimeFormatter.ISO_LOCAL_TIME));
        
        // 不在生效时段，跳过
        if (startTime.isAfter(time) || endTime.isBefore(time)) {
            return;
        }
        
        // 比较阈值
        int val = alertRule.getValue().compareTo((float) value.getValue());
        if (alertRule.getOperator().equals(GREATER_THAN_OR_EQUAL) && val < 0) {
            status = 1;
            if (finalStatus.get() != 2) {
                finalStatus.set(1);
            }
        }
        if (alertRule.getOperator().equals(LESS_THAN) && val > 0) {
            status = 1;
            if (finalStatus.get() != 2) {
                finalStatus.set(1);
            }
        }
        
        // 未触发阈值，跳过
        if (status == 0) {
            return;
        }
        
        // 检查沉默周期
        String slientCacheKey = alertRule.getId() + "_" + deviceId + "_" + key + "_silent";
        String silent = redisTemplate.opsForValue().get(slientCacheKey);
        if (ObjectUtil.isNotEmpty(silent)) {
            return;  // 沉默周期内，跳过
        }
        
        // 检查持续周期
        String aggTimeKey = "aggregation_" + alertRule.getId() + "_" + deviceId + "_" + key;
        String aggCountkey = alertRule.getId() + "_" + deviceId + "_" + key + "_aggregation";
        
        String aggTimeData = redisTemplate.boundValueOps(aggTimeKey).get();
        String aggCountData = redisTemplate.boundValueOps(aggCountkey).get();
        
        if (ObjectUtil.isEmpty(aggTimeData) || ObjectUtil.isEmpty(aggCountData)) {
            // 第一次异常
            if (alertRule.getDuration().equals(1)) {
                // 持续周期为1，直接告警
                redisTemplate.delete(aggTimeKey);
                redisTemplate.delete(aggCountkey);
                redisTemplate.opsForValue().set(slientCacheKey, value.getValue() + "",
                    parseSilentMinutes(alertRule.getRemark(), alertRule.getId()), TimeUnit.MINUTES);
                finalStatus.set(2);
                return;
            }
            // 第一次异常，不满足持续周期，记录采样
            redisTemplate.opsForValue().set(aggCountkey, 1 + "", 
                alertRule.getDataAggregationPeriod() * alertRule.getDuration(), TimeUnit.MINUTES);
            redisTemplate.opsForValue().set(aggTimeKey, value.getTime() + "");
            return;
        }
        
        // 不满足聚合周期，不处理
        if (LocalDateTimeUtil.of(Long.parseLong(aggTimeData)).plusMinutes(alertRule.getDataAggregationPeriod())
            .isAfter(LocalDateTimeUtil.of(value.getTime()))) {
            return;
        }
        
        // 满足采样时间，假如数据是正常的，则删除临时存储
        if (status == 0) {
            redisTemplate.delete(aggTimeKey);
            redisTemplate.delete(aggCountkey);
            return;
        }
        
        // 新增异常次数
        int count = Integer.parseInt(aggCountData) + 1;
        redisTemplate.opsForValue().set(aggCountkey, count + "", 
            alertRule.getDataAggregationPeriod() * alertRule.getDuration(), TimeUnit.MINUTES);
        
        // 异常次数是否满足持续周期
        Integer duration = alertRule.getDuration();
        if (duration == null) {
            duration = 1;
        }
        if (count < duration) {
            // 不满足持续周期，更新采样时间
            redisTemplate.opsForValue().set(aggTimeKey, value.getTime() + "");
            return;
        }
        
        // 满足持续周期，告警
        redisTemplate.delete(aggTimeKey);
        redisTemplate.delete(aggCountkey);
        redisTemplate.opsForValue().set(slientCacheKey, value.getValue() + "",
            parseSilentMinutes(alertRule.getRemark(), alertRule.getId()), TimeUnit.MINUTES);
        finalStatus.set(2);
    });
    
    return finalStatus.get();
}

/**
 * 解析告警沉默周期（分钟），配置为空或非法时回退默认值
 */
private int parseSilentMinutes(String remark, Long ruleId) {
    if (ObjectUtil.isEmpty(remark)) {
        return DEFAULT_SILENT_MINUTES;  // 默认5分钟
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
- ✅ **生效时段检查**：不在生效时段的数据不触发告警
- ✅ **阈值比较**：支持 `>=` 和 `<` 两种运算符
- ✅ **沉默周期**：避免同一告警重复触发
- ✅ **持续周期**：避免瞬时波动误报
- ✅ **防空处理**：生效时段格式非法、持续周期为null、沉默周期格式非法都有默认值
- ✅ **AtomicReference**：线程安全的状态更新

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **告警规则无缓存** | 每条消息都查询数据库，高并发时性能瓶颈 | 缓存告警规则到 Redis，定期刷新 |
| 2 | **采样数据缓存可能无限增长** | 采样时间/采样次数缓存无 TTL 上限 | 设置合理的 TTL |
| 3 | **沉默周期缓存 Key 可能冲突** | 不同规则的 Key 可能重复 | 添加前缀区分 |
| 4 | **告警过滤逻辑复杂** | 单条消息可能触发多条规则，性能可能成为瓶颈 | 优化告警过滤逻辑，使用规则引擎 |

---

## 四、设备数据管理模块审计

### 4.1 设备数据更新（updateDeviceData）

**文件**：`DeviceDataServiceImpl.java:59-74`

**关键代码**：

```java
@Override
public void updateDeviceData(Long id, DeviceDataDto deviceDataDto) {
    DeviceData deviceData = BeanUtil.toBean(deviceDataDto, DeviceData.class);
    // 从当前线程中获取用户数据
    String subject = UserThreadLocal.getSubject();
    // 修改点：未登录/上下文缺失时 subject 为空，直接 JSON.parseObject 会 NPE，做防空处理
    if (cn.hutool.core.util.StrUtil.isNotBlank(subject)) {
        User user = JSON.parseObject(subject, User.class);  // 使用 fastjson
        if (user != null) {
            deviceData.setProcessor(user.getRealName());
        }
    }
    deviceData.setStatus("3");  // 硬编码：已处理
    deviceData.setId(id);
    deviceDataMapper.updateByPrimaryKeySelective(deviceData);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **status 硬编码 "3"** | 魔法数字，可读性差 | 抽取为常量 `DEVICE_DATA_STATUS_PROCESSED = "3"` |
| 2 | **使用 fastjson** | 已知 CVE 风险 | 替换为 hutool-json 或 jackson |
| 3 | **无状态机校验** | 已处理的设备数据可被重复处理 | 添加状态校验 |

### 4.2 设备数据删除（deleteDeviceData）

**文件**：`DeviceDataServiceImpl.java:76-79`

**关键代码**：

```java
@Override
public void deleteDeviceData(Long id) {
    deviceDataMapper.deleteByPrimaryKey(id);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **物理删除** | 删除后无法追溯历史数据 | 改为逻辑删除 |
| 2 | **无关联校验** | 删除时未检查是否有未处理的告警 | 添加关联校验 |

---

## 五、设备数据清理任务审计

### 5.1 清理任务（clearDeviceDataJob）

**文件**：`DeviceDataClearJob.java:47-68`

**业务逻辑**：

```
定时清理过期的非告警设备上报数据
    ↓
计算过期时间点（当前时间 - 保留天数）
    ↓
循环删除（最多100批）
    ↓
每批删除1000条
    ↓
删除数量 < 1000 时结束
```

**关键代码**：

```java
@XxlJob("clearDeviceDataJob")
public void clearDeviceDataJob() {
    int days = retainDays > 0 ? retainDays : 30;
    LocalDateTime expireTime = LocalDateTime.now().minusDays(days);
    log.info("设备上报数据定时清理开始, 保留天数={}, 过期时间点={}", days, expireTime);
    
    int total = 0;
    for (int i = 0; i < MAX_LOOP; i++) {
        int deleted;
        try {
            deleted = deviceDataMapper.clearExpiredDeviceData(expireTime, BATCH_SIZE);
        } catch (org.springframework.dao.DataAccessException e) {
            log.error("设备上报数据清理失败, 已删除={}, 过期时间点={}", total, expireTime, e);
            return;
        }
        total += deleted;
        if (deleted < BATCH_SIZE) {
            break;
        }
    }
    log.info("设备上报数据定时清理结束, 共删除 {} 条", total);
}
```

**SQL 实现**：

```sql
-- 修改点：原 SQL 为 delete from device_data where status != 2，
-- 无时间窗口、无条数限制，一次执行会清空全部历史数据并可能长时间锁表。
-- 现改为「仅删除保留期之前的数据」+「单批限量」
DELETE FROM device_data 
WHERE status != 2 AND create_time < #{expireTime} 
LIMIT #{batchSize}
```

**设计亮点**：
- ✅ **分批删除**：每批 1000 条，避免大事务锁表
- ✅ **最大循环限制**：最多 100 批，防止死循环
- ✅ **可配置保留天数**：`${zzyl.device-data.retain-days:30}`，默认 30 天
- ✅ **仅删除非告警数据**：`status != 2`，保留待处理告警
- ✅ **异常处理**：删除失败时记录日志并返回

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **清理失败时无告警通知** | 清理失败无感知 | 添加告警通知 |
| 2 | **删除数量无上限** | 虽然分批，但总数量可能很大（最多 100,000 条） | 添加每日删除上限 |

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 设备注册失败时回滚阿里云设备，但回滚可能也失败，形成孤儿设备 | `DeviceServiceImpl.java:58-68` | 数据不一致 |
| ⚠️ P2 | 设备更新无IDOR防护，攻击者可更新任意设备 | `DeviceServiceImpl.java:74-104` | 越权操作 |
| ⚠️ P2 | 设备删除无关联校验，删除时未检查是否有老人绑定 | `DeviceServiceImpl.java:153-162` | 数据悬空 |
| ⚠️ P2 | 删除告警规则无关联校验，删除时未检查是否有未处理告警 | `AlertRuleServiceImpl.java:34-37` | 告警丢失 |
| ⚠️ P2 | 告警规则启用/禁用无状态校验，当前状态已是目标状态时仍执行更新 | `AlertRuleServiceImpl.java:69-72` | 无效更新 |
| ⚠️ P2 | 设备数据无幂等性保障，重复消息会重复插入 | `AmqpClient.java:207` | 数据重复 |
| ⚠️ P2 | 告警规则无缓存，每条消息都查询数据库 | `AmqpClient.java:246-248` | 性能瓶颈 |
| ⚠️ P2 | Redis 缓存无 TTL（DEVICE_LASTDATA_CACHE_KEY） | `AmqpClient.java:224` | 内存无限增长 |
| ⚠️ P2 | 设备数据更新时硬编码 status="3" | `DeviceDataServiceImpl.java:71` | 可读性差 |
| ⚠️ P2 | 设备数据使用 fastjson（已知 CVE 风险） | `DeviceDataServiceImpl.java:66` | 安全漏洞 |
| ⚠️ P2 | 清理任务失败时无告警通知 | `DeviceDataClearJob.java:58-60` | 清理失败无感知 |
| ⚠️ P2 | 设备查询结果为空时返回 null | `DeviceServiceImpl.java:114` | 调用方需额外判空 |
| — | 告警规则更新已修复 IDOR 问题 | `AlertRuleServiceImpl.java:44` | ✅ 安全 |
| ✅ 通过 | CLIENT_ACKNOWLEDGE 模式确保消息可靠消费 | `AmqpClient.java:130` | ✅ 消息不丢失 |
| ✅ 通过 | 设备不存在时直接 ack 丢弃，避免无限重投 | `AmqpClient.java:185-188` | ✅ 避免死循环 |
| ✅ 通过 | 容器销毁时统一关闭 AMQP 连接 | `AmqpClient.java:502-512` | ✅ 避免连接泄漏 |
| ✅ 通过 | 启动失败不影响应用启动 | `AmqpClient.java:490-497` | ✅ 优雅降级 |
| ✅ 通过 | 分批删除设备数据，避免大事务锁表 | `DeviceDataClearJob.java:54-66` | ✅ 性能优化 |

### 6.2 设备管理与IoT检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **设备注册** | ⚠️ 部分 | 失败时回滚阿里云设备，但回滚可能也失败 |
| **设备更新** | ❌ 失败 | 无 IDOR 防护 |
| **设备删除** | ❌ 失败 | 无关联校验 |
| **设备查询** | ✅ 通过 | 批量查询避免 N+1 |
| **告警规则更新** | ✅ 通过 | 已修复 IDOR 问题 |
| **告警规则删除** | ❌ 失败 | 无关联校验 |
| **告警规则启用/禁用** | ⚠️ 部分 | 无状态校验 |
| **AMQP 消费** | ✅ 通过 | CLIENT_ACKNOWLEDGE 模式，同步处理 |
| **告警过滤** | ✅ 通过 | 生效时段、阈值、持续周期、沉默周期完整 |
| **设备数据清理** | ⚠️ 部分 | 分批删除，但失败无告警 |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **设备数据添加唯一键**：`iotId + functionName + alarmTime`，防止重复插入
- [ ] **告警规则添加缓存**：缓存到 Redis，定期刷新，避免每条消息查 DB
- [ ] **Redis 缓存设置 TTL**：`DEVICE_LASTDATA_CACHE_KEY` 设置过期时间
- [ ] **设备数据 status 硬编码改为常量**：抽取 `DEVICE_DATA_STATUS_PROCESSED = "3"`

### 7.2 短期（1-2 周）

- [ ] **设备更新添加 IDOR 防护**：校验设备归属
- [ ] **设备删除添加关联校验**：删除前检查绑定关系
- [ ] **告警规则删除添加关联校验**：删除前检查未处理告警
- [ ] **告警规则启用/禁用添加状态校验**：避免无效更新
- [ ] **设备查询结果为空时返回空 PageResponse**：避免调用方 NPE
- [ ] **清理任务失败添加告警通知**：及时感知清理失败

### 7.3 中期（1-2 月）

- [ ] **设备注册使用 Saga 模式**：确保阿里云与本地数据最终一致性
- [ ] **设备数据改为逻辑删除**：保留历史数据
- [ ] **告警过滤逻辑优化**：使用规则引擎（如 Drools）
- [ ] **WebSocket 推送添加错误处理和重试**：确保告警推送成功
- [ ] **AMQP 连接数改为可配置**：根据业务量动态调整

### 7.4 长期（2-3 月）

- [ ] **引入设备数据归档**：历史数据归档到冷存储
- [ ] **引入设备健康监控**：监控设备在线状态、数据上报频率
- [ ] **引入告警降噪算法**：基于历史数据减少误报
- [ ] **引入设备数据可视化**：实时展示设备数据趋势

---

## 八、附录：核心业务实体关系

### 8.1 设备-告警规则-设备数据关系

```
Device（设备）
  └── 1:N AlertRule（告警规则）
          └── 1:N DeviceData（设备数据）
                  ├── 0:正常
                  ├── 1:异常
                  ├── 2:待处理
                  └── 3:已处理
```

### 8.2 告警过滤流程

```
设备上报数据
    ↓
查询本地设备是否存在
    ↓ 不存在
丢弃消息（ack）
    ↓ 存在
查询告警规则（按 functionId + productKey）
    ↓
遍历告警规则
    ↓
检查生效时段 → 比较阈值 → 检查沉默周期 → 检查持续周期
    ↓
满足告警条件？
    ↓ 是
设置沉默周期缓存，返回待处理（status=2）
    ↓ 否
返回正常（status=0）或异常（status=1）
```

### 8.3 AMQP 消费流程

```
接收消息
    ↓
解析消息体（JSON → Content）
    ↓
查询本地设备
    ↓
遍历设备上报数据项
    ├── 告警过滤
    ├── 保存设备数据到 DB
    ├── WebSocket 推送告警（如果是告警）
    └── 更新 Redis 缓存（最新数据）
    ↓
手动 ack 确认消息
```

---

_本轮审查方式：设备管理模块审计（注册/更新/删除/查询全流程、阿里云 IoT SDK 集成、失败回滚机制）+ 告警规则管理模块审计（CRUD、IDOR 防护、状态校验）+ 设备数据消费模块审计（AMQP 连接管理、CLIENT_ACKNOWLEDGE 模式、同步处理、消息确认）+ 告警过滤逻辑审计（生效时段、阈值比较、持续周期、沉默周期）+ 设备数据管理模块审计（CRUD、状态机、fastjson 风险）+ 设备数据清理任务审计（分批删除、保留期配置、异常处理）。_
