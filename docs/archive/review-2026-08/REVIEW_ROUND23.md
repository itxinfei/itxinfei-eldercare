# 第二十三轮审查结果（监控告警与可观测性体系 + 日志治理 + 定时任务监控 + WebSocket 健康 + 前端错误处理）

> 本轮重点：监控体系完整性评估、日志配置生产环境适配、定时任务可观测性、WebSocket 连接健康、全局异常处理安全、前端错误监控、告警机制缺失分析。

---

## 一、监控体系现状

### 1.1 监控能力矩阵

| 维度 | 现状 | 工具 | 评分 |
|---|---|---|---|
| **健康检查** | ❌ 无标准端点 | 无 Actuator | ⭐ |
| **指标采集** | ❌ 无 | 无 Micrometer/Prometheus | ⭐ |
| **自定义监控** | ✅ 有 | MonitorController（Redis/服务器/在线用户） | ⭐⭐⭐ |
| **日志收集** | ❌ 无 | 本地文件，无 ELK | ⭐⭐ |
| **链路追踪** | ❌ 无 | 无 SkyWalking/Zipkin | ⭐ |
| **前端监控** | ❌ 无 | 无 Sentry/ARMS | ⭐ |
| **告警通知** | ❌ 无 | 无邮件/短信/钉钉 | ⭐ |
| **APM** | ❌ 无 | 无 SkyWalking/Pinpoint | ⭐ |

### 1.2 关键缺失

| # | 缺失项 | 影响 | 建议 |
|---|---|---|---|
| 1 | Spring Boot Actuator | 无标准化健康检查、指标、环境信息 | 引入 `spring-boot-starter-actuator` |
| 2 | Micrometer + Prometheus | 无法采集 JVM/HTTP/缓存指标 | 引入 Prometheus 抓取 |
| 3 | Grafana | 无可视化仪表盘 | 部署 Grafana + 预制面板 |
| 4 | ELK/EFK | 日志分散、无法集中检索 | 引入 Filebeat + Elasticsearch + Kibana |
| 5 | SkyWalking | 无分布式链路追踪 | 引入 SkyWalking Agent |
| 6 | Sentry | 无前端错误监控 | 引入 Sentry SDK |
| 7 | Alertmanager | 无告警通知 | 配置 Prometheus Alertmanager |

---

## 二、MonitorController 深度分析

### 2.1 端点清单

**文件**：`MonitorController.java`

| 端点 | 功能 | 数据源 | 评分 |
|---|---|---|---|
| `/monitor/redis` | Redis 内存/连接数/键数量 | `RedisConnection.info()` | ⭐⭐⭐⭐ |
| `/monitor/server` | CPU/内存/磁盘/JVM | oshi + ManagementFactory | ⭐⭐⭐⭐ |
| `/monitor/online-users` | 在线用户统计 | `redisTemplate.keys()` | ⭐⭐ |

### 2.2 安全风险评估（🔴 P1）

**问题**：MonitorController 无认证保护，暴露敏感信息。

```java
@RestController
@RequestMapping("/monitor")
public class MonitorController {
    // ← 无 @PreAuthorize，无 IP 白名单，任何人可访问
    
    @GetMapping("/server")
    public ResponseResult<Map<String, Object>> serverInfo() {
        // 暴露 CPU 型号、内存大小、JVM 版本、线程数
        // 暴露磁盘总大小、已用空间
        // 这些信息可被用于漏洞扫描和攻击面分析
    }
    
    @GetMapping("/redis")
    public ResponseResult<Map<String, Object>> redisInfo() {
        // 暴露 Redis 版本、内存使用、连接数
        // 暴露键数量（业务规模）
    }
}
```

**风险**：
- 服务器架构信息泄露（CPU、内存、JVM 版本）
- Redis 部署信息泄露（版本、连接数、键数量）
- 在线用户列表泄露（用户名/会话标识）
- 攻击者可据此定向利用已知漏洞

**修复建议**：

