# 第三十八轮审查结果（退款与对账机制 + 资金安全深度审计）

> 本轮重点：退款流程完整链路（Controller → Handler → Service → Mapper）、退款幂等性机制（out_request_no 稳定派发、退款中记录校验）、退款金额校验（不得超过可退余额）、退款记录状态机（SENDING → SUCCESS/FAIL）、微信支付回调处理（TradeJob 定时任务）、退住清算退款流程（RetreatSettlementServiceImpl）、对账机制（交易单 vs 退款单 vs 账单）、资金安全保障机制。

---

## 一、退款流程完整链路分析

### 1.1 退款入口架构图

```
┌─────────────────────────────────────────────────────────────────────┐
│                       退款入口（3 个 Controller）                     │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  OrderController.refundTrading()         ← 管理端退款               │
│       │ 锁粒度：订单号                                                │
│       │ 鉴权：登录态 + 订单存在性 + 归属校验（超管/创建者）              │
│       │                                                             │
│  CustomOrderController.refundTrading()   ← C端退款                  │
│       │ 锁粒度：订单号                                                │
│       │ 鉴权：订单状态（不可执行退款）                                  │
│       │                                                             │
│  CommonPayFeignController.refundTrading() ← 支付服务退款             │
│       │ 锁粒度：订单号 + 支付渠道（细化）                               │
│       │ 鉴权：登录态                                                  │
│       │                                                             │
│       ▼                                                             │
│  WechatCommonPayHandler.refundTrading()  ← 微信退款核心逻辑           │
│       │                                                             │
│       ├─ 1. 查询交易单（存在性校验）                                   │
│       ├─ 2. 退款金额校验（≤ 可退余额）                                 │
│       ├─ 3. out_request_no 稳定派生（交易单号+退款金额）               │
│       ├─ 4. 退款前置校验（checkeRefundTrading）                       │
│       ├─ 5. 退款幂等性校验（idempotentRefundTrading）                 │
│       ├─ 6. 调用微信退款接口                                          │
│       ├─ 7. 回写交易单（累计退款金额 + 退款标识）                       │
│       └─ 8. 保存退款记录（RefundRecord）                              │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 1.2 退款入口对比

| 维度 | OrderController | CustomOrderController | CommonPayFeignController |
|---|---|---|---|
| **锁粒度** | 订单号 | 订单号 | 订单号 + 支付渠道 |
| **鉴权** | 登录 + 存在性 + 归属 | 订单状态 | 登录态 |
| **createType** | 2（管理端） | 1（C端） | 2（管理端） |
| **事务** | ❌ 无 | ❌ 无 | ❌ 无 |

**问题**：三个退款入口的锁粒度不一致，OrderController 和 CustomOrderController 未细化到渠道维度。

---

## 二、退款幂等性机制审计

### 2.1 out_request_no 稳定派生

**文件**：`WechatCommonPayHandler.java:183-184`

```java
// 退款请求号由「交易单号 + 本次退款金额」稳定派生
String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
```

**设计亮点**：
- ✅ 微信退款接口按 `out_request_no` 幂等返回原结果
- ✅ 退住清算场景在事务内先发起真实退款，事务回滚后重试时相同 `out_request_no` 可复用微信侧原退款结果，避免重复退款资损

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **hashCode 碰撞风险** | 不同（交易单号+退款金额）组合可能产生相同 hashCode，导致退款单号冲突 | 使用 SHA-256 或自增序列 |
| 2 | **退款金额精度变化** | `toPlainString()` 输出格式可能因 BigDecimal 精度变化而不同 | 统一使用 `setScale(2)` 标准化 |

### 2.2 退款中记录校验（防重复退款）

**文件**：`RefundRecordServiceImpl.java:99-111`

```java
@Override
public RefundRecord findRefundRecordByProductOrderNoAndSending(Long productOrderNo) {
    List<RefundRecord> refundRecords = refundRecordMapper.selectListByProductOrderNo(productOrderNo);
    return refundRecords.stream()
            .filter(record -> RefundStatusEnum.SENDING.getCode().equals(record.getRefundStatus()))
            .findFirst()
            .orElse(null);
}
```

**修复说明**：
- ✅ 原实现恒返回 null，导致"存在退款中记录则拒绝再次退款"的防重复退款校验形同虚设
- ✅ 现改为过滤出状态为 SENDING（退款中）的第一条返回

**调用链**：
```
BasicBeforePayHandler.idempotentRefundTrading()
    ↓
