# 第三十三轮审查结果（IoT/设备数据模块深度审查 + WebSocket 实现与健康检查 + 护理任务状态机 + 后端日志与监控审计）

> 本轮重点：IoT AMQP 设备数据消费链路审计、WebSocket 实时推送实现、护理任务状态机完整性、设备数据清理定时任务、后端日志配置、前端智能床 WebSocket 连接管理。

---

## 一、IoT/设备数据模块深度审查

### 1.1 AMQP 设备数据消费架构

```
┌─────────────────────────────────────────────────────────────────────┐
│                     IoT 设备数据消费架构                              │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  阿里云 IoT 平台                                                    │
│       │                                                             │
│       │ AMQP 协议                                                   │
│       ▼                                                             │
│  AmqpClient（JMS 客户端）                                           │
│       │                                                             │
│       ├─ 4 个连接（connectionCount=4）                              │
│       ├─ CLIENT_ACKNOWLEDGE 模式                                    │
│       ├─ 消费组 clientId = IP + PID                                 │
│       │                                                             │
│       ▼                                                             │
│  processMessage（消息处理）                                          │
│       │                                                             │
│       ├─ 1. 解析消息（JSON → Content）                              │
│       ├─ 2. 查询设备信息（deviceMapper.selectByDeviceIds）           │
│       ├─ 3. 告警过滤（alertFilter）                                  │
│       ├─ 4. 插入设备数据（deviceDataMapper.insert）                  │
│       ├─ 5. WebSocket 推送（告警时）                                 │
│       ├─ 6. Redis 缓存（最新数据）                                   │
│       └─ 7. 手动确认（message.acknowledge）                          │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 1.2 AmqpClient 设计分析

**文件**：`AmqpClient.java`

#### 1.2.1 连接管理

```java
// ✅ 多连接支持（4 个连接）
private static int connectionCount = 4;

// ✅ 连接持有，便于统一关闭
private final List<Connection> connections = new ArrayList<>();

// ✅ clientId 包含 IP + PID，避免多实例冲突
String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
clientId = InetAddress.getLocalHost().getHostAddress() + "-" + pid;
```

**设计亮点**：
- ✅ 多连接并发消费（4 个连接，支持 ~2000 QPS）
- ✅ clientId 包含 IP + PID，避免多实例部署时消费组冲突
- ✅ 连接持有，`@PreDestroy` 统一关闭，避免连接泄漏
- ✅ 启动异常捕获，AMQP 不可用时不会阻断应用启动

#### 1.2.2 消息确认模式

```java
// ✅ CLIENT_ACKNOWLEDGE 模式（手动确认）
Session session = connection.createSession(false, Session.CLIENT_ACKNOWLEDGE);