```java
@RestController
@RequestMapping("/monitor")
public class MonitorController {

    @Value("${zzyl.monitor.allowed-ips:127.0.0.1}")
    private String[] allowedIps;

    @GetMapping("/server")
    public ResponseResult<Map<String, Object>> serverInfo(HttpServletRequest request) {
        // IP 白名单校验
        if (!isIpAllowed(request.getRemoteAddr(), allowedIps)) {
            return ResponseResult.error("Forbidden");
        }
        // ... 原有逻辑
    }
    
    // 或引入 Spring Security 保护
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/server")
    public ResponseResult<Map<String, Object>> serverInfo() { ... }
}
```

### 2.3 性能风险

**问题**：`onlineUsers()` 使用 `redisTemplate.keys()`。

```java
@GetMapping("/online-users")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Set<String> keys = redisTemplate.keys(UserCacheConstant.USER_TOKEN + "*");
    // ↑ KEYS 命令阻塞 Redis，键数量多时性能灾难
}
```

**修复建议**：

```java
// 方案 1：使用 SCAN 游标（推荐）
@GetMapping("/online-users")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Set<String> keys = new HashSet<>();
    ScanOptions options = ScanOptions.scanOptions()
        .match(UserCacheConstant.USER_TOKEN + "*")
        .count(100)
        .build();
    Cursor<byte[]> cursor = redisTemplate.executeWithStickyConnection(
        connection -> connection.scan(options)
    );
    while (cursor.hasNext()) {
        keys.add(new String(cursor.next()));
    }
    cursor.close();
    // ...
}

// 方案 2：维护独立计数器（最优）
// 登录时 INCR online_user_count，登出时 DECR
@GetMapping("/online-users")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Long count = redisTemplate.opsForValue().get("online_user_count");
    result.put("onlineCount", count == null ? 0 : count);
}
```

---

## 三、日志配置生产环境适配

### 3.1 Logback 配置分析

**文件**：`logback.xml`

| 配置项 | 当前值 | 生产环境风险 | 评分 |
|---|---|---|---|
| **root level** | `info` | ✅ 合适 | ⭐⭐⭐⭐ |
| **SQL 日志** | `java.sql.PreparedStatement=DEBUG` | 🔴 性能下降 + 敏感数据泄露 | ⭐ |
| **MyBatis 日志** | `com.apache.ibatis=TRACE` | 🔴 打印完整参数（含密码/手机号） | ⭐ |
| **Hibernate 日志** | `org.hibernate.*=DEBUG/TRACE` | 🔴 未使用 Hibernate 但开启 | ⭐ |
| **日志文件保留** | `MaxHistory=30` | ✅ 合适 | ⭐⭐⭐⭐ |
| **日志文件大小** | `MaxFileSize=10MB` | ✅ 合适 | ⭐⭐⭐⭐ |
| **异步日志** | 未配置 | 🟡 高并发阻塞风险 | ⭐⭐ |
| **日志脱敏** | 未配置 | 🔴 手机号/身份证明文 | ⭐ |

### 3.2 生产环境修复建议

```xml
<!-- 生产环境 Profile：logback-prod.xml -->
<configuration>
    <!-- 关闭 SQL 日志 -->
    <logger name="java.sql.PreparedStatement" level="WARN"/>
    <logger name="java.sql.Statement" level="WARN"/>
    <logger name="java.sql.Connection" level="WARN"/>
    <logger name="com.apache.ibatis" level="WARN"/>
    <logger name="org.hibernate" level="WARN"/>
    
    <!-- 业务日志保持 INFO -->
    <logger name="com.zzyl" level="INFO"/>
    
    <!-- 异步日志（提升性能） -->
    <appender name="ASYNC_FILE" class="ch.qos.logback.classic.AsyncAppender">
        <queueSize>512</queueSize>
        <discardingThreshold>0</discardingThreshold>
        <appender-ref ref="FILE"/>
    </appender>
    
    <root level="info">
        <appender-ref ref="STDOUT"/>
        <appender-ref ref="ASYNC_FILE"/>
    </root>
</configuration>
```

### 3.3 日志脱敏建议

