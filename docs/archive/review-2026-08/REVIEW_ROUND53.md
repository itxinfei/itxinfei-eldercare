# 第五十三轮审查结果（退款与对账机制 + 资金安全深度审计）

> 本轮重点：退款链路完整性（退款申请→退款审批→退款执行→退款回调）、对账机制（交易单与退款记录一致性）、资金安全（退款幂等性、退款金额校验、并发控制）、微信支付退款 Handler 架构审计。

---

## 一、退款记录服务模块审计

### 1.1 退款记录服务概览

**文件**：`RefundRecordServiceImpl.java`（132行）

**核心方法**：
- `findByRefundNo` - 根据退款编号查询
- `findListByTradingOrderNo` - 根据交易订单编号查询
- `findListByProductOrderNo` - 根据商品订单编号查询
- `findListByRefundStatus` - 根据退款状态查询
- `saveOrUpdate` - 保存或更新
- `findRefundRecordByProductOrderNoAndSending` - 查询"退款中"状态的退款记录（幂等校验核心）

### 1.2 退款幂等校验修复

**文件**：`RefundRecordServiceImpl.java:98-111`

**关键代码**：

```java
/**
 * 修改点：修复退款幂等校验失效问题。原实现恒返回 null，
 * 导致 {@code BasicBeforePayHandler#idempotentRefundTrading} 中
 * "存在退款中记录则拒绝再次退款" 的防重复退款校验形同虚设，
 * 同一订单可被并发/重复发起退款。
 */
@Override
public RefundRecord findRefundRecordByProductOrderNoAndSending(Long productOrderNo) {
    if (productOrderNo == null) {
        return null;
    }
    List<RefundRecord> refundRecords = refundRecordMapper.selectListByProductOrderNo(productOrderNo);
    if (CollUtil.isEmpty(refundRecords)) {
        return null;
    }
    return refundRecords.stream()
            .filter(record -> RefundStatusEnum.SENDING.getCode().equals(record.getRefundStatus()))
            .findFirst()
            .orElse(null);
}
```

**设计亮点**：
- ✅ **幂等校验修复**：原实现恒返回 null，导致防重复退款校验形同虚设，已修复
- ✅ **空值保护**：productOrderNo 为空时返回 null

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **全量加载到内存过滤** | 数据量大时性能问题 | 添加 SQL 方法直接查询 SENDING 状态记录 |
| 2 | **退款状态枚举不一致** | RefundStatusEnum 的 FAIL(3) 对应 TradingConstant 的 CLOSED_3，语义混淆 | 统一枚举定义 |

---

## 二、支付 Handler 模块架构审计

### 2.1 Handler 接口层次结构

```
BeforePayHandler (前置处理接口)
    ↓
BasicBeforePayHandler（参数校验 + 幂等校验实现）

CommonPayHandler（基础交易处理接口）
    ↓
WechatCommonPayHandler（微信交易基础实现）
    ↓
WapPayHandler extends CommonPayHandler（手机网页支付接口）
    ↓
WechatWapPayHandler extends WechatCommonPayHandler implements WapPayHandler
```

### 2.2 BeforePayHandler 接口审计

**文件**：`BeforePayHandler.java`（72行）

**核心方法**：
- `idempotentCreateTrading` - 创建交易幂等性
- `idempotentRefundTrading` - 退款交易幂等性
- `checkeCreateTrading` - 创建交易参数校验
- `checkeQueryTrading` - 查询交易参数校验
- `checkeRefundTrading` - 退款交易参数校验
- `checkeQueryRefundTrading` - 查询退款参数校验
- `checkeCloseTrading` - 关闭交易参数校验
- `checkeDownLoadBill` - 下载账单参数校验

**设计亮点**：
- ✅ **职责清晰**：前置处理接口，分离参数校验与幂等校验
- ✅ **多通道扩展**：通过实现类支持支付宝/微信多通道

### 2.3 BasicBeforePayHandler 实现审计

**文件**：`BasicBeforePayHandler.java`（199行）