RefundRecordService.findRefundRecordByProductOrderNoAndSending()
    ↓
RefundRecordMapper.selectListByProductOrderNo()
```

---

## 三、退款金额校验机制

### 3.1 退款金额校验逻辑

**文件**：`WechatCommonPayHandler.java:170-179`

```java
BigDecimal operTionRefund = tradingVo.getOperTionRefund();
// 未指定金额时默认全额退款
if (operTionRefund == null || operTionRefund.compareTo(BigDecimal.ZERO) <= 0) {
    operTionRefund = tradingAmount.subtract(refunded);
}
// 校验不得超过可退余额
if (operTionRefund.compareTo(tradingAmount.subtract(refunded)) > 0) {
    log.error("退款金额超过可退余额, tradingOrderNo={}, 申请={}, 可退={}",
            tradingVo.getTradingOrderNo(), operTionRefund, tradingAmount.subtract(refunded));
    throw new ProjectException(TradingEnum.REFUND_FAIL);
}
```

**设计亮点**：
- ✅ 支持部分退款（未指定金额时默认全额）
- ✅ 退款金额不得超过可退余额（订单金额 - 已退款金额）
- ✅ 空值安全（tradingAmount、refunded 为 null 时默认 BigDecimal.ZERO）

### 3.2 退款成功后回写交易单

**文件**：`WechatCommonPayHandler.java:212-214`

```java
tradingHandler.setIsRefund(SuperConstant.YES);
tradingHandler.setRefund(refunded.add(tradingVo.getOperTionRefund()));
tradingService.saveOrUpdate(tradingHandler);
```

**修复说明**：
- ✅ 原逻辑被整体注释掉，导致同一交易单可被反复全额退款
- ✅ 现回写累计退款金额与退款标识

---

## 四、退款记录状态机

### 4.1 退款状态定义

**文件**：`RefundStatusEnum.java`

```java
public enum RefundStatusEnum {
    SENDING(1, "退款中"),
    SUCCESS(2, "成功"),
    FAIL(3, "失败");
}
```

**文件**：`TradingConstant.java:69-75`

```java
public static final Integer REFUND_STATUS_FAIL_0= 0;      // 失败
public static final Integer REFUND_STATUS_SUCCESS_2 = 2;  // 成功
public static final Integer REFUND_STATUS_SENDING_1= 1;   // 请求中
public static final Integer REFUND_STATUS_CLOSED_3= 3;    // 请求关闭
```

### 4.2 状态映射问题

**文件**：`WechatCommonPayHandler.java:230-240`

```java
switch (refundResponse.getStatus()){
    // 微信退款状态：SUCCESS / CLOSED / PROCESSING / ABNORMAL
    case TradingConstant.WECHAT_REFUND_SUCCESS:
        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_SENDING_1);break;  // ← 注意：SUCCESS 映射为 SENDING
    case TradingConstant.WECHAT_REFUND_CLOSED:
        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_CLOSED_3);break;
    case TradingConstant.WECHAT_REFUND_PROCESSING:
        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_SENDING_1);break;
    default:
        refundRecord.setRefundStatus(TradingConstant.REFUND_STATUS_FAIL_0);break;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **状态映射不一致** | 微信 SUCCESS 映射为本地 SENDING(1)，但查询退款时 SUCCESS 映射为 SUCCESS(2)，状态语义混乱 | 统一状态映射逻辑 |
| 2 | **两套状态码并存** | `RefundStatusEnum` 定义 FAIL(3)，`TradingConstant` 定义 CLOSED(3)，语义重叠 | 统一使用一套状态码 |
| 3 | **退款记录初始状态错误** | 微信退款是异步的，SUCCESS 仅表示受理成功，应映射为 SENDING | ✅ 当前正确，但查询时需明确区分 |