```java
// 自定义 Layout 脱敏
public class SensitiveLogLayout extends PatternLayout {
    private static final Pattern PHONE_PATTERN = Pattern.compile("(\\d{3})\\d{4}(\\d{4})");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("(\\d{6})\\d{8}(\\d{4})");
    
    @Override
    public String doLayout(ILoggingEvent event) {
        String message = super.doLayout(event);
        message = PHONE_PATTERN.matcher(message).replaceAll("$1****$2");
        message = ID_CARD_PATTERN.matcher(message).replaceAll("$1********$2");
        return message;
    }
}
```

---

## 四、全局异常处理安全分析

### 4.1 堆栈泄露（🔴 P1）

**文件**：`GlobalExceptionHandler.java:117-130`

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(MapUtil.<String, Object>builder()
            .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
            .put("msg", ExceptionUtil.stacktraceToString(exception))  // ← 完整堆栈返回客户端
            .build());
}
```

**风险**：
- 暴露完整 Java 堆栈（类名、方法名、行号）
- 暴露框架版本（Spring/MyBatis）
- 暴露 SQL 语句（可能含表名、字段名）
- 暴露内部 IP/路径

**修复建议**：

```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Object> handleUnknownException(Exception exception) {
    // 仅记录日志，返回通用错误信息
    log.error("系统异常 -> ", exception);
    
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(MapUtil.<String, Object>builder()
            .put("code", HttpStatus.INTERNAL_SERVER_ERROR.value())
            .put("msg", "系统繁忙，请稍后重试")  // ← 通用提示
            .build());
}
```

### 4.2 HTTP 状态码与 body code 不一致

| 异常类型 | HTTP 状态码 | Body Code | 问题 |
|---|---|---|---|
| `FileNotFoundException` | 500 | 400 | 不一致 |
| `DuplicateKeyException` | 200 | 500 | 严重不一致 |
| `AccessDeniedException` | 401 | 401 | ✅ 一致 |
| `BaseException` | 200 | 自定义 | ⚠️ 业务异常返回 200 |

**修复建议**：统一状态码语义。

### 4.3 日志对象重复定义

```java
@Slf4j  // ← Lombok 自动生成 log
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    // ↑ 重复定义，@Slf4j 已生成
```

**修复**：删除手动定义，保留 `@Slf4j`。

---

## 五、定时任务可观测性

### 5.1 定时任务清单

| 任务 | 调度方式 | 频率 | 功能 | 评分 |
|---|---|---|---|---|
| **BillJob** | `@XxlJob` | 月度 | 生成月度账单和护理任务 | ⭐⭐⭐⭐ |
| **OrderJob** | `@Scheduled` | 每分钟 | 超时关单 + 完成订单 | ⭐⭐⭐ |
| **TradeJob** | `@XxlJob` | 配置 | 查询支付/退款状态 | ⭐⭐⭐⭐ |
| **ContractJob** | `@Scheduled` | 每小时 | 合同状态推进 | ⭐⭐⭐ |
| **ReservationJob** | `@XxlJob` | 配置 | 预约过期 | ⭐⭐⭐ |
| **DeviceDataClearJob** | `@XxlJob` | 配置 | 设备数据清理 | ⭐⭐⭐⭐⭐ |

### 5.2 框架混用问题（⚠️ P2）

**问题**：`@Scheduled` 与 `@XxlJob` 混用。

| 任务 | 当前方式 | 问题 |
|---|---|---|
| `OrderJob` | `@Scheduled` | 无分片、无控制台、无失败告警 |
| `ContractJob` | `@Scheduled` | 无分片、无控制台、无失败告警 |
| 其余 4 个 | `@XxlJob` | ✅ 有分片、有控制台、有重试 |

**建议**：统一迁移到 XXL-Job。

### 5.3 监控缺失

**问题**：
- ❌ 无任务执行时长监控
- ❌ 无任务执行失败告警（仅 log.error）
- ❌ 无任务执行成功率统计
- ❌ 无任务执行记录持久化（除 XXL-Job 控制台）

**建议**：

```java
@XxlJob("createMothBillAndTaskJob")
public void createMothBillAndTaskJob() {
    long startTime = System.currentTimeMillis();
    try {
        // ... 业务逻辑
        long duration = System.currentTimeMillis() - startTime;
        log.info("任务执行完成, 耗时={}ms", duration);
        
        // 推送指标到 Prometheus
        MeterRegistry.counter("job.bill.success").increment();
        Timer.builder("job.bill.duration")
            .register(meterRegistry)
            .record(duration, TimeUnit.MILLISECONDS);
    } catch (Exception e) {
        MeterRegistry.counter("job.bill.failure").increment();
        // 推送告警到钉钉/企业微信
        alertService.sendAlert("月度账单任务失败", e.getMessage());
        throw e;
    }
}
```

---

## 六、WebSocket 连接健康

### 6.1 实现分析

**文件**：`WebSocketServer.java`

```java
@ServerEndpoint("/ws/{sid}")
@Component
public class WebSocketServer {

