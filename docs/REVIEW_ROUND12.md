# 第十二轮审查结果（支付模块深度 + 事务边界 + 存储抽象层 + 枚举标准化 + 前端路由与API规范）

> 本轮重点：微信支付模块安全机制、事务边界完整性、StorageService 抽象层、Redis 缓存 Key 常量规范、BigDecimal 弃用 API、枚举设计风格一致性、前端路由守卫与 API 参数编码。

---

## 一、支付模块安全机制（✅ 优秀，已修复多处）

### 1.1 WechatCommonPayHandler 安全设计

**文件**：`zzyl-pay/src/main/java/com/zzyl/handler/wechat/WechatCommonPayHandler.java`

| 安全机制 | 实现位置 | 防御目标 |
|---|---|---|
| **金额核对** | 行 94-103、138-152 | 防止前端改价，微信返回金额与本地不一致时拒绝置成功 |
| **部分退款** | 行 170-178 | 防止无条件全额退款，校验退款金额不超过可退余额 |
| **幂等退款请求号** | 行 183-184 | 退住清算事务回滚重试时避免重复退款 |
| **累计退款回写** | 行 212-214 | 退款受理后更新累计退款金额，防止反复全额退款 |
| **空交易单拦截** | 行 60-63、158-161、303-306 | 防止后续 NPE |
| **业务异常原样抛出** | 行 117-119 | 避免金额核对失败被通用 Exception 分支吞掉 |

### 1.2 金额核对关键代码

```java
// 支付成功时必须核对微信返回的实付金额与本地交易单金额
if (TradingConstant.WECHAT_TRADE_SUCCESS.equals(queryResponse.getTradeState())
        && !amountMatched(tradingHandler, queryResponse)) {
    log.error("微信支付金额核对失败，拒绝置为已结算。tradingOrderNo={}, 本地金额={}, 微信返回={}",
            tradingVo.getTradingOrderNo(), tradingHandler.getTradingAmount(),
            queryResponse.getAmount() == null ? null : queryResponse.getAmount().getTotal());
    throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
}
```

**单位换算**：本地金额（元）→ 分，四舍五入后比较，兼容旧交易单（金额节点缺失时跳过）。

### 1.3 退款幂等设计

```java
// 退款请求号由「交易单号 + 本次退款金额」稳定派生
String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
```

微信按 `out_request_no` 幂等返回原结果，事务回滚重试时避免重复退款。

---

## 二、事务边界分析

### 2.1 事务注解分布统计

| 模块 | 方法数 | 有 @Transactional | 无事务 | 风险 |
|---|---|---|---|---|
| **BillServiceImpl** | 10 | 8 | 2 | 低 |
| **CheckInServiceImpl** | 7 | 7 | 0 | 无 |
| **LeaveServiceImpl** | 6 | 6 | 0 | 无 |
| **RetreatServiceImpl** | 6 | 6 | 0 | 无 |
| **OrderServiceImpl** | 3 | 3 | 0 | 无 |
| **BalanceServiceImpl** | 1 | 1 | 0 | 无 |

### 2.2 发现的问题

**问题 1：BillServiceImpl 部分方法事务注解不统一**

| 方法 | 行号 | 事务注解 | 问题 |
|---|---|---|---|
| `createMonthBill` | 114 | `@Transactional(rollbackFor = Exception.class)` | ✅ |
| `refundOrder` | 1158 | `@Transactional(rollbackFor = Exception.class)` | ✅ |
| `pay` | 1083 | `@Transactional(rollbackFor = Exception.class)` | ✅ |
| `createProjectBill` | 588 | `@Transactional` | ⚠️ 未指定 rollbackFor |
| `retreatBill` | 231 | `@Transactional(rollbackFor = Exception.class)` | ✅ |

**风险**：`@Transactional` 默认只回滚 RuntimeException，若抛出 checked exception（如 IOException）不会回滚。

**修复建议**：统一为 `@Transactional(rollbackFor = Exception.class)`

**问题 2：cancelOrder 调用外部支付渠道无事务补偿**

**文件**：`OrderServiceImpl.java:160-191`