### 4.3 退款状态查询与更新

**文件**：`WechatCommonPayHandler.java:277-281`

```java
if (success && TradingConstant.WECHAT_REFUND_SUCCESS.equals(refundResponse.getStatus())) {
    refundRecordHandler.setRefundStatus(TradingConstant.REFUND_STATUS_SUCCESS_2);
    refundRecordHandler.setRefundCode(refundResponse.getCode());
    refundRecordHandler.setRefundMsg(refundResponse.getMessage());
    refundRecordService.saveOrUpdate(BeanConv.toBean(refundRecordHandler, RefundRecord.class));
}
```

**状态流转**：
```
退款发起 → SENDING(1) → 微信退款成功 → SUCCESS(2)
                    → 微信退款失败 → FAIL(0)
                    → 微信退款关闭 → CLOSED(3)
```

---

## 五、微信支付回调处理（TradeJob 定时任务）

### 5.1 退款状态轮询任务

**文件**：`TradeJob.java:106-151`

```java
@XxlJob("refundJob")
public void refundJob() {
    // 分片参数
    int shardIndex = NumberUtil.max(XxlJobHelper.getShardIndex(), 0);
    int shardTotal = NumberUtil.max(XxlJobHelper.getShardTotal(), 1);

    // 查询退款中记录
    List<RefundRecord> list = this.refundRecordService.findListByRefundStatus(RefundStatusEnum.SENDING, refundCount);
    
    for (RefundRecord refundRecord : list) {
        if (refundRecord.getRefundNo() % shardTotal != shardIndex) {
            continue;
        }
        try {
            // 查询微信退款状态
            RefundRecordVo refundRecordVo1 = this.wechatCommonPayHandler.queryRefundTrading(refundRecordVo);
            if (RefundStatusEnum.SUCCESS.getCode().equals(refundRecordVo1.getRefundStatus())) {
                tradeMsgList.add(refundRecord);
            }
        } catch (Exception e) {
            XxlJobHelper.log("查询退款单出错！...");
        }
    }

    // 通知订单和账单服务
    List<Long> tradingOrderNos = tradeMsgList.stream().map(RefundRecord::getTradingOrderNo).collect(Collectors.toList());
    orderService.refundOrder(tradingOrderNos);
    billService.refundOrder(tradingOrderNos);
}
```

**设计亮点**：
- ✅ 使用 xxl-job 分片广播，避免重复处理
- ✅ 按 `refundNo % shardTotal` 分发，保证每条记录只被一个节点处理

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **refundNo 可能为 null** | 退住清算退款记录的 refundNo 可能未设置，导致 `refundNo % shardTotal` NPE | 过滤 null 或使用 id 取模 |
| 2 | **无失败状态通知** | 退款失败时不会通知订单/账单服务，订单状态停留在退款中 | 添加 FAIL 状态通知逻辑 |
| 3 | **无重试次数限制** | 退款中记录会一直轮询，可能无限期占用资源 | 添加最大轮询次数或超时机制 |

### 5.2 退款回调幂等处理

**文件**：`BillServiceImpl.java:746-774`

```java
@Transactional(rollbackFor = Exception.class)
@Override
public void refundOrder(List<Long> tradingOrderNos) {
    // 仅处理当前仍为已支付(PAY)的账单，保证退款回调幂等
    List<Bill> bills = billMapper.selectBytradingOrderNo(tradingOrderNos);
    List<Long> toRefund = bills.stream()
            .filter(b -> BillStatus.PAY.getOrdinal().equals(b.getTransactionStatus()))
            .map(Bill::getTradingOrderNo)
            .distinct()
            .collect(Collectors.toList());
    if (CollUtil.isEmpty(toRefund)) {
        return;  // ← 已处理过，直接返回
    }
    // 回滚预交款余额
    for (Bill bill : bills) {
        BigDecimal prepaidAmount = BillAmountCalc.nullToZero(bill.getPrepaidAmount());
        if (prepaidAmount.compareTo(BigDecimal.ZERO) > 0) {
            balanceService.incrementPrepaid(bill.getElderId(), prepaidAmount);
        }
    }
    // 账单置 CLOSE
    billMapper.obatchUpdateByTradingOrderNoSelective(toRefund, BillStatus.CLOSE.getOrdinal(), new BigDecimal(0));
}
```