#### 2.3.1 退款幂等校验（idempotentRefundTrading）

**文件**：`BasicBeforePayHandler.java:54-71`

```java
@Override
public void idempotentRefundTrading(TradingVo tradingVo) {
    //查询交易单是否为已结算订单
    Trading trading = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
    //交易单不存在，或者不为已结算状态：抛出退款失败异常
    if (EmptyUtil.isNullOrEmpty(trading)|| !TradingConstant.TRADE_SUCCESS_4.equals(trading.getTradingState())){
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }else {
        tradingVo.setTradingOrderNo(trading.getTradingOrderNo());
        tradingVo.setId(trading.getId());
        tradingVo.setTradingAmount(tradingVo.getOperTionRefund());
    }
    //查询是否有退款中的退款记录
    RefundRecord refundRecord = refundRecordService
            .findRefundRecordByProductOrderNoAndSending(tradingVo.getProductOrderNo());
    if (!EmptyUtil.isNullOrEmpty(refundRecord)){
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **TOCTOU 并发问题** | 先查询再判断，并发退款时两个请求都可能通过校验 | 添加数据库唯一索引兜底 |
| 2 | **退款金额校验不完整** | 只校验单笔退款金额 ≤ 交易单金额，未校验累计退款金额 | 查询已退款累计金额进行校验 |

#### 2.3.2 退款参数校验（checkeRefundTrading）

**文件**：`BasicBeforePayHandler.java:111-137`

```java
@Override
public Boolean checkeRefundTrading(TradingVo tradingVo) {
    Boolean flag =null;
    //订单为空
    if (EmptyUtil.isNullOrEmpty(tradingVo)) {
        flag = false;
    //交易号为空
    }else if (EmptyUtil.isNullOrEmpty(tradingVo.getTradingOrderNo())){
        flag = false;
     //退款请求号为空
    }else if (EmptyUtil.isNullOrEmpty(tradingVo.getOutRequestNo())){
        flag = false;
    //当前退款金额为空
    }else if (EmptyUtil.isNullOrEmpty(tradingVo.getOperTionRefund())){
        flag = false;
    //退款总金额不可超剩余实付总金额
    }else if (tradingVo.getOperTionRefund().compareTo(tradingVo.getTradingAmount()) > 0){
        flag = false;
    }else {
        flag = true;
    }
    return flag;
}
```

**设计亮点**：
- ✅ **退款金额校验**：校验退款金额不超过交易单金额

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **未校验累计退款金额** | 多次部分退款可能导致累计退款超过交易单金额 | 查询已退款累计金额进行校验 |

---

## 三、微信退款 Handler 深度审计

### 3.1 WechatCommonPayHandler 退款链路

**文件**：`WechatCommonPayHandler.java`（342行）

#### 3.1.1 退款执行（refundTrading）

**文件**：`WechatCommonPayHandler.java:154-252`

**退款链路流程**：

```
退款申请
    ↓
查询本地交易单（不存在则拦截）
    ↓
计算可退余额（tradingAmount - refunded）
    ↓
校验退款金额（未指定则默认全额，校验不超过可退余额）
    ↓
生成稳定幂等键（out_request_no = tradingOrderNo + "-" + amount）
    ↓
退款参数校验（checkeRefundTrading）
    ↓
退款幂等校验（idempotentRefundTrading）
    ↓
调用微信退款接口
    ↓
回写交易单累计退款金额
    ↓
保存退款记录
    ↓