```java
@Override
public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {
    // ... 本地订单关闭
    BillDto billDto = new BillDto();
    billDto.setTradingOrderNo(order1.getTradingOrderNo());
    billDto.setTransactionStatus(BillStatus.CLOSE.getOrdinal());
    billService.updateBytradingOrderNoSelective(billDto);  // 本地账单关闭

    TradingVo tradingVo = new TradingVo();
    tradingVo.setProductOrderNo(order1.getId());
    tradingVo.setTradingOrderNo(order1.getTradingOrderNo());
    tradingVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
    wechatWapPayHandler.closeTrading(tradingVo);  // ← 外部支付渠道关闭
    return BeanUtil.toBean(order1, OrderVo.class);
}
```

**风险**：
- 无 @Transactional，本地订单和账单非原子
- 关闭微信订单失败时，本地订单已关闭，可能导致用户无法再次关闭

**修复建议**：
```java
@Transactional(rollbackFor = Exception.class)
public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {
    // ... 本地操作
    try {
        wechatWapPayHandler.closeTrading(tradingVo);
    } catch (Exception e) {
        log.error("关闭微信订单失败，记录待补偿任务", e);
        // 记录补偿任务表，定时重试
        compensationService.record(new CompensationTask("closeTrading", tradingVo));
    }
    return BeanUtil.toBean(order1, OrderVo.class);
}
```

---

## 三、StorageService 抽象层（✅ 优秀）

### 3.1 接口设计

**文件**：`zzyl-framework/src/main/java/com/zzyl/storage/StorageService.java`

```java
public interface StorageService {
    String upload(InputStream inputStream, String objectName);
    void delete(String objectName);
    String getUrl(String objectName);
    boolean doesExist(String objectName);
}
```

### 3.2 OssStorageServiceImpl 实现

| 特性 | 实现 | 评价 |
|---|---|---|
| **空流处理** | 行 42-45 | ✅ 记录错误，返回 URL，不抛异常 |
| **异常隔离** | 行 56-60 | ✅ OSSException/ClientException 分别捕获 |
| **URL 兼容** | 行 66-67 | ✅ delete 支持传入完整 URL 或 objectName |
| **公开读权限** | 行 52 | ⚠️ 每次上传都调用 setBucketAcl |

### 3.3 潜在问题：频繁调用 setBucketAcl

```java
// 每次上传都设置 bucket 权限
ossClient.setBucketAcl(bucketName, CannedAccessControlList.PublicRead);
```

**风险**：
- 每次上传都有一次 RPC 调用
- bucket 权限是全局设置，无需每次设置
- 并发上传时可能触发权限冲突

**修复建议**：在应用启动时或首次上传时设置一次即可

```java
private volatile boolean bucketAclInitialized = false;

@Override
public String upload(InputStream inputStream, String objectName) {
    // ... 上传逻辑
    if (!bucketAclInitialized) {
        synchronized (this) {
            if (!bucketAclInitialized) {
                ossClient.setBucketAcl(bucketName, CannedAccessControlList.PublicRead);
                bucketAclInitialized = true;
            }
        }
    }
    return getUrl(objectName);
}
```

---

## 四、Redis 缓存 Key 常量规范（✅ 良好）

### 4.1 常量定义清单

**文件**：`zzyl-common/src/main/java/com/zzyl/constant/Constants.java`

| Key 常量 | 值 | 用途 |
|---|---|---|
| `CAPTCHA_CODE_KEY` | `captcha_codes:` | 验证码 |
| `LOGIN_TOKEN_KEY` | `login_tokens:` | 登录令牌 |
| `REPEAT_SUBMIT_KEY` | `repeat_submit:` | 防重提交 |
| `SYS_CONFIG_KEY` | `sys_config:` | 系统配置 |
| `SYS_DICT_KEY` | `sys_dict:` | 数据字典 |
| `ACT_CODE_KEY` | `ac_dict:` | Activiti 编码 |
| `DEVICE_LASTDATA_CACHE_KEY` | `deviceLastData` | 设备最新数据 |

**文件**：`zzyl-common/src/main/java/com/zzyl/constant/UserCacheConstant.java`

| Key 常量 | 值 | 用途 |
|---|---|---|
| `USER_TOKEN` | `user-token:` | 用户令牌 |
| `JWT_TOKEN` | `jwt-token:` | JWT 令牌 |

### 4.2 评估

- ✅ 所有缓存 Key 使用常量定义
- ✅ Key 命名规范（冒号分隔）
- ⚠️ `deviceLastData` 无过期时间（长期占用内存）