**设计亮点**：
- ✅ 退款回调幂等：仅处理 PAY 态账单，已处理过的直接返回
- ✅ 预交款余额回滚：退款时若账单当初用预交款抵扣过，需将这部分预交款原子加回余额
- ✅ 事务保证：账单置 CLOSE 与预交款余额回滚原子提交

---

## 六、退住清算退款流程

### 6.1 退住清算服务架构

**文件**：`RetreatSettlementServiceImpl.java`

```
退住清算流程：
    │
    ├─ 1. 押金转预交款
    │      balance.prepaidBalance += deposit - depositDeductions
    │
    ├─ 2. 应退月度账单转预交款
    │      计算应退金额（按天折算）
    │      超退保护：负退款金额截断为 0
    │
    ├─ 3. 预交款抵扣欠费账单
    │      预交款足够 → 账单置 PAY
    │      预交款不足 → 部分抵扣，剩余挂账
    │
    └─ 4. 生成退款记录（Remark = "退款清算"）
```

### 6.2 退款记录构造

**文件**：`RetreatSettlementServiceImpl.java:394-407`

```java
private RefundRecord buildRefundRecord(Bill bill, RetreatClearingBillDto retreatClearingBillDto,
                                       BigDecimal refundAmount, String memo, String refundMsg) {
    RefundRecord refundRecord = new RefundRecord();
    refundRecord.setMemo(memo);
    refundRecord.setRefundMsg(refundMsg);
    refundRecord.setTradingOrderNo(bill.getTradingOrderNo());
    refundRecord.setProductOrderNo(bill.getId());
    refundRecord.setRemark("退款清算");  // ← 标识为清算退款
    refundRecord.setRefundAmount(refundAmount);
    refundRecord.setCreateBy(retreatClearingBillDto.getUserId());
    refundRecord.setRefundStatus(REFUND_STATUS);  // ← 直接标记为 SUCCESS(2)
    refundRecord.setCreateType(REFUND_CREATE_TYPE);  // ← 2
    return refundRecord;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **退款记录直接标记 SUCCESS** | 退住清算退款未调用微信支付，直接标记成功，无实际资金流转验证 | 明确区分"清算退款"与"微信退款"，或添加"清算完成"状态 |
| 2 | **refundNo 未设置** | 退住清算退款记录的 refundNo 为 null，导致 TradeJob 分片取模可能 NPE | 设置 refundNo 或使用 id 取模 |
| 3 | **退款金额可能为 0** | 超退保护后 refundAmount 为 0，仍生成退款记录 | 过滤退款金额为 0 的记录 |

### 6.3 超退保护机制

**文件**：`RetreatSettlementServiceImpl.java:483-496`

```java
// 超退保护。异常数据下（如重新计算后的当期应付大于已付）refundAmount 可能为负，
// 直接累加进余额会虚增老人可退金额（多退资损）。负数一律截断为 0。
if (refundAmount.compareTo(BigDecimal.ZERO) < 0) {
    log.warn("退住清算检测到负退款金额，已截断为0。billNo={}, elderId={}, old={}, currentCost={}",
            bill.getBillNo(), retreatClearingBillDto.getElderId(), old, currentCost);
    refundAmount = BigDecimal.ZERO;
}
```

**设计亮点**：
- ✅ 超退保护：负退款金额截断为 0，避免虚增余额
- ✅ 告警日志：记录异常数据，便于排查

---

## 七、对账机制分析

### 7.1 交易单 vs 退款单 vs 账单 关系

```
┌─────────────────────────────────────────────────────────────────────┐
│                       对账关系图                                      │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  Trading（交易单）                                                   │
│       │ trading_order_no                                            │
│       │ product_order_no                                            │
│       │ trading_amount（订单金额）                                    │
│       │ refund（累计退款金额）                                        │
│       │ is_refund（退款标识）                                        │
│       │                                                             │
│       ├─ 1:N → RefundRecord（退款记录）                              │
│       │        refund_no（退款单号）                                  │
│       │        refund_amount（退款金额）                              │
│       │        refund_status（退款状态）                              │
│       │        trading_order_no（关联交易单）                          │
│       │                                                             │
│       └─ 1:N → Bill（账单）                                          │
│                bill_no（账单号）                                      │
│                trading_order_no（关联交易单）                          │
│                transaction_status（账单状态：PAY/CLOSE）               │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 7.2 对账校验点

