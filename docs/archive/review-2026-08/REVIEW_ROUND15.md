# 第十五轮审查结果（C 端客户门户 + WebSocket 实现 + 请求拦截器 + MyBatis-Plus 迁移 + 日志配置）

> 本轮重点：C 端客户门户安全机制、WebSocket 并发安全、前端请求拦截器设计、MyBatis-Plus 渐进迁移、Logback 日志配置。

---

## 一、C 端客户门户（✅ 优秀，安全机制完善）

### 1.1 控制器清单

| Controller | 路径 | 功能 | IDOR 防护 |
|---|---|---|---|
| **CustomerBillController** | `/customer/bill` | 账单查询/支付 | ✅ ElderOwnershipGuard |
| **CustomOrderController** | `/customer/orders` | 订单 CRUD + 退款 | ✅ ElderOwnershipGuard |
| **CustomerAiChatController** | `/customer/ai` | AI 智能助手 | ✅ 登录态 |
| **CustomerContractController** | `/customer/contract` | 合同查看 | ✅ ElderOwnershipGuard |
| **CustomerRoomTypeController** | `/customer/room-type` | 房型查看 | ✅ 公开 |
| **CustomerReservationController** | `/customer/reservation` | 预约管理 | ✅ ElderOwnershipGuard |
| **CustomerUserController** | `/customer/user` | 用户信息 | ✅ 登录态 |
| **MemberElderController** | `/customer/member-elder` | 老人绑定 | ✅ ElderOwnershipGuard |

### 1.2 退款接口安全设计（✅ 优秀）

**文件**：`CustomOrderController.java:155-197`

```java
@PostMapping("refund")
public ResponseResult refundTrading(@RequestBody TradingVo tradingVo) {
    // 1. 订单存在性检查
    OrderVo orderById = orderService.getOrderById(productOrderNo);
    if (ObjectUtil.isEmpty(orderById)) {
        throw new BaseException("订单不存在");
    }
    
    // 2. 状态校验（仅待执行订单可退款）
    if (orderById.getStatus() > OrderStatus.PENDING_DO.getCode()) {
        throw new BaseException("已执行的订单不可退款");
    }
    
    // 3. 分布式锁（防止重复退款）
    String key = TradingCacheConstant.REFUND_PAY + productOrderNo;
    RLock lock = redissonClient.getFairLock(key);
    boolean locked = false;
    try {
        locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
        if (!locked) {
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        tradingVo.setCreateType(1);
        return ResponseResult.success(wechatCommonPayHandler.refundTrading(tradingVo));
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();  // 恢复中断标志
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    } finally {
        if (locked && lock.isHeldByCurrentThread()) {  // 仅持有锁时释放
            lock.unlock();
        }
    }
}
```

**安全机制**：
- ✅ 订单存在性检查
- ✅ 状态校验（仅 PENDING_DO 之前可退款）
- ✅ 分布式锁（Redisson 公平锁）
- ✅ tryLock 超时控制
- ✅ 中断标志恢复
- ✅ finally 安全释放锁（仅持有锁时释放）

### 1.3 账单 IDOR 防护（✅ 优秀）

**文件**：`CustomerBillController.java:55-64`

```java
@GetMapping("/{id}")
public ResponseResult<BillVo> getById(@PathVariable Long id) {
    BillVo billVo = billService.selectByPrimaryKey(id);
    if (billVo == null) {
        throw new BaseException("账单不存在");
    }
    elderOwnershipGuard.assertOwns(billVo.getElderId());  // ← 归属校验
    return ResponseResult.success(billVo);
}
```

**防护机制**：
- ✅ 查询账单
- ✅ 校验账单所属老人是否为当前会员绑定的家人
- ✅ 防止 IDOR 越权查看他人账单

---

## 二、WebSocket 实现（✅ 良好）

### 2.1 并发安全设计

**文件**：`WebSocketServer.java`

```java
@Component
@ServerEndpoint("/ws/{sid}")
public class WebSocketServer {

    // 线程安全的 ConcurrentHashMap
    private static final Map<String, Session> sessionMap = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("sid") String sid) {
        log.info("客户端：{} 建立连接", sid);
        sessionMap.put(sid, session);
    }

    @OnMessage
    public void onMessage(String message, @PathParam("sid") String sid) {
        try {
            sessionMap.get(sid).getBasicRemote().sendText("你好");
        } catch (Exception e) {
            log.error("向客户端 {} 发送消息失败", sid, e);
        }
    }

    @OnClose
    public void onClose(@PathParam("sid") String sid) {
        log.info("连接断开:{}", sid);
        sessionMap.remove(sid);
    }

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
}
```