// ✅ 业务处理成功后手动确认
message.acknowledge();
```

**设计亮点**：
- ✅ 使用 `CLIENT_ACKNOWLEDGE` 模式，避免消息丢失
- ✅ 业务处理成功后手动确认，失败时不予确认触发重投
- ✅ 设备不存在时直接 ack 丢弃，避免无限重投

#### 1.2.3 消息处理流程

```java
private void processMessage(Message message) {
    // 1. 解析消息
    byte[] body = message.getBody(byte[].class);
    String content = new String(body);
    Content c = JSONUtil.toBean(content, Content.class);
    
    // 2. 查询设备信息
    List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(c.getIotId()));
    if (ObjectUtil.isEmpty(devices)) {
        logger.warn("设备不存在，丢弃消息, iotId={}", c.getIotId());
        message.acknowledge();  // ← 丢弃无效消息
        return;
    }
    
    // 3. 告警过滤 + 插入数据 + WebSocket 推送 + Redis 缓存
    c.getItems().forEach((key, value) -> {
        Integer status = alertFilter(key, value, c);
        DeviceData build = DeviceData.builder()...build();
        deviceDataMapper.insert(build);
        
        // WebSocket 推送告警
        if (Integer.valueOf(2).equals(status) && Integer.valueOf(1).equals(device.getLocationType())) {
            webSocketServer.sendToAllClient(strings[0]);
        }
        
        list.add(deviceDataVo);
    });
    
    // 4. Redis 缓存最新数据
    redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, c.getIotId(), JSONUtil.toJsonStr(list));
    
    // 5. 手动确认
    message.acknowledge();
}
```

**设计亮点**：
- ✅ 设备不存在时丢弃消息，避免无限重投
- ✅ 告警时 WebSocket 实时推送
- ✅ Redis 缓存最新设备数据
- ✅ 手动确认保证消息不丢失

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **无幂等性保障** | 重复消息会导致重复数据 | 添加唯一键（iotId + functionName + alarmTime） |
| 2 | **无批量插入** | 每条数据单独插入，性能差 | 改为批量插入 |
| 3 | **Redis Hash 无 TTL** | 设备数据缓存无限增长 | 添加 TTL 或定期清理 |
| 4 | **WebSocket 同步发送** | 阻塞消费线程 | 改为异步发送 |

### 1.3 告警过滤逻辑分析

**文件**：`AmqpClient.java:240-406`

```java
private Integer alertFilter(String key, Content.Item value, Content content) {
    AtomicReference<Integer> finalStatus = new AtomicReference<>(0);  // 0:正常 1:异常 2:待处理
    
    // 查询告警规则
    List<AlertRule> alertRules = alertRuleMapper.selectByFunctionId(key, content.getIotId(), content.getProductKey());
    List<AlertRule> allDeviceAlertRules = alertRuleMapper.selectByFunctionId(key, "-1", content.getProductKey());
    alertRules.addAll(allDeviceAlertRules);
    
    alertRules.forEach(alertRule -> {
        // 1. 检查生效时段
        // 2. 检查阈值
        // 3. 检查沉默周期
        // 4. 检查持续周期（采样聚合）
        // 5. 触发告警
    });
    
    return finalStatus.get();
}
```

**设计亮点**：
- ✅ 支持设备级 + 产品级告警规则
- ✅ 生效时段过滤
- ✅ 沉默周期避免重复告警
- ✅ 持续周期 + 数据聚合避免误报
- ✅ 安全解析沉默周期配置（`parseSilentMinutes`）

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **告警规则无缓存** | 每条消息都查询 Redis/DB | 缓存告警规则到 Redis |
| 2 | **采样数据无 TTL** | `aggTimeKey` 和 `aggCountkey` 可能无限增长 | 添加 TTL |

### 1.4 设备数据清理定时任务

**文件**：`DeviceDataClearJob.java`

```java
@XxlJob("clearDeviceDataJob")
public void clearDeviceDataJob() {
    int days = retainDays > 0 ? retainDays : 30;
    LocalDateTime expireTime = LocalDateTime.now().minusDays(days);
    
    int total = 0;
    for (int i = 0; i < MAX_LOOP; i++) {  // 最多 100 批
        int deleted = deviceDataMapper.clearExpiredDeviceData(expireTime, BATCH_SIZE);  // 每批 1000 条
        total += deleted;
        if (deleted < BATCH_SIZE) break;
    }
}
```

**SQL**：

```sql
DELETE FROM device_data 
WHERE status != 2 AND create_time < #{expireTime} 
LIMIT #{batchSize}
```

**设计亮点**：
- ✅ 分批删除（每批 1000 条），避免大事务锁表
- ✅ 循环上限（100 批），防止死循环
- ✅ 保留告警数据（`status != 2`）
- ✅ 可配置保留天数（`zzyl.device-data.retain-days:30`）
- ✅ 异常时提前退出，避免无限重试

---

## 二、WebSocket 实现与健康检查审计

### 2.1 WebSocket 服务端分析

**文件**：`WebSocketServer.java`

```java
@ServerEndpoint("/ws/{sid}")
@Component
public class WebSocketServer {
    // ✅ 线程安全的 ConcurrentHashMap
    private static final Map<String, Session> sessionMap = new ConcurrentHashMap<>();
    
    @OnOpen
    public void onOpen(Session session, @PathParam("sid") String sid) {
        sessionMap.put(sid, session);
    }
    
    @OnMessage
    public void onMessage(String message, @PathParam("sid") String sid) {
        sessionMap.get(sid).getBasicRemote().sendText("你好");  // ← 仅测试响应
    }
    
    @OnClose
    public void onClose(@PathParam("sid") String sid) {
        sessionMap.remove(sid);
    }
    