| 校验项 | 校验逻辑 | 当前状态 |
|---|---|---|
| **交易单退款金额 ≤ 订单金额** | `trading.refund ≤ trading.trading_amount` | ✅ WechatCommonPayHandler 校验 |
| **退款记录金额之和 ≤ 交易单退款金额** | `SUM(refund_record.refund_amount) = trading.refund` | ❌ 无校验 |
| **账单状态与交易单状态一致** | 交易单已退款 → 账单应 CLOSE | ⚠️ 异步处理，可能不一致 |
| **预交款余额回滚正确** | 退款时 `balance.prepaid_balance += bill.prepaid_amount` | ✅ BillServiceImpl 处理 |
| **退住清算退款无重复** | 退款记录 remark="退款清算" 唯一性 | ❌ 无唯一约束 |

### 7.3 退款记录查询 SQL 问题

**文件**：`RefundRecordMapper.xml:346-347`

```xml
WHERE r.refund_status != ''
and r.refund_no != ''
```

**问题**：
- ❌ `refund_status` 是 `Integer` 类型，与空字符串比较无效
- ❌ `refund_no` 是 `BIGINT` 类型，与空字符串比较无效
- ❌ 导致退住清算退款记录（refund_no 为 null）被过滤掉

**建议**：

```xml
WHERE r.refund_status IS NOT NULL
AND r.refund_no IS NOT NULL
```

---

## 八、资金安全保障机制

### 8.1 资金安全防线

