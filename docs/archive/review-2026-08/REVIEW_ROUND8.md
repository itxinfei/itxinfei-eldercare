# 第八轮审查结果（后端 Controller 规范 + 前端路由守卫 + WebSocket/定时任务 + 监控面板）

> 本轮重点：后端 Controller 层校验规范一致性、前端路由权限守卫、WebSocket 并发安全、定时任务设计、系统监控面板、Activiti 工作流集成。

---

## 一、MonitorController 使用 `redisTemplate.keys()`（P2，性能反模式）

### 1.1 问题描述

**文件**：`zzyl-web/src/main/java/com/zzyl/controller/MonitorController.java:143`

```java
@GetMapping("/online-users")
@ApiOperation("在线用户监控")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Map<String, Object> result = new LinkedHashMap<>();
    Set<String> keys = redisTemplate.keys(UserCacheConstant.USER_TOKEN + "*");  // ← 性能反模式
    result.put("onlineCount", keys == null ? 0 : keys.size());
    result.put("onlineUsers", keys == null ? new java.util.ArrayList<>() : keys);
    return ResponseResult.success(result);
}
```

### 1.2 风险

- **`KEYS` 命令是 O(N) 操作**：遍历整个 keyspace，键数量大时（百万级）会阻塞 Redis 单线程
- **生产环境禁用**：Redis 官方文档明确建议生产环境禁用 `KEYS`，改用 `SCAN`
- **监控接口高频调用**：前端可能轮询（如每 30 秒），加剧阻塞风险

### 1.3 修复建议

**方案 A：使用 SCAN 迭代**
```java
@GetMapping("/online-users")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Map<String, Object> result = new LinkedHashMap<>();
    int count = 0;
    List<String> users = new ArrayList<>();
    ScanOptions options = ScanOptions.scanOptions()
        .match(UserCacheConstant.USER_TOKEN + "*")
        .count(100)  // 每次扫描 100 个
        .build();
    try (Cursor<String> cursor = redisTemplate.scan(options)) {
        while (cursor.hasNext()) {
            String key = cursor.next();
            users.add(key);
            count++;
            if (count >= 1000) break;  // 限制最大返回数
        }
    }
    result.put("onlineCount", count);
    result.put("onlineUsers", users);
    return ResponseResult.success(result);
}
```

**方案 B：维护独立计数器（推荐）**
```java
// 登录时
redisTemplate.opsForValue().increment("stats:online_count");
redisTemplate.opsForSet().add("stats:online_users", username);

// 登出时
redisTemplate.opsForValue().decrement("stats:online_count");
redisTemplate.opsForSet().remove("stats:online_users", username);

// 查询时（O(1)）
@GetMapping("/online-users")
public ResponseResult<Map<String, Object>> onlineUsers() {
    Map<String, Object> result = new LinkedHashMap<>();
    Long count = redisTemplate.opsForValue().get("stats:online_count");
    Set<String> users = redisTemplate.opsForSet().members("stats:online_users");
    result.put("onlineCount", count == null ? 0 : count);
    result.put("onlineUsers", users == null ? new ArrayList<>() : users);
    return ResponseResult.success(result);
}
```

---

## 二、CheckInController 校验不一致（P2）

### 2.1 问题描述

**文件**：`zzyl-web/src/main/java/com/zzyl/controller/CheckInController.java`

| 方法 | 路径 | `@Valid` | 问题 |
|---|---|---|---|
| `createCheckIn` | POST `/checkIn/create` | ❌ 缺失 | `CheckInDto` 未校验 |
| `review` | POST `/checkIn/review` | ❌ 缺失 | `CheckInDto` 未校验 |
| `checkIn` | POST `/checkIn` | ✅ 有 | `CheckInConfigDto` 已校验 |
| `sign` | POST `/checkIn/sign` | ✅ 有 | `ContractDto` 已校验 |

### 2.2 风险

- `createCheckIn` 和 `review` 是核心业务入口，未校验可能导致：
  - 必填字段为空（如 `elderId`、`name`）
  - 非法格式数据进入 Service 层
  - 数据库约束异常上抛为 500

### 2.3 修复建议

```java
@PostMapping("/create")
@ApiOperation(value = "申请入住", notes = "传入入住对象")
public ResponseResult<CheckInVo> createCheckIn(
        @RequestBody @Valid @ApiParam(value = "入住对象", required = true) CheckInDto checkInDto) {
    return checkInService.createCheckIn(checkInDto);
}

@PostMapping("/review")
@ApiOperation(value = "评估", notes = "传入入住对象")
public ResponseResult<CheckInVo> review(
        @RequestBody @Valid @ApiParam(value = "入住对象", required = true) CheckInDto checkInDto) {
    return checkInService.review(checkInDto);
}
```

---

## 三、WebSocketServer 同步广播无超时（P2）

### 3.1 问题描述

**文件**：`zzyl-service/src/main/java/com/zzyl/websocket/WebSocketServer.java:66-75`

```java
public void sendToAllClient(String message) {
    Collection<Session> sessions = sessionMap.values();
    for (Session session : sessions) {
        try {
            session.getBasicRemote().sendText(message);  // ← 同步阻塞
        } catch (Exception e) {
            log.error("群发消息失败", e);
        }
    }
}
```

### 3.2 风险

- **同步阻塞**：单个 session 网络慢会阻塞整个广播循环
- **无超时控制**：`getBasicRemote()` 默认无超时，客户端无响应时线程挂起
- **异常隔离不足**：单个 session 失败不影响其他，但慢客户端会拖慢所有

### 3.3 修复建议