    // 群发（告警推送）
    public void sendToAllClient(String message) {
        Collection<Session> sessions = sessionMap.values();
        for (Session session : sessions) {
            session.getBasicRemote().sendText(message);
        }
    }
}
```

**设计亮点**：
- ✅ 线程安全的 `ConcurrentHashMap`
- ✅ 连接管理（onOpen/onClose）
- ✅ 群发功能（告警推送）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无心跳检测** | 死连接无法检测，占用资源 | 添加心跳机制（ping/pong） |
| 2 | **无连接数限制** | 恶意连接可耗尽资源 | 限制最大连接数 |
| 3 | **无身份认证** | 任何人可连接 | 添加 Token 认证 |
| 4 | **同步发送阻塞** | 阻塞消费线程 | 改为异步发送（`session.getAsyncRemote()`） |
| 5 | **无重连机制** | 网络波动后连接断开 | 前端添加重连逻辑 |
| 6 | **群发无失败处理** | 单个发送失败影响其他 | 捕获单个异常继续发送 |

### 2.2 前端智能床 WebSocket 分析

**文件**：`smartBed/index.vue`

```typescript
// ✅ 组件卸载时关闭 WebSocket
onUnmounted(() => {
  clearInterval(timerId.value)
  if (socket.value) {
    socket.value.close()
    socket.value = null
  }
})

onMounted(() => {
  const clientId = Math.random().toString(36).substr(2)
  socket.value = new WebSocket(`${import.meta.env.VITE_APP_SOCKET_URL}/ws/${clientId}`)
  socket.value.onmessage = (event) => {
    userStore.setUnusualFloorId(event.data)
  }
})
```

**设计亮点**：
- ✅ 组件卸载时关闭 WebSocket（已修复 P1）
- ✅ 使用随机 clientId
- ✅ 接收告警消息更新 Store

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **无心跳检测** | 添加定时 ping |
| 2 | **无重连机制** | 断线后自动重连 |
| 3 | **无错误处理** | 添加 `onerror` 处理 |
| 4 | **clientId 随机性不足** | 使用 UUID |

---

## 三、护理任务状态机审计

### 3.1 状态定义

**文件**：`NursingTaskServiceImpl.java`

```java
/** 待执行 */
private static final Integer NURSING_TASK_STATUS_PENDING = 1;
/** 已执行 */
private static final Integer NURSING_TASK_STATUS_DONE = 2;
/** 已取消 */
private static final Integer NURSING_TASK_STATUS_CANCELLED = 3;
```

### 3.2 状态机转换图

```
┌─────────────────────────────────────────────────────────────────────┐
│                     护理任务状态机                                    │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│   创建任务                                                          │
│       │                                                             │
│       ▼                                                             │
│   ┌─────────┐                                                       │
│   │ 待执行  │  status = 1                                           │
│   └────┬────┘                                                       │
│        │                                                            │
│        ├──── executeTask() ────▶ ┌─────────┐                        │
│        │                         │ 已执行  │ status = 2              │
│        │                         └─────────┘                        │
│        │                                                            │
│        ├──── cancelTask() ─────▶ ┌─────────┐                        │
│        │                         │ 已取消  │ status = 3              │
│        │                         └─────────┘                        │
│        │                                                            │
│        └──── rescheduleTime() ──▶ 待执行（时间更新）                 │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 3.3 状态机校验分析

#### 3.3.1 取消任务

```java
public void cancelTask(Long taskId, String reason) {
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    // ✅ 状态机校验：仅待执行可取消
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许取消, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法取消");
    }
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ 状态机校验：仅待执行（status=1）可取消
- ✅ 防止已执行任务被抹掉
- ✅ 防止已取消任务被重复取消

#### 3.3.2 任务改期

```java
public void rescheduleTask(Long taskId, LocalDateTime newTime) {
    // ✅ 参数校验
    if (newTime == null) {
        throw new BaseException("请选择新的执行时间");
    }
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    // ✅ 状态机校验：仅待执行可改期
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许改期, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法改期");
    }
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ 参数校验（newTime 非空）
- ✅ 状态机校验：仅待执行可改期

#### 3.3.3 任务执行