```
┌─────────────────────────────────────────────────────────────────────┐
│                       资金安全防线                                    │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  第一层：业务校验                                                     │
│       ├─ 退款金额 ≤ 可退余额（订单金额 - 已退款金额）                    │
│       ├─ 退款中记录检查（防重复退款）                                   │
│       └─ 订单状态校验（已执行订单不可退款）                              │
│                                                                     │
│  第二层：幂等保护                                                     │
│       ├─ out_request_no 稳定派生（交易单号+退款金额）                   │
│       ├─ 退款回调幂等（仅处理 PAY 态账单）                             │
│       └─ 预交款余额回滚幂等（仅回滚一次）                               │
│                                                                     │
│  第三层：并发控制                                                     │
│       ├─ Redisson 分布式锁（订单号维度）                               │
│       └─ 数据库事务（@Transactional）                                │
│                                                                     │
│  第四层：审计追踪                                                     │
│       ├─ 退款记录表（RefundRecord）                                   │
│       ├─ 交易单退款标识（is_refund、refund 金额）                      │
│       └─ 账单状态变更（PAY → CLOSE）                                  │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 8.2 退款回滚预交款余额

**文件**：`BillServiceImpl.java:759-771`

```java
// 退款时若账单当初用预交款抵扣过（prepaidAmount > 0），需将这部分预交款原子加回余额，
// 否则用户退款后预交款被吞（既退了微信又没退预交款），造成资损与对账不一致。
for (Bill bill : bills) {
    if (!BillStatus.PAY.getOrdinal().equals(bill.getTransactionStatus())) {
        continue;
    }
    BigDecimal prepaidAmount = BillAmountCalc.nullToZero(bill.getPrepaidAmount());
    if (prepaidAmount.compareTo(BigDecimal.ZERO) > 0) {
        balanceService.incrementPrepaid(bill.getElderId(), prepaidAmount);
        log.info("退款回滚预交款余额：elderId={}, tradingOrderNo={}, amount={}",
                bill.getElderId(), bill.getTradingOrderNo(), prepaidAmount);
    }
}
```

**设计亮点**：
- ✅ 退款时预交款余额回滚，避免"既退微信又吞预交款"的双失
- ✅ 幂等保护：仅处理 PAY 态账单，重复推送时 toRefund 为空直接 return

### 8.3 退款分布式锁

**文件**：`OrderController.java:127-152`

```java
String key = TradingCacheConstant.REFUND_PAY + productOrderNo;
RLock lock = redissonClient.getFairLock(key);
boolean locked = false;
try {
    locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
    if (!locked) {
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }
    // 退款逻辑
} finally {
    if (locked && lock.isHeldByCurrentThread()) {
        lock.unlock();
    }
}
```

**设计亮点**：
- ✅ 公平锁（FairLock），避免饥饿
- ✅ 记录加锁结果，未持锁时不得 unlock
- ✅ `isHeldByCurrentThread()` 检查，避免误释放他人锁

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **锁超时 10 秒可能不足** | 微信退款网络调用可能超时，导致锁释放后业务未完成 | 增加超时时间或添加心跳续期 |
| 2 | **锁粒度不一致** | OrderController 仅订单号，CommonPayFeignController 细化到订单号+渠道 | 统一锁粒度 |

---

## 九、总结

### 9.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 退款状态映射不一致（微信 SUCCESS 映射为本地 SENDING，查询时映射为 SUCCESS） | `WechatCommonPayHandler.java:233,278` | 状态语义混乱、对账困难 |
| ⚠️ P2 | out_request_no 使用 hashCode，存在碰撞风险 | `WechatCommonPayHandler.java:184` | 退款单号冲突 |
| ⚠️ P2 | 两套退款状态码并存（RefundStatusEnum FAIL(3) vs TradingConstant CLOSED(3)） | `RefundStatusEnum.java` / `TradingConstant.java` | 状态语义重叠 |
| ⚠️ P2 | 退住清算退款记录直接标记 SUCCESS，无实际资金流转验证 | `RetreatSettlementServiceImpl.java:404` | 清算退款与微信退款混淆 |
| ⚠️ P2 | 退住清算退款记录 refundNo 为 null，TradeJob 分片取模可能 NPE | `RetreatSettlementServiceImpl.java:394-407` | 定时任务崩溃 |
| ⚠️ P2 | 退款记录查询 SQL 使用 `!= ''` 比较 Integer/BIGINT 类型 | `RefundRecordMapper.xml:346-347` | 退住清算退款记录被过滤 |
| ⚠️ P2 | 退款锁粒度不一致（OrderController 仅订单号，CommonPayFeignController 细化到渠道） | `OrderController.java:127` / `CommonPayFeignController.java:71` | 跨渠道退款阻塞 |
| ⚠️ P2 | 退款超时 10 秒可能不足 | `TradingCacheConstant.REDIS_WAIT_TIME` | 锁释放后业务未完成 |
| ⚠️ P2 | 退款失败时无通知，订单状态停留在退款中 | `TradeJob.java:133-136` | 订单状态不一致 |
| ⚠️ P2 | 退款中记录无最大轮询次数限制 | `TradeJob.java:112` | 无限期占用资源 |
| ⚠️ P2 | 退款记录金额之和与交易单退款金额无一致性校验 | 全局 | 对账不一致 |
| ⚠️ P2 | 退住清算退款无唯一约束 | `refund_record` 表 | 重复退款风险 |
| ⚠️ P2 | 退款金额精度未标准化（toPlainString() 输出格式不确定） | `WechatCommonPayHandler.java:183` | out_request_no 不稳定 |
| — | 退款幂等性设计完善（out_request_no 稳定派生） | `WechatCommonPayHandler.java:183` | ✅ 避免重复退款 |
| — | 退款金额校验严格（≤ 可退余额） | `WechatCommonPayHandler.java:174-178` | ✅ 防止超额退款 |
| — | 退款回调幂等处理（仅处理 PAY 态账单） | `BillServiceImpl.java:751-758` | ✅ 防止重复处理 |
| — | 预交款余额回滚机制 | `BillServiceImpl.java:759-771` | ✅ 避免双失 |
| — | 超退保护（负退款金额截断为 0） | `RetreatSettlementServiceImpl.java:483-496` | ✅ 防止多退 |
| — | 分布式锁正确使用（FairLock + isHeldByCurrentThread） | `OrderController.java:149-151` | ✅ 并发安全 |

### 9.2 退款与对账检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **退款幂等性** | ✅ 通过 | out_request_no 稳定派生，微信侧幂等返回 |
| **退款金额校验** | ✅ 通过 | 退款金额 ≤ 可退余额 |
| **退款中记录检查** | ✅ 通过 | 存在退款中记录则拒绝再次退款 |
| **退款回调幂等** | ✅ 通过 | 仅处理 PAY 态账单 |
| **预交款余额回滚** | ✅ 通过 | 退款时预交款原子加回余额 |
| **退住清算超退保护** | ✅ 通过 | 负退款金额截断为 0 |
| **退款状态映射** | ❌ 失败 | 微信 SUCCESS 映射为本地 SENDING，查询时映射为 SUCCESS，语义混乱 |
| **退款记录查询** | ❌ 失败 | SQL 使用 `!= ''` 比较 Integer/BIGINT，退住清算记录被过滤 |
| **退住清算 refundNo** | ❌ 失败 | 退款记录 refundNo 为 null，TradeJob 分片可能 NPE |
| **退款锁粒度** | ⚠️ 部分 | OrderController 仅订单号，CommonPayFeignController 细化到渠道 |
| **退款失败通知** | ❌ 失败 | 退款失败时无通知，订单状态停留在退款中 |
| **对账一致性** | ⚠️ 部分 | 退款记录金额之和与交易单退款金额无一致性校验 |

---

## 十、优化建议

### 10.1 立即（部署前必须）

- [ ] **修复退款状态映射**：统一微信退款状态与本地退款状态的映射逻辑
- [ ] **修复退款记录查询 SQL**：`!= ''` 改为 `IS NOT NULL`
- [ ] **修复退住清算 refundNo**：为退住清算退款记录设置 refundNo 或使用 id 取模
- [ ] **统一退款锁粒度**：OrderController 和 CustomOrderController 细化到订单号+渠道

### 10.2 短期（1-2 周）

- [ ] **添加退款失败通知**：退款失败时通知订单/账单服务，更新订单状态
- [ ] **添加退款最大轮询次数**：退款中记录超过 N 次轮询后标记为异常
- [ ] **统一退款状态码**：合并 RefundStatusEnum 和 TradingConstant 中的退款状态定义
- [ ] **标准化退款金额精度**：使用 `setScale(2)` 标准化退款金额

### 10.3 中期（1-2 月）

- [ ] **添加对账一致性校验**：退款记录金额之和与交易单退款金额一致性校验
- [ ] **添加退住清算唯一约束**：退款记录 remark="退款清算" + trading_order_no 唯一约束
- [ ] **优化 out_request_no 生成**：使用 SHA-256 或自增序列替代 hashCode
- [ ] **添加退款超时心跳续期**：避免锁超时释放后业务未完成

### 10.4 长期（2-3 月）

- [ ] **退款状态机可视化**：生成退款状态流转图，便于排查问题
- [ ] **退款对账报表**：定期生成退款对账报表，发现异常数据
- [ ] **退款风控规则**：添加退款风控规则（如单笔退款上限、日累计退款上限）
- [ ] **退款监控告警**：退款失败率、退款超时率监控告警

---

## 十一、附录：最佳实践示例

### 11.1 统一的退款状态映射

```java
// 统一的退款状态枚举
public enum RefundStatusEnum {
    SENDING(1, "退款中"),
    SUCCESS(2, "成功"),
    FAIL(0, "失败"),
    CLOSED(3, "关闭");
}