    private static final Map<String, Session> sessionMap = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("sid") String sid) {
        sessionMap.put(sid, session);
        // ← 无连接数上限限制
    }

    @OnClose
    public void onClose(@PathParam("sid") String sid) {
        sessionMap.remove(sid);
    }

    public void sendToAllClient(String message) {
        for (Session session : sessionMap.values()) {
            session.getBasicRemote().sendText(message);
            // ← 同步发送，无超时控制
            // ← 无发送失败统计
        }
    }
}
```

### 6.2 风险清单

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | 无连接数上限 | 资源耗尽 | 配置 `maxSessionCount` |
| 2 | 无心跳检测 | 僵尸连接 | 实现 ping/pong |
| 3 | 无连接时长统计 | 无法监控 | 记录连接时间 |
| 4 | 同步发送无超时 | 阻塞业务 | 改用异步 + 超时 |
| 5 | 无发送失败告警 | 消息丢失无感知 | 失败计数 + 告警 |
| 6 | 无认证 | 未授权连接 | JWT 校验 |

### 6.3 改进建议

```java
@ServerEndpoint("/ws/{sid}")
@Component
public class WebSocketServer {

    private static final int MAX_SESSIONS = 1000;
    private static final Map<String, Session> sessionMap = new ConcurrentHashMap<>();
    private static final Map<String, Long> connectTimeMap = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("sid") String sid) {
        if (sessionMap.size() >= MAX_SESSIONS) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.TRY_AGAIN_LATER, "连接数超限"));
            } catch (IOException e) {
                log.error("关闭超限连接失败", e);
            }
            return;
        }
        sessionMap.put(sid, session);
        connectTimeMap.put(sid, System.currentTimeMillis());
        
        // 配置超时
        session.setMaxIdleTimeout(300_000);  // 5 分钟无消息断开
        log.info("客户端 {} 建立连接, 当前连接数={}", sid, sessionMap.size());
    }

    @OnClose
    public void onClose(@PathParam("sid") String sid) {
        sessionMap.remove(sid);
        connectTimeMap.remove(sid);
        log.info("客户端 {} 断开连接, 当前连接数={}", sid, sessionMap.size());
    }

    // 异步群发 + 超时
    public void sendToAllClient(String message) {
        sessionMap.forEach((sid, session) -> {
            if (session.isOpen()) {
                session.getAsyncRemote().sendText(message, result -> {
                    if (!result.isOK()) {
                        log.error("向客户端 {} 发送消息失败", sid, result.getException());
                    }
                });
            }
        });
    }
    
    // 监控指标
    public int getSessionCount() {
        return sessionMap.size();
    }
}
```

---

## 七、Druid 监控配置

### 7.1 当前状态

**文件**：`application-example.yml`

```yaml
spring:
  datasource:
    druid:
      driver-class-name: com.mysql.jdbc.Driver
      url: jdbc:mysql://...
      username: ${MYSQL_USERNAME:root}
      password: ${MYSQL_PASSWORD:}
      # ← 缺少连接池参数
      # ← 缺少监控配置