返回结果
```

**关键代码**：

```java
// 修改点：退款请求号由「交易单号 + 本次退款金额」稳定派生（原实现每次 UUID 随机）。
// 微信退款接口按 out_request_no 幂等返回原结果：退住清算等场景在事务内先发起真实退款，
// 事务回滚后重试时相同 out_request_no 可复用微信侧原退款结果，避免重复退款资损。
String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
```

**设计亮点**：
- ✅ **退款请求号稳定派生**：由「交易单号+退款金额」稳定派生，事务回滚重试时可复用微信侧原退款结果
- ✅ **退款金额校验**：只在调用方未指定金额时才默认全额，校验不超过可退余额
- ✅ **累计退款回写**：退款受理成功后回写交易单累计退款金额与退款标识
- ✅ **空值保护**：交易单不存在直接拦截，避免 NPE

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无事务保护** | 方法内包含多个数据库操作（回写交易单、保存退款记录），微信退款成功但数据库操作失败时造成对账不一致 | 添加 `@Transactional` 注解 |
| 2 | **退款记录保存无幂等** | 微信重复回调时可能重复保存退款记录 | 添加退款记录唯一性校验 |
| 3 | **金额精度使用已弃用常量** | `BigDecimal.ROUND_HALF_UP` 已弃用 | 改为 `RoundingMode.HALF_UP` |

#### 3.1.2 交易金额核对（queryTrading）

**文件**：`WechatCommonPayHandler.java:51-125`

**关键代码**：

```java
// 修改点：支付成功时必须核对微信返回的实付金额与本地交易单金额。
// 原实现只认状态不认金额，若下单金额被篡改（如前端改价重新下单同一单号），
// 系统会把「少付」的订单标记为已结算，直接造成资损。金额不符时不置成功态。
if (TradingConstant.WECHAT_TRADE_SUCCESS.equals(queryResponse.getTradeState())
        && !amountMatched(tradingHandler, queryResponse)) {
    log.error("微信支付金额核对失败，拒绝置为已结算。tradingOrderNo={}, 本地金额={}, 微信返回={}",
            tradingVo.getTradingOrderNo(), tradingHandler.getTradingAmount(),
            queryResponse.getAmount() == null ? null : queryResponse.getAmount().getTotal());
    throw new ProjectException(TradingEnum.NATIVE_QUERY_FAIL);
}
```

**金额核对方法**：

```java
private boolean amountMatched(Trading trading, QueryResponse queryResponse) {
    if (queryResponse.getAmount() == null || queryResponse.getAmount().getTotal() == null) {
        log.warn("微信查询响应未返回金额节点，跳过金额核对。tradingOrderNo={}", trading.getTradingOrderNo());
        return true;  // 兼容旧交易单
    }
    if (trading.getTradingAmount() == null) {
        log.warn("本地交易单金额为空，跳过金额核对。tradingOrderNo={}", trading.getTradingOrderNo());
        return true;
    }
    // 本地金额（元）换算为分，四舍五入到整数分后比较
    BigDecimal localFen = trading.getTradingAmount()
            .multiply(new BigDecimal("100"))
            .setScale(0, BigDecimal.ROUND_HALF_UP);
    return localFen.compareTo(new BigDecimal(queryResponse.getAmount().getTotal())) == 0;
}
```

**设计亮点**：
- ✅ **金额核对**：支付成功时必须核对微信返回实付金额与本地交易单金额，防止前端改价
- ✅ **单位换算**：正确处理元/分转换
- ✅ **业务异常原样抛出**：避免被通用 Exception 分支吞掉真实原因

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **金额核对容错过度** | 金额节点缺失时视为通过，可能导致金额不一致的交易单被错误标记为已结算 | 对旧交易单进行数据迁移，新交易单强制金额核对 |
| 2 | **使用已弃用常量** | `BigDecimal.ROUND_HALF_UP` 已弃用 | 改为 `RoundingMode.HALF_UP` |

#### 3.1.3 退款查询（queryRefundTrading）

**文件**：`WechatCommonPayHandler.java:255-292`

**关键代码**：

```java
@Override
public RefundRecordVo queryRefundTrading(RefundRecordVo refundRecordVo) {
    //1、退款前置处理：检测退款单参数
    Boolean flag = beforePayHandler.checkeQueryRefundTrading(refundRecordVo);
    if (!flag){
        throw new ProjectException(TradingEnum.TRAD_QUERY_REFUND_FAIL);
    }
    RefundRecordVo refundRecordHandler = refundRecordService.findByRefundNo(refundRecordVo.getRefundNo());
    //2、获得微信客户端
    Config config = wechatPayConfig.config();
    //...
    try {
        RefundResponse refundResponse = factory.Common()
            .queryRefund(String.valueOf(refundRecordVo.getRefundNo()));
        //5、判断响应是否成功
        boolean success = ResponseChecker.success(refundResponse);
        //6、查询出的退款状态
        if (success&&TradingConstant.WECHAT_REFUND_SUCCESS.equals(refundResponse.getStatus())){
            refundRecordHandler.setRefundStatus(TradingConstant.REFUND_STATUS_SUCCESS_2);
            refundRecordHandler.setRefundCode(refundResponse.getCode());
            refundRecordHandler.setRefundMsg(refundResponse.getMessage());
            refundRecordService.saveOrUpdate(BeanConv.toBean(refundRecordHandler,RefundRecord.class));
        }else {
            //...
            throw new ProjectException(TradingEnum.NATIVE_QUERY_REFUND_FAIL);
        }
    } catch (Exception e) {
        //...
    }
    return BeanUtil.toBean(refundRecordHandler, RefundRecordVo.class);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **退款状态映射不完整** | 只处理 SUCCESS 状态，其他状态（PROCESSING/CLOSED/ABNORMAL）会抛出异常 | 完善退款状态映射，支持查询退款中/关闭/异常状态 |
| 2 | **查询结果可能为 null** | 退款记录不存在时 refundRecordHandler 为 null，后续 setXxx 会 NPE | 添加空值判断 |

---

## 四、退款回调与预交款回滚审计

### 4.1 退款回调幂等处理

**文件**：`BillServiceImpl.java:746-774`

**关键代码**：

```java
// 修改点：补充事务，保证「账单置 CLOSE」与「预交款余额回滚」原子提交，避免只关账单不退余额造成资损，
// 或只回滚余额未关账单导致对账不一致。
@Transactional(rollbackFor = Exception.class)
@Override
public void refundOrder(List<Long> tradingOrderNos) {
    // 修改点：微信退款回调会重复推送（同笔退款多次通知），原实现无脑将所有账单置 CLOSE，
    // 会掩盖"已处理过"的事实且对已关闭/已退款账单重复执行清算分支，造成状态覆盖与审计失真。
    // 改为仅处理当前仍为已支付(PAY)的账单，其余直接跳过，保证退款回调幂等。
    List<Bill> bills = billMapper.selectBytradingOrderNo(tradingOrderNos);
    List<Long> toRefund = bills.stream()
            .filter(b -> BillStatus.PAY.getOrdinal().equals(b.getTransactionStatus()))
            .map(Bill::getTradingOrderNo)
            .distinct()
            .collect(Collectors.toList());
    if (CollUtil.isEmpty(toRefund)) {
        return;
    }
    // 修改点：退款时若账单当初用预交款抵扣过（prepaidAmount > 0），需将这部分预交款原子加回余额，
    // 否则用户退款后预交款被吞（既退了微信又没退预交款），造成资损与对账不一致。
    // 注意：仅 PAY 态账单会进入此处，回调重复推送时 toRefund 为空直接 return，故每笔预交款只回滚一次，天然幂等。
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
    billMapper.obatchUpdateByTradingOrderNoSelective(toRefund, BillStatus.CLOSE.getOrdinal(), new BigDecimal(0));
}
```

**设计亮点**：
- ✅ **退款回调幂等**：仅处理当前仍为已支付(PAY)的账单，其余直接跳过
- ✅ **预交款回滚**：退款时若账单当初用预交款抵扣过，需将这部分预交款原子加回余额
- ✅ **事务保护**：保证「账单置 CLOSE」与「预交款余额回滚」原子提交
- ✅ **天然幂等**：仅 PAY 态账单会进入此处，回调重复推送时 toRefund 为空直接 return

---

## 五、退款状态枚举与常量审计

### 5.1 退款状态定义不一致

**文件**：`TradingConstant.java` vs `RefundStatusEnum.java`

**TradingConstant 定义**：
```java
//失败
public static final Integer REFUND_STATUS_FAIL_0= 0;
//成功
public static final Integer REFUND_STATUS_SUCCESS_2 = 2;
//请求中
public static final Integer REFUND_STATUS_SENDING_1= 1;
//请求关闭
public static final Integer REFUND_STATUS_CLOSED_3= 3;
```

**RefundStatusEnum 枚举**：
```java
public enum RefundStatusEnum {
    SENDING(1, "退款中"),
    SUCCESS(2, "成功"),
    FAIL(3, "失败");
}
```

**问题分析**：

| 状态 | TradingConstant | RefundStatusEnum | 语义冲突 |
|---|---|---|---|
| 失败 | FAIL_0 = 0 | FAIL = 3 | ❌ code 不一致 |
| 成功 | SUCCESS_2 = 2 | SUCCESS = 2 | ✅ 一致 |
| 退款中 | SENDING_1 = 1 | SENDING = 1 | ✅ 一致 |
| 关闭 | CLOSED_3 = 3 | 缺失 | ❌ 枚举缺失 |

**风险**：
- 枚举的 FAIL(3) 对应常量的 CLOSED_3，语义混淆
- 退款关闭状态无法正确表达
- 可能导致退款状态判断错误

---

## 六、退款记录 Mapper 审计

### 6.1 退款记录查询硬编码渠道

**文件**：`RefundRecordMapper.xml:313-319`

```xml
<select id="selectListByTradingOrderNo" resultMap="ResultMapWithBLOBs">
    SELECT *
    FROM refund_record
    WHERE trading_order_no = #{tradingOrderNo}
      and trading_channel = '小程序支付'
    ORDER BY create_time DESC
</select>
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **硬编码 trading_channel** | 如果退款来自其他渠道（如现金、信用），查询会遗漏，导致退款幂等校验失效 | 移除硬编码条件或添加渠道参数 |

---

## 七、交易服务与交易 Mapper 审计

### 7.1 交易服务（TradingServiceImpl）

**文件**：`TradingServiceImpl.java`（61行）

**设计亮点**：
- ✅ **简洁清晰**：标准 CRUD，无业务逻辑
- ✅ **count 上限保护**：`count = NumberUtil.max(count, 10)` 防止全量加载

### 7.2 交易金额核对（TradingMapper.xml）

**文件**：`TradingMapper.xml`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **退款金额回写无乐观锁** | 并发退款时可能覆盖退款金额 | 添加乐观锁或原子操作（refund = refund + amount） |

---

## 八、充值与退款联动审计

### 8.1 充值原子增量提交

**文件**：`BillServiceImpl.java:539-623`

**关键代码**：

```java
// 修改点：原 balanceService.save(balance) 为覆盖式全字段写回，并发充值/扣减会丢失更新。
// 改为原子增量提交净变更：delta = 最终内存余额 - 充值前快照余额（充值+，抵扣-）。
BigDecimal delta = balance.getPrepaidBalance().subtract(originalPrepaid);
if (delta.compareTo(BigDecimal.ZERO) != 0) {
    balanceService.incrementPrepaid(prepaidRechargeRecord.getElderId(), delta);
}
```

**设计亮点**：
- ✅ **充值前快照**：记录充值前余额，用于末尾计算净变更量
- ✅ **原子增量提交**：delta = 最终内存余额 - 充值前快照余额，避免并发丢失更新

---

## 九、总结

### 9.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 退款状态枚举与常量不一致（FAIL code 不同，CLOSED 状态缺失） | `RefundStatusEnum.java` / `TradingConstant.java` | 状态语义混淆 |
| ⚠️ P2 | 退款记录查询硬编码 trading_channel = '小程序支付' | `RefundRecordMapper.xml:313-319` | 跨渠道退款幂等校验失效 |
| ⚠️ P2 | 退款查询只处理 SUCCESS 状态，其他状态会抛出异常 | `WechatCommonPayHandler.java:255-292` | 退款查询功能不完整 |
| ⚠️ P2 | refundTrading 方法无事务保护 | `WechatCommonPayHandler.java:154-252` | 微信退款成功但数据库操作失败时对账不一致 |
| ⚠️ P2 | 退款记录保存无幂等校验 | `WechatCommonPayHandler.java:216-241` | 微信重复回调时可能重复保存退款记录 |
| ⚠️ P2 | 退款幂等校验存在 TOCTOU 并发问题 | `BasicBeforePayHandler.java:54-71` | 并发退款时两个请求都可能通过校验 |
| ⚠️ P2 | 退款金额校验不完整（未校验累计退款金额） | `BasicBeforePayHandler.java:111-137` | 多次部分退款可能超过交易单金额 |
| ⚠️ P2 | 金额核对容错过度（金额节点缺失时视为通过） | `WechatCommonPayHandler.java:138-152` | 金额不一致的交易单被错误标记为已结算 |
| ⚠️ P2 | 退款查询结果可能为 null 导致 NPE | `WechatCommonPayHandler.java:261` | 系统崩溃 |
| ⚠️ P2 | 退款记录查询全量加载到内存过滤 | `RefundRecordServiceImpl.java:98-111` | 数据量大时性能问题 |
| ⚠️ P2 | 交易金额回写无乐观锁 | `WechatCommonPayHandler.java:212-214` | 并发退款时可能覆盖退款金额 |
| ⚠️ P2 | 使用已弃用常量 `BigDecimal.ROUND_HALF_UP` | `WechatCommonPayHandler.java:150` | 精度问题 |
| ✅ 通过 | 退款幂等校验修复（findRefundRecordByProductOrderNoAndSending） | `RefundRecordServiceImpl.java` | ✅ 防重复退款校验有效 |
| ✅ 通过 | 退款请求号稳定派生（交易单号+退款金额） | `WechatCommonPayHandler.java:183-184` | ✅ 事务回滚重试可复用微信侧原退款结果 |
| ✅ 通过 | 退款金额校验（不超过可退余额） | `WechatCommonPayHandler.java:162-179` | ✅ 防止超额退款 |
| ✅ 通过 | 退款累计退款金额回写 | `WechatCommonPayHandler.java:212-214` | ✅ 防止反复全额退款 |
| ✅ 通过 | 支付金额核对（微信返回实付金额 vs 本地交易单金额） | `WechatCommonPayHandler.java:94-103` | ✅ 防止前端改价 |
| ✅ 通过 | 退款回调幂等处理（仅处理 PAY 态账单） | `BillServiceImpl.java:746-774` | ✅ 防止重复退款清算 |
| ✅ 通过 | 退款预交款回滚 | `BillServiceImpl.java:766-772` | ✅ 防止预交款被吞 |
| ✅ 通过 | 充值原子增量提交（delta = 最终余额 - 快照余额） | `BillServiceImpl.java:539-623` | ✅ 防止并发丢失更新 |

### 9.2 退款与对账检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **退款幂等校验** | ✅ 通过 | 退款中记录存在时拒绝再次退款 |
| **退款请求号稳定派生** | ✅ 通过 | 事务回滚重试可复用微信侧原退款结果 |
| **退款金额校验** | ⚠️ 部分 | 单笔校验完善，累计退款校验缺失 |
| **退款累计金额回写** | ✅ 通过 | 退款受理成功后回写累计退款金额 |
| **支付金额核对** | ⚠️ 部分 | 新交易单强制核对，旧交易单容错过度 |
| **退款回调幂等** | ✅ 通过 | 仅处理 PAY 态账单 |
| **退款预交款回滚** | ✅ 通过 | 退款时回滚预交款余额 |
| **充值原子增量提交** | ✅ 通过 | delta = 最终余额 - 快照余额 |
| **退款状态枚举一致性** | ❌ 失败 | FAIL code 不一致，CLOSED 状态缺失 |
| **退款记录查询渠道** | ❌ 失败 | 硬编码 trading_channel |

---

## 十、优化建议

### 10.1 立即（部署前必须）

- [ ] **统一退款状态枚举**：对齐 RefundStatusEnum 与 TradingConstant，添加 CLOSED 状态
- [ ] **移除退款记录查询硬编码渠道**：`selectListByTradingOrderNo` 移除 `trading_channel = '小程序支付'`
- [ ] **退款记录保存添加幂等校验**：微信重复回调时检查退款记录是否已存在
- [ ] **退款查询结果添加空值判断**：防止 NPE

### 10.2 短期（1-2 周）

- [ ] **refundTrading 方法添加事务保护**：保证微信退款成功与数据库操作原子提交
- [ ] **退款幂等校验添加数据库唯一索引兜底**：防止 TOCTOU 并发问题
- [ ] **退款金额校验添加累计退款金额校验**：多次部分退款场景
- [ ] **交易金额回写添加乐观锁或原子操作**：`refund = refund + amount`
- [ ] **退款查询完善状态映射**：支持查询退款中/关闭/异常状态
- [ ] **替换已弃用常量**：`BigDecimal.ROUND_HALF_UP` 改为 `RoundingMode.HALF_UP`
- [ ] **退款记录查询添加 SQL 方法**：直接查询 SENDING 状态记录，避免全量加载

### 10.3 中期（1-2 月）

- [ ] **金额核对容错策略调整**：对旧交易单进行数据迁移，新交易单强制金额核对
- [ ] **添加退款对账定时任务**：定期核对交易单与退款记录一致性
- [ ] **添加退款状态机**：明确退款状态流转规则（退款中→成功/失败/关闭）
- [ ] **退款记录添加渠道参数**：支持多渠道路由查询

### 10.4 长期（2-3 月）

- [ ] **引入退款对账系统**：自动化对账、差异告警、人工复核流程
- [ ] **引入分布式事务**：退款涉及多系统时保证最终一致性
- [ ] **引入退款风控系统**：异常退款检测、频率限制、金额阈值告警

---

## 十一、附录：退款链路完整流程图

### 11.1 退款申请链路

```
用户发起退款
    ↓
BillServiceImpl.refundOrder / WechatCommonPayHandler.refundTrading
    ↓
BasicBeforePayHandler.checkeRefundTrading（参数校验）
    ├─ 交易号非空
    ├─ 退款请求号非空
    ├─ 退款金额非空
    └─ 退款金额 ≤ 交易单金额
    ↓
BasicBeforePayHandler.idempotentRefundTrading（幂等校验）
    ├─ 查询本地交易单（必须存在且已结算）
    └─ 查询退款中记录（存在则拒绝）
    ↓
调用微信退款接口
    ↓
回写交易单累计退款金额（refund = refund + amount）
    ↓
保存退款记录（状态：退款中）
    ↓
返回退款结果
```

### 11.2 退款回调链路

```
微信退款回调（可能重复推送）
    ↓
BillServiceImpl.refundOrder
    ↓
过滤仅处理 PAY 态账单（幂等）
    ↓
回滚预交款余额（prepaidAmount > 0 时）
    ↓
更新账单状态为 CLOSE
    ↓
记录退款日志
```

### 11.3 退款查询链路

```
用户查询退款状态
    ↓
WechatCommonPayHandler.queryRefundTrading
    ↓
查询本地退款记录
    ↓
调用微信退款查询接口
    ↓
更新本地退款记录状态
    ↓
返回退款状态
```

---

_本轮审查方式：退款记录服务模块审计（RefundRecordServiceImpl 132行全量审计）、支付 Handler 模块架构审计（BeforePayHandler/CommonPayHandler/BasicBeforePayHandler/WechatCommonPayHandler/WechatWapPayHandler 6个文件）、退款链路完整性审计（退款申请→退款审批→退款执行→退款回调）、退款状态枚举与常量一致性审计、退款记录 Mapper 审计（硬编码渠道问题）、退款回调与预交款回滚审计（BillServiceImpl refundOrder 746-774行）、充值与退款联动审计（BillServiceImpl savePrepaidRechargeRecord 539-623行）。_