```java
public void executeTask(Long taskId, LocalDateTime newTime, String image, String mark) {
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    // ✅ 状态机校验：仅待执行可执行
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法重复执行");
    }
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ 状态机校验：仅待执行可执行
- ✅ 防止重复执行

### 3.4 状态机完整性评估

| 转换 | 是否允许 | 校验 | 评分 |
|---|---|---|---|
| 待执行 → 已执行 | ✅ | ✅ 有校验 | ⭐⭐⭐⭐⭐ |
| 待执行 → 已取消 | ✅ | ✅ 有校验 | ⭐⭐⭐⭐⭐ |
| 待执行 → 待执行（改期） | ✅ | ✅ 有校验 | ⭐⭐⭐⭐⭐ |
| 已执行 → 待执行 | ❌ | ✅ 已拦截 | ⭐⭐⭐⭐⭐ |
| 已执行 → 已取消 | ❌ | ✅ 已拦截 | ⭐⭐⭐⭐⭐ |
| 已取消 → 待执行 | ❌ | ✅ 已拦截 | ⭐⭐⭐⭐⭐ |
| 已取消 → 已执行 | ❌ | ✅ 已拦截 | ⭐⭐⭐⭐⭐ |

**结论**：✅ **状态机完整，所有非法转换均已拦截**

---

## 四、后端日志与监控审计

### 4.1 Logback 配置分析

**文件**：`logback.xml`

```xml
<configuration>
    <!-- 控制台输出 -->
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{50}-%msg%n</pattern>
    </appender>
    
    <!-- 文件输出（按天滚动） -->
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <FileNamePattern>${LOG_HOME}/zzyl.log.%d{yyyy-MM-dd}.log</FileNamePattern>
        <MaxHistory>30</MaxHistory>  <!-- 保留 30 天 -->
        <MaxFileSize>10MB</MaxFileSize>
    </appender>
    
    <!-- MyBatis SQL 日志 -->
    <logger name="com.apache.ibatis" level="TRACE" />
    <logger name="java.sql.Connection" level="DEBUG" />
    <logger name="java.sql.Statement" level="DEBUG" />
    <logger name="java.sql.PreparedStatement" level="DEBUG" />
    
    <root level="info">
        <appender-ref ref="STDOUT" />
        <appender-ref ref="FILE" />
    </root>
</configuration>
```

**设计亮点**：
- ✅ 按天滚动日志文件
- ✅ 保留 30 天历史
- ✅ 单文件最大 10MB
- ✅ 控制台 + 文件双输出

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **SQL 日志生产环境开启** | 性能下降 + 敏感数据泄露 | Profile 区分或生产关闭 |
| 2 | **无日志脱敏** | 手机号/身份证明文 | 添加脱敏 Layout |
| 3 | **无异步日志** | 高并发阻塞风险 | 添加 AsyncAppender |
| 4 | **无日志分级存储** | ERROR 日志难以筛选 | 添加 ERROR 级别独立文件 |
| 5 | **无 ELK 集成** | 日志分散在本地 | 添加 Logstash appender |

### 4.2 日志脱敏审计

**审查结果**：❌ **无日志脱敏**

| 敏感数据类型 | 是否脱敏 | 建议 |
|---|---|---|
| 手机号 | ❌ | 添加脱敏（138****1234） |
| 身份证号 | ❌ | 添加脱敏（110***********1234） |
| 银行卡号 | ❌ | 添加脱敏 |
| 密码 | ❌ | 禁止打印 |

### 4.3 监控端点审计

**审查结果**：❌ **无 Spring Boot Actuator**

| 监控端点 | 状态 | 建议 |
|---|---|---|
| `/actuator/health` | ❌ | 添加 Actuator |
| `/actuator/metrics` | ❌ | 添加 Actuator |
| `/actuator/prometheus` | ❌ | 添加 Prometheus 支持 |
| 自定义 MonitorController | ✅ | 已有，但无认证 |

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | WebSocket 无心跳检测 | `WebSocketServer.java` | 死连接占用资源 |
| ⚠️ P2 | WebSocket 无连接数限制 | `WebSocketServer.java` | 恶意连接耗尽资源 |
| ⚠️ P2 | WebSocket 同步发送阻塞 | `WebSocketServer.java:66-75` | 阻塞消费线程 |
| ⚠️ P2 | 设备数据无幂等性保障 | `AmqpClient.java` | 重复数据 |
| ⚠️ P2 | Redis Hash 无 TTL | `AmqpClient.java:224` | 内存无限增长 |
| ⚠️ P2 | 告警规则无缓存 | `AmqpClient.java:246-248` | 每条消息查 DB |
| ⚠️ P2 | SQL 日志生产环境开启 | `logback.xml:42-45` | 性能下降 + 敏感数据泄露 |
| ⚠️ P2 | 无日志脱敏 | `logback.xml` | 手机号/身份证明文 |
| ⚠️ P2 | 无异步日志 | `logback.xml` | 高并发阻塞风险 |
| ⚠️ P2 | 无 Spring Boot Actuator | 全局 | 缺少标准化健康检查 |
| ⚠️ P2 | 前端 WebSocket 无重连机制 | `smartBed/index.vue` | 断线后无法恢复 |
| — | AMQP 消费链路完善 | `AmqpClient.java` | ✅ 多连接、手动确认、异常处理 |
| — | 设备数据清理任务完善 | `DeviceDataClearJob.java` | ✅ 分批删除、循环上限 |
| — | 护理任务状态机完整 | `NursingTaskServiceImpl.java` | ✅ 所有非法转换已拦截 |
| — | 告警过滤逻辑完善 | `AmqpClient.java:240-406` | ✅ 沉默周期、持续周期 |

### 5.2 IoT 与 WebSocket 检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **AMQP 消费** | ✅ 通过 | 多连接、手动确认、异常处理 |
| **告警过滤** | ✅ 通过 | 沉默周期、持续周期、安全解析 |
| **设备数据清理** | ✅ 通过 | 分批删除、循环上限、可配置保留期 |
| **WebSocket 服务端** | ⚠️ 部分 | 无心跳、无连接限制、同步发送 |
| **WebSocket 前端** | ⚠️ 部分 | 无重连、无心跳 |
| **护理任务状态机** | ✅ 通过 | 所有非法转换已拦截 |
| **日志配置** | ⚠️ 部分 | SQL 日志生产开启、无脱敏、无异步 |
| **监控端点** | ⚠️ 部分 | 有自定义 Monitor，无 Actuator |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **关闭 SQL 日志**：生产环境关闭 MyBatis SQL 日志
- [ ] **添加日志脱敏**：手机号、身份证号脱敏
- [ ] **WebSocket 添加心跳**：检测死连接
- [ ] **WebSocket 添加连接数限制**：防止恶意连接

### 6.2 短期（1-2 周）

- [ ] **设备数据添加幂等性**：唯一键（iotId + functionName + alarmTime）
- [ ] **告警规则添加缓存**：Redis 缓存告警规则
- [ ] **Redis Hash 添加 TTL**：设备数据缓存设置过期时间
- [ ] **WebSocket 改为异步发送**：使用 `getAsyncRemote()`
- [ ] **前端 WebSocket 添加重连机制**：断线自动重连
- [ ] **添加异步日志**：AsyncAppender

### 6.3 中期（1-2 月）

- [ ] **引入 Spring Boot Actuator**：标准化健康检查
- [ ] **添加 Prometheus 支持**：指标监控
- [ ] **ELK 日志收集**：集中日志管理
- [ ] **WebSocket 添加身份认证**：Token 验证

### 6.4 长期（2-3 月）

- [ ] **日志分级存储**：ERROR 独立文件
- [告警规则引擎优化](https://)：支持更复杂的告警逻辑
- [ ] **设备数据批量插入**：提升消费性能

---

## 七、附录：WebSocket 最佳实践示例

### 7.1 服务端心跳检测

```java
@OnOpen
public void onOpen(Session session, @PathParam("sid") String sid) {
    sessionMap.put(sid, session);
    // 添加心跳检测
    session.getUserProperties().put("lastHeartbeat", System.currentTimeMillis());
}