```

### 7.2 建议配置

```yaml
spring:
  datasource:
    druid:
      # 连接池配置
      initial-size: 5
      min-idle: 5
      max-active: 20
      max-wait: 60000
      validation-query: SELECT 1
      test-while-idle: true
      test-on-borrow: false
      test-on-return: false
      
      # 监控配置
      filters: stat,wall
      
      # 监控页面（生产环境应加认证或关闭）
      stat-view-servlet:
        enabled: true
        url-pattern: /druid/*
        login-username: ${DRUID_USERNAME:admin}
        login-password: ${DRUID_PASSWORD:}
        allow: ${DRUID_ALLOWED_IPS:127.0.0.1}
        
      # 慢 SQL 记录
      filter:
        stat:
          enabled: true
          slow-sql-millis: 1000
          log-slow-sql: true
```

---

## 八、前端错误处理

### 8.1 现状

| 维度 | 现状 | 评分 |
|---|---|---|
| **全局错误捕获** | ❌ 无 `app.config.errorHandler` | ⭐ |
| **Vue 错误边界** | ❌ 无 `onErrorCaptured` | ⭐ |
| **Promise 未捕获** | ❌ 无 `unhandledrejection` 监听 | ⭐ |
| **API 错误上报** | ❌ 无 | ⭐ |
| **用户行为日志** | ❌ 无 | ⭐ |

### 8.2 建议实现

```typescript
// src/main.ts
import App from './App.vue'

const app = createApp(App)

// Vue 错误捕获
app.config.errorHandler = (err, instance, info) => {
  console.error('Vue Error:', err, info)
  // 上报到 Sentry
  Sentry.captureException(err, {
    contexts: { vue: { componentName: instance?.$options?.__name, info } }
  })
}

// Promise 未捕获
window.addEventListener('unhandledrejection', (event) => {
  console.error('Unhandled Promise Rejection:', event.reason)
  Sentry.captureException(event.reason)
})
```

```typescript
// src/utils/request.ts 错误上报
service.interceptors.response.use(
  response => response,
  error => {
    // 上报 API 错误
    Sentry.captureException(error, {
      tags: { type: 'api_error' },
      extra: {
        url: error.config?.url,
        status: error.response?.status,
        data: error.response?.data
      }
    })
    return Promise.reject(error)
  }
)
```

---

## 九、告警机制设计

### 9.1 告警规则建议

| 级别 | 场景 | 阈值 | 通知方式 |
|---|---|---|---|
| **P0** | 服务不可用 | 健康检查失败 1 分钟 | 电话 + 短信 + 钉钉 |
| **P0** | 数据库连接失败 | 连续 3 次 | 电话 + 短信 + 钉钉 |
| **P1** | 接口错误率 > 5% | 5 分钟 | 短信 + 钉钉 |
| **P1** | 定时任务失败 | 单次 | 钉钉 + 邮件 |
| **P2** | 慢 SQL > 1s | 10 分钟 | 邮件 |
| **P2** | Redis 内存 > 80% | 5 分钟 | 钉钉 |
| **P3** | 磁盘使用率 > 85% | 10 分钟 | 邮件 |

### 9.2 告警通知渠道

| 渠道 | 适用场景 | 工具 |
|---|---|---|
| **电话** | P0 紧急 | 阿里云语音/腾讯云 |
| **短信** | P0/P1 紧急 | 阿里云短信/腾讯云 |
| **钉钉** | P1/P2 重要 | 钉钉机器人 |
| **企业微信** | P1/P2 重要 | 企业微信机器人 |
| **邮件** | P2/P3 一般 | SMTP |

---

## 十、可观测性架构建议

### 10.1 推荐技术栈

```
┌─────────────────────────────────────────────────────────────┐
│                        前端层                                │
│  Vue 3 + Sentry SDK + 用户行为日志                           │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                      Nginx / Gateway                        │
│  访问日志 + 错误日志 + 限流                                  │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                      Spring Boot 应用                        │
│  Actuator + Micrometer + SkyWalking Agent                   │
│  Logback → Filebeat                                         │
└─────────────────────────────────────────────────────────────┘
                              │
              ┌───────────────┼───────────────┐
              ▼               ▼               ▼
┌──────────────────┐ ┌──────────────────┐ ┌──────────────────┐
│   Prometheus     │ │   SkyWalking     │ │   Elasticsearch  │
│   指标采集        │ │   链路追踪        │ │   日志存储        │
└──────────────────┘ └──────────────────┘ └──────────────────┘
              │               │               │
              └───────────────┼───────────────┘
                              ▼
┌─────────────────────────────────────────────────────────────┐
│        Grafana（可视化） + Alertmanager（告警）              │
└─────────────────────────────────────────────────────────────┘
```

### 10.2 引入优先级

| 阶段 | 时间 | 内容 |
|---|---|---|
| **第一阶段** | 1 周 | Spring Boot Actuator + 健康检查 |
| **第二阶段** | 2 周 | Prometheus + Grafana + 基础指标 |
| **第三阶段** | 2 周 | ELK 日志收集 |
| **第四阶段** | 2 周 | SkyWalking 链路追踪 |
| **第五阶段** | 1 周 | Sentry 前端监控 |
| **第六阶段** | 1 周 | Alertmanager 告警通知 |

---

## 十一、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| 🔴 P1 | MonitorController 无认证，暴露服务器/JVM/Redis 信息 | `MonitorController.java` | 需修复 |
| 🔴 P1 | GlobalExceptionHandler 返回完整堆栈 | `GlobalExceptionHandler.java:128` | 需修复 |
| 🔴 P1 | SQL 日志生产环境开启 | `logback.xml:42-45` | 需修复 |
| ⚠️ P2 | 无 Spring Boot Actuator | `pom.xml` | 建议引入 |
| ⚠️ P2 | 无 Micrometer/Prometheus | `pom.xml` | 建议引入 |
| ⚠️ P2 | 无日志脱敏 | `logback.xml` | 建议添加 |
| ⚠️ P2 | 无异步日志 | `logback.xml` | 建议添加 |
| ⚠️ P2 | 定时任务框架混用 | `OrderJob/ContractJob` | 建议统一 |
| ⚠️ P2 | 定时任务无失败告警 | 6 个 Job 类 | 建议添加 |
| ⚠️ P2 | WebSocket 无心跳/连接数限制 | `WebSocketServer.java` | 建议添加 |
| ⚠️ P2 | 无链路追踪 | 全项目 | 建议引入 |
| ⚠️ P2 | 无前端错误监控 | 前端项目 | 建议引入 |
| ⚠️ P2 | 无告警通知渠道 | 全项目 | 建议引入 |
| ⚠️ P2 | Druid 监控未配置 | `application.yml` | 建议配置 |
| ⚠️ P2 | HTTP 状态码与 body code 不一致 | `GlobalExceptionHandler.java` | 建议修复 |
| ⚠️ P2 | 日志对象重复定义 | `GlobalExceptionHandler.java:22,28` | 建议修复 |
| — | MonitorController 自定义监控端点 | `MonitorController.java` | ✅ 功能可用 |
| — | XXL-Job 控制台管理 | 4 个 XxlJob | ✅ 分片广播 |
| — | 日志文件滚动配置 | `logback.xml` | ✅ 30天保留 |

---

## 十二、监控引入检查清单

### 部署前必须

- [ ] MonitorController 添加认证（IP 白名单或 Spring Security）
- [ ] GlobalExceptionHandler 关闭堆栈返回
- [ ] 生产环境关闭 SQL 日志
- [ ] 添加 `/health` 健康检查端点

### 短期（1-2 周）

- [ ] 引入 Spring Boot Actuator
- [ ] 配置 Prometheus 抓取
- [ ] 部署 Grafana 基础面板
- [ ] 定时任务失败告警

### 中期（1-2 月）

- [ ] ELK 日志收集
- [ ] SkyWalking 链路追踪
- [ ] Sentry 前端监控
- [ ] Alertmanager 告警通知

### 长期（2-3 月）

- [ ] 日志脱敏
- [ ] 异步日志
- [ ] 用户行为分析
- [ ] 智能告警（异常检测）

---

_本轮审查方式：监控体系全量扫描 + 日志配置安全审计 + 定时任务可观测性分析 + WebSocket 健康评估 + 前端错误处理审计 + 告警机制设计。_