**方案 A：设置发送超时**
```java
public void sendToAllClient(String message) {
    Collection<Session> sessions = sessionMap.values();
    for (Session session : sessions) {
        if (!session.isOpen()) continue;
        try {
            session.getAsyncRemote().setSendTimeout(5000);  // 5 秒超时
            session.getAsyncRemote().sendText(message);  // 异步发送
        } catch (Exception e) {
            log.error("群发消息失败", e);
        }
    }
}
```

**方案 B：使用线程池并发发送**
```java
private static final ExecutorService WS_EXECUTOR = Executors.newFixedThreadPool(4);

public void sendToAllClient(String message) {
    Collection<Session> sessions = sessionMap.values();
    List<CompletableFuture<Void>> futures = sessions.stream()
        .filter(Session::isOpen)
        .map(session -> CompletableFuture.runAsync(() -> {
            try {
                session.getBasicRemote().sendText(message);
            } catch (Exception e) {
                log.error("发送消息到 {} 失败", session.getId(), e);
            }
        }, WS_EXECUTOR))
        .collect(Collectors.toList());
    CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
}
```

---

## 四、permission.ts 死代码（P2）

### 4.1 问题描述

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/store/modules/permission.ts:40-118`

`initCurrentRoutes()` 方法中有大量注释掉的死代码（约 80 行），影响可读性。

### 4.2 修复建议

删除注释掉的旧实现，保留当前有效代码：

```typescript
initCurrentRoutes() {
    const childrenRoutes = this.routers.filter((item) =>
        window.location.hash.includes(item.path)
    )
    const currentRoutes = childrenRoutes.length
        ? childrenRoutes[0].children
        : []

    const haveParent = currentRoutes.filter((item) => item.parent)
    const noHaveParent = currentRoutes.filter((item) => !item.parent)
    haveParent.forEach((item) => {
        noHaveParent.forEach((item1) => {
            if (item1.name === item.parent) {
                if (
                    item1.children &&
                    !item1.children.filter((item2) => item2.name === item.name).length
                ) {
                    item1.children.push(item)
                } else {
                    item1.children = [{ ...item }]
                }
            }
        })
    })
    this.childrenRoutes = noHaveParent
}
```

---

## 五、良好实践确认

### 5.1 WebSocketServer 并发安全（✅）

**文件**：`WebSocketServer.java:26`

```java
private static final Map<String, Session> sessionMap = new ConcurrentHashMap<>();
```

- ✅ 使用 `ConcurrentHashMap` 保证线程安全
- ✅ `onOpen`/`onClose`/`sendToAllClient` 并发调用安全

### 5.2 BillJob 分页游标（✅）

**文件**：`BillJob.java:48-84`

- ✅ 分页游标分批处理（`pageSize = 200`）
- ✅ 账单与任务独立 try-catch，避免连带失败
- ✅ 统计成功/失败数，便于监控

### 5.3 OrderJob 异常隔离（✅）

**文件**：`OrderJob.java:59-65`

- ✅ 先关支付渠道、再关本地订单（防资损）
- ✅ 关单失败时 `continue`，不影响其他订单
- ✅ 失败订单留待下轮重试

### 5.4 Activiti 集成规范（✅）

**文件**：`ActFlowCommServiceImpl.java`

- ✅ `@Transactional` 类级别事务
- ✅ 使用 SLF4J 日志（无 System.out）
- ✅ 流程部署/启动/任务处理分离清晰

### 5.5 MonitorController 安全（✅）

**文件**：`MonitorController.java`

- ✅ 不暴露密钥等敏感信息
- ✅ 只读操作，无副作用
- ✅ 使用 oshi 库获取系统指标（跨平台）

### 5.6 前端路由懒加载（✅）

**文件**：`src/router/index.ts:30`

```typescript
component: () => import('@/pages/login/index.vue')
```

- ✅ 所有路由使用动态 import
- ✅ 代码分割，首屏加载快

### 5.7 权限 store 菜单过滤（✅）

**文件**：`src/store/modules/permission.ts:124-186`

- ✅ 基于后端菜单树过滤本地路由
- ✅ 不再硬编码 `roles=['all']`
- ✅ 支持持久化恢复

### 5.8 前端监控页面（✅）

**文件**：`src/pages/monitor/index.vue`

- ✅ 使用 TDesign 组件（t-card、t-progress、t-tag）
- ✅ 空状态处理（`v-if="serverData"` + `t-empty`）
- ✅ 手动刷新按钮（不自动轮询）
- ✅ 字节格式化（`formatBytes`）和运行时长格式化（`formatUptime`）

---

## 六、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | MonitorController 使用 `redisTemplate.keys()`（性能反模式） | `MonitorController.java:143` | 新发现 |
| P2 | CheckInController 部分方法缺少 `@Valid` | `CheckInController.java:44,51` | 新发现 |
| P2 | WebSocketServer 同步广播无超时 | `WebSocketServer.java:66` | 新发现 |
| P2 | permission.ts 有大量死代码 | `permission.ts:40-118` | 新发现 |
| — | WebSocketServer 使用 ConcurrentHashMap（线程安全） | `WebSocketServer.java:26` | ✅ |
| — | BillJob 分页游标 + 异常隔离 | `BillJob.java:48` | ✅ |
| — | OrderJob 先关渠道再关订单（防资损） | `OrderJob.java:59` | ✅ |
| — | Activiti 集成规范 | `ActFlowCommServiceImpl.java` | ✅ |
| — | MonitorController 不暴露敏感信息 | `MonitorController.java` | ✅ |
| — | 前端路由懒加载 | `router/index.ts:30` | ✅ |
| — | 权限 store 菜单过滤 | `permission.ts:124` | ✅ |
| — | 前端监控页面设计良好 | `monitor/index.vue` | ✅ |

---

## 七、八轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 23 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描 Controller 和 Job 文件。_