// 微信退款状态 → 本地退款状态映射
private Integer mapWechatRefundStatus(String wechatStatus) {
    switch (wechatStatus) {
        case TradingConstant.WECHAT_REFUND_SUCCESS:
        case TradingConstant.WECHAT_REFUND_PROCESSING:
            return RefundStatusEnum.SENDING.getCode();  // 受理成功，但资金未到账
        case TradingConstant.WECHAT_REFUND_CLOSED:
            return RefundStatusEnum.CLOSED.getCode();
        default:
            return RefundStatusEnum.FAIL.getCode();
    }
}

// 微信退款查询状态 → 本地退款状态映射
private Integer mapWechatQueryRefundStatus(String wechatStatus) {
    if (TradingConstant.WECHAT_REFUND_SUCCESS.equals(wechatStatus)) {
        return RefundStatusEnum.SUCCESS.getCode();  // 查询时 SUCCESS 表示资金已到账
    }
    return RefundStatusEnum.FAIL.getCode();
}
```

### 11.2 修复退款记录查询 SQL

```xml
<!-- 修复前 -->
WHERE r.refund_status != ''
and r.refund_no != ''

<!-- 修复后 -->
WHERE r.refund_status IS NOT NULL
<if test="includeNullRefundNo != true">
    AND r.refund_no IS NOT NULL