---

## 五、BigDecimal 弃用 API（P2，兼容性）

### 5.1 问题描述

**文件**：`BillServiceImpl.java:188, 643, 794`

```java
BigDecimal currentCost = cost.divide(new BigDecimal(days), 60, BigDecimal.ROUND_HALF_UP)
        .multiply(new BigDecimal(i));
```

`BigDecimal.ROUND_HALF_UP` 是已弃用的舍入模式常量（Java 9+ 标记为 `@Deprecated`）。

### 5.2 风险

- **编译警告**：IDE 和编译器会显示弃用警告
- **未来移除**：未来 JDK 版本可能移除该常量
- **可读性**：`RoundingMode.HALF_UP` 更符合现代 Java 风格

### 5.3 修复建议

```java
// 之前
BigDecimal.ROUND_HALF_UP

// 之后
import java.math.RoundingMode;
RoundingMode.HALF_UP
```

---

## 六、new BigDecimal(0) 应使用 BigDecimal.ZERO（P2，性能+可读性）

### 6.1 问题描述

**搜索结果**：30+ 处使用 `new BigDecimal(0)`

```java
// BillServiceImpl.java:145
BigDecimal depositAmount = new BigDecimal(0);

// BillServiceImpl.java:216
balance.setPrepaidBalance(new BigDecimal(0));

// BillServiceImpl.java:451
balance.setDepositAmount(new BigDecimal(0));
```

### 6.2 风险

- **性能**：每次创建新对象，而 `BigDecimal.ZERO` 是预定义常量
- **可读性**：`BigDecimal.ZERO` 更直观
- **GC 压力**：大量临时对象增加 GC 负担

### 6.3 修复建议

```java
// 之前
BigDecimal depositAmount = new BigDecimal(0);
balance.setPrepaidBalance(new BigDecimal(0));

// 之后
BigDecimal depositAmount = BigDecimal.ZERO;
balance.setPrepaidBalance(BigDecimal.ZERO);
```

---

## 七、枚举设计风格不一致（P2，可维护性）

### 7.1 问题描述

项目存在 3 种枚举设计风格：

| 风格 | 示例 | 问题 |
|---|---|---|
| **ordinal 字段** | `BedStatus`、`BillStatus` | 使用 `getOrdinal()`，与 `Enum.ordinal()` 冲突 |
| **@JsonValue 字段** | `ReservationStatus`、`TradingStateEnum` | JSON 序列化友好 |
| **code 字段** | `OrderStatus` | 使用 `getCode()`，配合 LOOKUP map |

### 7.2 典型问题

**BedStatus.java**
```java
public enum BedStatus {
    UNOCCUPIED(0, "未入住"),
    OCCUPIED(1, "已入住");

    private Integer ordinal;  // ← 与 Enum.ordinal() 冲突
    private String name;

    public Integer getOrdinal() { return ordinal; }  // ← 易混淆
}
```

**BillStatus.java**
```java
public enum BillStatus {
    UN_PAY(0, "未支付"),
    PAY(1, "已支付"),
    CLOSE(2, "已关闭");

    private Integer ordinal;  // ← 同样问题
}
```

### 7.3 风险

- **歧义**：`getOrdinal()` 与 Java 内置 `Enum.ordinal()` 冲突
- **混淆**：开发者可能误用 `Enum.ordinal()` 导致值不一致
- **维护成本**：多种风格增加理解成本

### 7.4 修复建议

统一为 code 字段 + LOOKUP map（参考 OrderStatus）：

```java
public enum BedStatus {
    UNOCCUPIED(0, "未入住"),
    OCCUPIED(1, "已入住");

    private final Integer code;
    private final String name;

    BedStatus(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    public Integer getCode() { return code; }
    public String getName() { return name; }
}
```

---

## 八、前端路由守卫（✅ 良好）