@OnMessage
public void onMessage(String message, @PathParam("sid") String sid) {
    if ("ping".equals(message)) {
        sessionMap.get(sid).getBasicRemote().sendText("pong");
        session.getUserProperties().put("lastHeartbeat", System.currentTimeMillis());
    }
}

// 定时检测死连接
@Scheduled(fixedRate = 60000)
public void checkDeadConnections() {
    long now = System.currentTimeMillis();
    sessionMap.forEach((sid, session) -> {
        Long lastHeartbeat = (Long) session.getUserProperties().get("lastHeartbeat");
        if (lastHeartbeat == null || now - lastHeartbeat > 120000) {
            sessionMap.remove(sid);
            try { session.close(); } catch (IOException e) { }
        }
    });
}
```

### 7.2 前端重连机制

```typescript
const connectWebSocket = () => {
  const clientId = crypto.randomUUID()
  socket.value = new WebSocket(`${import.meta.env.VITE_APP_SOCKET_URL}/ws/${clientId}`)
  
  socket.value.onmessage = (event) => {
    userStore.setUnusualFloorId(event.data)
  }
  
  socket.value.onclose = () => {
    // 断线重连（指数退避）
    setTimeout(connectWebSocket, 5000)
  }
  
  socket.value.onerror = () => {
    socket.value?.close()
  }
}

// 心跳检测
const heartbeatInterval = setInterval(() => {
  if (socket.value?.readyState === WebSocket.OPEN) {
    socket.value.send('ping')
  }
}, 30000)

onUnmounted(() => {
  clearInterval(heartbeatInterval)
  socket.value?.close()
})
```

---

_本轮审查方式：AMQP 消费链路全量审计（AmqpClient.java 513 行）+ WebSocket 服务端全量审计 + 前端智能床 WebSocket 审计 + 护理任务状态机全量审计（NursingTaskServiceImpl.java 434 行）+ 设备数据清理任务审计 + Logback 配置审计 + 日志脱敏扫描。_