</if>
```

### 11.3 退住清算退款记录设置 refundNo

```java
private RefundRecord buildRefundRecord(Bill bill, RetreatClearingBillDto retreatClearingBillDto,
                                       BigDecimal refundAmount, String memo, String refundMsg) {
    RefundRecord refundRecord = new RefundRecord();
    // ... 其他字段 ...
    // 修复：为退住清算退款记录设置 refundNo
    refundRecord.setRefundNo(generateRefundNo(bill.getTradingOrderNo(), refundAmount));
    return refundRecord;
}

private Long generateRefundNo(Long tradingOrderNo, BigDecimal refundAmount) {
    String key = tradingOrderNo + "-settlement-" + refundAmount.toPlainString();
    return key.hashCode() & 0x7FFFFFFFL;
}
```

### 11.4 退款失败通知

```java
@XxlJob("refundJob")
public void refundJob() {
    // ... 查询退款中记录 ...
    List<RefundRecord> successList = new ArrayList<>();
    List<RefundRecord> failList = new ArrayList<>();
    
    for (RefundRecord refundRecord : list) {
        try {
            RefundRecordVo refundRecordVo1 = wechatCommonPayHandler.queryRefundTrading(refundRecordVo);
            if (RefundStatusEnum.SUCCESS.getCode().equals(refundRecordVo1.getRefundStatus())) {
                successList.add(refundRecord);
            } else if (RefundStatusEnum.FAIL.getCode().equals(refundRecordVo1.getRefundStatus())) {
                failList.add(refundRecord);
            }
        } catch (Exception e) {
            XxlJobHelper.log("查询退款单出错！...");
        }
    }

    // 通知订单和账单服务
    if (!successList.isEmpty()) {
        List<Long> successOrderNos = successList.stream().map(RefundRecord::getTradingOrderNo).collect(Collectors.toList());
        orderService.refundOrder(successOrderNos);
        billService.refundOrder(successOrderNos);
    }
    if (!failList.isEmpty()) {
        List<Long> failOrderNos = failList.stream().map(RefundRecord::getTradingOrderNo).collect(Collectors.toList());
        orderService.refundFailOrder(failOrderNos);  // ← 新增退款失败通知
        billService.refundFailOrder(failOrderNos);
    }
}
```

---

_本轮审查方式：退款流程全链路审计（3 个 Controller → Handler → Service → Mapper）+ 退款幂等性机制分析（out_request_no 稳定派生、退款中记录校验）+ 退款金额校验审计 + 退款记录状态机分析 + 微信支付回调处理审计（TradeJob 定时任务）+ 退住清算退款流程审计（RetreatSettlementServiceImpl）+ 对账机制分析（交易单 vs 退款单 vs 账单）+ 资金安全保障机制评估。_