### 2.2 评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **数据结构** | ⭐⭐⭐⭐⭐ | ConcurrentHashMap 线程安全 |
| **连接管理** | ⭐⭐⭐⭐⭐ | onOpen/onClose 正确维护 sessionMap |
| **消息发送** | ⭐⭐⭐ | 同步阻塞，无超时控制（之前已记录） |
| **异常隔离** | ⭐⭐⭐⭐ | 单条失败不影响其他 |

### 2.3 已知问题

- ⚠️ `sendToAllClient` 同步阻塞无超时（之前已记录为 P2）
- ⚠️ smartBed 组件销毁时未关闭 WebSocket（之前已记录为 P1）

---

## 三、前端请求拦截器（✅ 优秀）

### 3.1 Token 过期处理

**文件**：`request/index.ts:127-150`

```typescript
requestInterceptors: (config, options) => {
    const user = JSON.parse(localStorage.getItem('user') || '{}')
    
    // Token 过期校验
    if (user && user.tokenExpireAt && Date.now() > user.tokenExpireAt) {
        localStorage.removeItem('user')
        if (!requestRedirecting) {
            requestRedirecting = true
            router.push('/login')
            setTimeout(() => {
                requestRedirecting = false
            }, 1500)
        }
        throw new Error('token expired')  // ← 中断请求
    }
    
    // Token 缺失校验
    if (!user || !user.token) {
        if (!requestRedirecting) {
            requestRedirecting = true
            router.push('/login')
            setTimeout(() => {
                requestRedirecting = false
            }, 1500)
        }
        throw new Error('token missing')
    }
    
    // 添加 Authorization 头
    config.headers.Authorization = `Bearer ${user.token}`
    return config
}
```

**设计亮点**：
- ✅ Token 过期校验（基于 tokenExpireAt）
- ✅ Token 缺失校验
- ✅ 并发跳转去重（requestRedirecting 标志）
- ✅ 中断请求（throw Error，不 return config）
- ✅ 清理过期用户信息

### 3.2 响应处理

```typescript
transformRequestHook: (res, options) => {
    const { data } = res
    if (!data) {
        throw new Error('请求接口错误')
    }
    
    const { code } = data
    if (code === 500) {
        return data  // 返回错误数据
    }
    
    const hasSuccess = data && code === 200
    if (hasSuccess) {
        return data
    }
    
    throw new Error(`请求接口错误, 错误码: ${code}`)
}
```

**设计亮点**：
- ✅ 统一响应格式处理
- ✅ 区分成功/失败/500 错误
- ✅ 抛出错误供上层 catch

---

## 四、MyBatis-Plus 渐进迁移（✅ 良好）

### 4.1 迁移状态

| 模块 | Mapper 类型 | 实体注解 | 评分 |
|---|---|---|---|
| **AI 知识库** | BaseMapper | @TableName | ⭐⭐⭐⭐⭐ |
| **视频监控** | BaseMapper | @TableName | ⭐⭐⭐⭐⭐ |
| **菜品** | BaseMapper | @TableName | ⭐⭐⭐⭐⭐ |
| **套餐** | BaseMapper | @TableName | ⭐⭐⭐⭐⭐ |
| **点餐** | BaseMapper | @TableName | ⭐⭐⭐⭐⭐ |
| **账单** | 原生 XML | 无 | ⭐⭐⭐⭐ |
| **订单** | 原生 XML | 无 | ⭐⭐⭐⭐ |
| **老人** | 原生 XML | 无 | ⭐⭐⭐⭐ |

### 4.2 MyBatis-Plus Mapper 示例

**文件**：`VideoDeviceMapper.java`

```java
public interface VideoDeviceMapper extends BaseMapper<VideoDevice> {
}
```

**文件**：`VideoDevice.java`

```java
@TableName("video_device")
public class VideoDevice {
    @TableId(type = IdType.AUTO)
    private Long id;
    // ...
}
```

### 4.3 配置