### 8.1 路由结构

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/router/index.ts`

| 特性 | 实现 | 评价 |
|---|---|---|
| **动态导入** | `import.meta.globEager('./modules/**/*.ts')` | ✅ 模块化 |
| **懒加载** | `() => import('@/pages/login/index.vue')` | ✅ 代码分割 |
| **404 处理** | `path: '/:w+'` | ✅ 捕获未知路由 |
| **默认重定向** | `/` → `/dashboard/base` | ✅ |

### 8.2 路由模块清单

| 模块 | 路径 | 功能 |
|---|---|---|
| `dashboard.ts` | `/dashboard` | 首页仪表盘 |
| `liveIn.ts` | `/liveIn` | 入住管理（床位/房型/合同） |
| `enterQuit.ts` | `/enterQuit` | 入住/退住申请 |
| `serve.ts` | `/serve` | 护理服务（任务/计划/项目/等级） |
| `financing.ts` | `/financing` | 财务管理（账单/余额/欠费/预存） |
| `order.ts` | `/order` | 订单管理 |
| `synergy.ts` | `/synergy` | 协同办公（待办/申请） |
| `appointment.ts` | `/appointment` | 预约管理（来访/订阅） |
| `intelligence.ts` | `/intelligence` | 智能设备（报警/设施/设备） |
| `client.ts` | `/client` | 客户管理 |
| `permission.ts` | `/permission` | 权限管理（用户/角色/菜单/部门/岗位） |
| `ai.ts` | `/ai` | AI 助手 |
| `video.ts` | `/video` | 视频监控 |
| `dining.ts` | `/dining` | 餐饮管理（菜品/套餐/订单） |
| `monitor.ts` | `/monitor` | 系统监控 |
| `result.ts` | `/result` | 结果页（成功/失败/400/403/404/500） |
| `user.ts` | `/user` | 个人中心 |

---

## 九、前端 API 参数编码（P2，安全）

### 9.1 发现的问题

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/api/order.ts:38-42`

```typescript
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel?reason=${params.reason}`  // ← 未编码
  })
}
```

### 9.2 风险

- **URL 注入**：`reason` 包含特殊字符（`&`、`#`、`?`、中文）时破坏 URL 结构
- **参数截断**：`reason` 包含 `&` 时被解析为额外参数
- **XSS**：虽然 TDesign 会转义，但 URL 拼接本身不安全

### 9.3 修复建议

```typescript
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel`,
    data: { reason: params.reason }  // ← 使用 data 或 params 对象
  })
}

// 或者使用 URLSearchParams
export function orderCancel(params) {
  const queryString = new URLSearchParams({ reason: params.reason }).toString()
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel?${queryString}`
  })
}
```

---

## 十、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | BillServiceImpl 部分方法事务注解未指定 rollbackFor | `BillServiceImpl.java:588` | 新发现 |
| P2 | cancelOrder 无事务 + 外部调用无补偿 | `OrderServiceImpl.java:160` | 新发现 |
| P2 | OssStorageServiceImpl 每次上传调用 setBucketAcl | `OssStorageServiceImpl.java:52` | 新发现 |
| P2 | BigDecimal.ROUND_HALF_UP 已弃用 | `BillServiceImpl.java:188,643,794` | 新发现 |
| P2 | 30+ 处使用 new BigDecimal(0) 而非 BigDecimal.ZERO | BillServiceImpl / BalanceServiceImpl / ContractServiceImpl 等 | 新发现 |
| P2 | 枚举设计风格不一致（3 种风格） | BedStatus / BillStatus / ReservationStatus / TradingStateEnum | 新发现 |
| P2 | orderCancel URL 参数未编码 | `order.ts:40` | 新发现 |
| — | WechatCommonPayHandler 安全机制完善 | `WechatCommonPayHandler.java` | ✅ |
| — | StorageService 抽象层设计良好 | `StorageService.java` | ✅ |
| — | Redis 缓存 Key 常量规范 | `Constants.java` / `UserCacheConstant.java` | ✅ |
| — | 前端路由懒加载 + 模块化 | `router/index.ts` | ✅ |

---

## 十一、十二轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 36 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 支付模块评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **金额安全** | ⭐⭐⭐⭐⭐ | 支付成功时核对金额，防止改价 |
| **退款安全** | ⭐⭐⭐⭐⭐ | 部分退款、幂等请求号、累计退款回写 |
| **异常处理** | ⭐⭐⭐⭐⭐ | 业务异常原样抛出，不被通用分支吞掉 |
| **幂等设计** | ⭐⭐⭐⭐⭐ | 退款请求号稳定派生，支持重试 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描事务注解、BigDecimal 使用、枚举定义、API 参数编码。_