**文件**：`application-example.yml:60-74`

```yaml
mybatis-plus:
  mapper-locations: classpath*:mapper*/*Mapper.xml
  type-aliases-package: com.zzyl.entity
  configuration:
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
    map-underscore-to-camel-case: true
  global-config:
    db-config:
      id-type: auto  # 数据库自增
```

**设计亮点**：
- ✅ 渐进迁移（新模块用 MyBatis-Plus，旧模块保持原生 XML）
- ✅ 配置兼容（mapper-locations 同时支持 XML）
- ✅ 主键策略统一（AUTO_INCREMENT）

---

## 五、Logback 日志配置（✅ 良好）

### 5.1 配置详情

**文件**：`logback.xml`

| 配置项 | 值 | 说明 |
|---|---|---|
| **日志路径** | `../logs` | 相对路径 |
| **文件名** | `zzyl.log.%d{yyyy-MM-dd}.log` | 按天滚动 |
| **保留天数** | 30 天 | MaxHistory |
| **单文件大小** | 10MB | MaxFileSize |
| **输出格式** | `%d [%thread] %-5level %logger{50}-%msg%n` | 标准格式 |
| **日志级别** | INFO | root 级别 |

### 5.2 评估

- ✅ 按天滚动 + 按大小分割
- ✅ 保留 30 天历史
- ✅ 控制台 + 文件双输出
- ⚠️ SQL 日志级别为 DEBUG/TRACE（生产环境应关闭）
- ⚠️ 无异步输出（高并发可能影响性能）

### 5.3 潜在问题

**问题**：SQL 日志在生产环境开启

```xml
<logger name="com.apache.ibatis" level="TRACE" />
<logger name="java.sql.Connection" level="DEBUG" />
<logger name="java.sql.Statement" level="DEBUG" />
<logger name="java.sql.PreparedStatement" level="DEBUG" />
```

**风险**：
- 高并发场景下日志量大
- 影响性能
- 可能泄露敏感数据（如密码）

**修复建议**：生产环境关闭 SQL 日志

```xml
<logger name="com.apache.ibatis" level="WARN" />
<logger name="java.sql.Connection" level="WARN" />
<logger name="java.sql.Statement" level="WARN" />
<logger name="java.sql.PreparedStatement" level="WARN" />
```

或使用 Profile 区分：

```xml
<springProfile name="dev">
    <logger name="com.apache.ibatis" level="TRACE" />
</springProfile>
<springProfile name="prod">
    <logger name="com.apache.ibatis" level="WARN" />
</springProfile>
```

---

## 六、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | SQL 日志在生产环境开启 | `logback.xml:42-45` | 新发现 |
| — | C 端退款接口安全机制完善 | `CustomOrderController.java:155` | ✅ |
| — | C 端账单 IDOR 防护完整 | `CustomerBillController.java:62` | ✅ |
| — | WebSocket 并发安全 | `WebSocketServer.java:26` | ✅ |
| — | 前端请求拦截器 Token 过期处理 | `request/index.ts:127` | ✅ |
| — | MyBatis-Plus 渐进迁移 | 5 个新模块 | ✅ |
| — | Logback 日志配置规范 | `logback.xml` | ✅ |

---

## 七、十五轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 46 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码、定时任务框架混用、前端组件重复、错误处理模式不一致、try/finally 无 catch、表单无校验、dish_ids 违反 1NF、elder_name 冗余、设备数据 Hash 无 TTL、前端字典结构不一致、SQL 日志生产环境开启 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### C 端安全评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **IDOR 防护** | ⭐⭐⭐⭐⭐ | ElderOwnershipGuard 统一校验 |
| **退款安全** | ⭐⭐⭐⭐⭐ | 分布式锁 + 状态校验 + 安全释放 |
| **Token 处理** | ⭐⭐⭐⭐⭐ | 过期校验 + 并发去重 |

### 技术栈迁移评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **MyBatis-Plus** | ⭐⭐⭐⭐⭐ | 渐进迁移，新模块统一 |
| **配置兼容** | ⭐⭐⭐⭐⭐ | XML + MyBatis-Plus 共存 |
| **日志配置** | ⭐⭐⭐⭐ | 规范，SQL 日志需优化 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描 C 端控制器、WebSocket、MyBatis-Plus、日志配置。_
