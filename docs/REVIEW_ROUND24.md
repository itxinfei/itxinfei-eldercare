# 第二十四轮审查结果（接口幂等性与分布式事务 + 支付安全 + 并发控制 + 消息消费幂等 + 状态机一致性）

> 本轮重点：支付/退款/订单接口幂等性设计、分布式事务边界、数据库并发控制（CAS/乐观锁）、消息消费幂等、状态机一致性、退款金额安全、分布式锁使用。

---

## 一、幂等性设计总览

### 1.1 幂等性实现矩阵

| 接口/场景 | 幂等策略 | 实现方式 | 评分 |
|---|---|---|---|
| **月度账单生成** | 业务异常 | 查询 + 抛异常（"已生成"） | ⭐⭐⭐ |
| **护理任务生成** | 无 | 无幂等保护（重复执行重复插入） | ⭐ |
| **余额充值** | 唯一索引 + DuplicateKeyException | 查-插 + 异常回退 | ⭐⭐⭐⭐ |
| **余额扣减** | SQL 原子操作 | `prepaid_balance = prepaid_balance + amount` | ⭐⭐⭐⭐⭐ |
| **支付下单** | 状态机判断 | 查询交易单 + 状态判定 | ⭐⭐⭐⭐ |
| **退款申请** | 分布式锁 + 退款请求号幂等 | Redisson 锁 + out_request_no 稳定派生 | ⭐⭐⭐⭐⭐ |
| **订单支付回调** | CAS 更新 | `batchUpdateByTradingOrderNoSelective` + 源状态过滤 | ⭐⭐⭐⭐⭐ |
| **订单退款回调** | CAS 更新 | `batchUpdateByTradingOrderNoSelective` + 源状态过滤 | ⭐⭐⭐⭐⭐ |
| **退住审批** | CAS 推进 | `casFlowStatusOrThrow`（where flow_status = 期望值） | ⭐⭐⭐⭐⭐ |
| **设备数据消费** | 无 | 无幂等保护（重复消费重复插入） | ⭐ |

### 1.2 幂等性缺失风险

| # | 场景 | 风险 | 建议 |
|---|---|---|---|
| 1 | **护理任务生成** | 定时任务重复执行导致任务重复派单 | 添加唯一索引或先删后插 |
| 2 | **设备数据消费** | 消息重投导致设备数据重复入库 | 使用 messageId 去重（Redis SETNX） |
| 3 | **月度账单生成** | 并发生成导致重复账单 | 添加数据库唯一索引（elder_id + bill_month） |

---

## 二、支付接口幂等性深度分析

### 2.1 支付下单幂等性（✅ 优秀）

**文件**：`BasicBeforePayHandler.java:33-51`

```java
@Override
public void idempotentCreateTrading(TradingVo tradingVo) throws ProjectException {
    // 查询当前订单对应的最近交易单
    Trading trading = tradingService.findTradByProductOrderNo(
        tradingVo.getProductOrderNo(), tradingVo.getTradingType());
    // 交易单为空：之前未对此订单做过支付
    if (EmptyUtil.isNullOrEmpty(trading)) {
        tradingVo.setTradingOrderNo(UUID.getSecureRandom().nextLong());
        return;
    }
    // 交易单不为空：判定交易单状态
    if (trading.getTradingState().equals(TradingConstant.TRADE_SUCCESS_4)) {
        throw new ProjectException(TradingEnum.TRADING_STATE_SUCCEED);  // 已结算，不可再付
    } else if (trading.getTradingState().equals(TradingConstant.TRADE_WAIT_BUYER_PAY_1)) {
        throw new ProjectException(TradingEnum.TRADING_STATE_PAYING);   // 付款中，不可重复下单
    } else if (trading.getTradingState().equals(TradingConstant.TRADE_CLOSED_5)) {
        tradingVo.setTradingOrderNo(UUID.getSecureRandom().nextLong());  // 已关闭，可重新下单
    }
}
```

**设计亮点**：
- ✅ 按 `product_order_no` 查询已有交易单
- ✅ 根据交易单状态决定策略（已结算拒绝、付款中拒绝、已关闭重新下单）
- ✅ 为新建交易单分配唯一 `tradingOrderNo`

**潜在问题**：
- ⚠️ "查-插"非原子，高并发下可能穿透（极小概率）
- ⚠️ 建议：添加数据库唯一索引（`product_order_no + trading_type`）兜底

### 2.2 退款接口幂等性（✅ 优秀）

**文件**：`CommonPayFeignController.java:60-98` + `BasicBeforePayHandler.java:54-71`

**多层防护**：

1. **分布式锁**（防止并发退款）：
```java
String key = TradingCacheConstant.REFUND_PAY + productOrderNo
    + (channel == null ? "" : ":" + channel);
RLock lock = redissonClient.getFairLock(key);
locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
```

2. **退款幂等校验**（防止重复退款）：
```java
@Override
public void idempotentRefundTrading(TradingVo tradingVo) {
    // 查询交易单是否为已结算状态
    Trading trading = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
    if (EmptyUtil.isNullOrEmpty(trading) || !TradingConstant.TRADE_SUCCESS_4.equals(trading.getTradingState())) {
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }
    // 查询是否有退款中的退款记录
    RefundRecord refundRecord = refundRecordService
        .findRefundRecordByProductOrderNoAndSending(tradingVo.getProductOrderNo());
    if (!EmptyUtil.isNullOrEmpty(refundRecord)) {
        throw new ProjectException(TradingEnum.REFUND_FAIL);  // 存在退款中记录，拒绝
    }
}
```

3. **退款请求号幂等**（防止微信侧重复退款）：
```java
// 退款请求号由「交易单号 + 本次退款金额」稳定派生
String idempotencyKey = tradingVo.getTradingOrderNo() + "-" + operTionRefund.toPlainString();
tradingVo.setOutRequestNo(idempotencyKey.hashCode() & 0x7FFFFFFFL);
```

**设计亮点**：
- ✅ 分布式锁粒度细化到"订单号 + 支付渠道"
- ✅ 退款前校验交易单状态（必须已结算）
- ✅ 退款前校验是否存在"退款中"记录
- ✅ 退款请求号稳定派生（相同参数调用返回微信侧原结果）
- ✅ 累计退款金额校验（不超过订单金额）
- ✅ 锁释放前校验 `isHeldByCurrentThread()`（防止误释放）

### 2.3 支付回调幂等性（✅ 优秀）

**文件**：`OrderServiceImpl.java:277-310`

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void payOrder(List<Long> tradingOrderNos) {
    // 只允许「待支付」订单迁移到「待服务」
    // 受影响行数为 0 说明这批交易单已被处理过（回调重复推送），直接返回
    int updated = orderMapper.batchUpdateByTradingOrderNoSelective(
            tradingOrderNos,
            OrderStatus.PENDING_DO.getCode(),
            Collections.singletonList(OrderStatus.PENDING_PAY.getCode()));
    if (updated == 0) {
        log.info("支付回调无可迁移订单（可能已处理过），跳过护理任务生成");
        return;  // 幂等：回调重复推送直接返回
    }
    // 生成护理任务...
}
```

**设计亮点**：
- ✅ 使用 CAS 更新（`WHERE status = 源状态`）
- ✅ 受影响行数为 0 时直接返回（幂等保护）
- ✅ 源状态过滤（只允许"待支付"迁移）

### 2.4 退款回调幂等性（✅ 优秀）

**文件**：`OrderServiceImpl.java:320-339`

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void refundOrder(List<Long> tradingOrderNos) {
    // 只允许「待服务/服务中/已完成」等已支付态订单迁移到「已退款」
    // 并在受影响行数为 0（退款回调重复推送）时直接返回，保证退款处理幂等
    int updated = orderMapper.batchUpdateByTradingOrderNoSelective(
            tradingOrderNos,
            OrderStatus.REFUND.getCode(),
            Arrays.asList(OrderStatus.PENDING_DO.getCode(),
                    OrderStatus.DONE.getCode(),
                    OrderStatus.FINISHED.getCode()));
    if (updated == 0) {
        log.info("退款回调无可迁移订单（可能已处理过），跳过护理任务作废");
        return;  // 幂等：回调重复推送直接返回
    }
    // 作废护理任务...
}
```

---

## 三、分布式事务边界分析

### 3.1 事务边界清单

| 方法 | 事务 | 外部调用 | 一致性风险 |
|---|---|---|---|
| `BillServiceImpl.createMonthBill` | `@Transactional` | 无 | ✅ 无风险 |
| `BillServiceImpl.cancelById` | `@Transactional` | 无 | ✅ 无风险 |
| `OrderServiceImpl.payOrder` | `@Transactional` | 护理任务生成 | ⚠️ 任务生成失败不回滚订单 |
| `OrderServiceImpl.refundOrder` | `@Transactional` | 护理任务作废 | ⚠️ 任务作废失败不回滚订单 |
| `OrderServiceImpl.cancelOrder` | ❌ 无事务 | 支付渠道关单 | 🔴 高风险 |
| `RetreatServiceImpl.*` | `@Transactional` | 退款 + 账单更新 | ⚠️ 需补偿 |
| `BalanceServiceImpl.close` | `@Transactional` | 账单关闭 | ✅ 同一事务 |
| `RefundRecordServiceImpl.*` | ❌ 无事务 | 微信退款 | 🔴 需补偿 |

### 3.2 取消订单事务缺失（🔴 高风险）

**文件**：`OrderServiceImpl.java:161`

```java
@Override
// ❌ 缺少 @Transactional
public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {
    // ...
    TradingVo tradingVo = new TradingVo();
    tradingVo.setTradingOrderNo(order.getTradingOrderNo());
    tradingVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
    try {
        wechatCommonPayHandler.closeTrading(tradingVo);  // 外部调用：关闭微信侧
    } catch (Exception e) {
        log.error("关闭支付渠道单失败...");
        continue;
    }
    order.setStatus(OrderStatus.CLOSE.getCode());  // 本地更新
    orderService.save(order);  // ← 外部调用失败时本地已更新，无回滚
}
```

**风险**：
- 先关微信侧渠道单，再更新本地订单
- 如果本地更新失败，微信侧已关闭但本地仍为"待支付"
- 用户已付款但订单被关闭（资损）

**修复建议**：

```java
@Override
@Transactional(rollbackFor = Exception.class)  // 补事务
public OrderVo cancelOrder(Long orderId, String reason, Integer createType) {
    // ...
    // 先关外部渠道
    wechatCommonPayHandler.closeTrading(tradingVo);
    // 再更新本地（事务内）
    order.setStatus(OrderStatus.CLOSE.getCode());
    orderService.save(order);
    // 如果本地抛异常，事务回滚，微信侧需补偿机制（或改为本地事务消息）
}
```

### 3.3 退款分布式事务（⚠️ 需补偿）

**文件**：`WechatCommonPayHandler.java:155-252`

```java
public TradingVo refundTrading(TradingVo tradingVo) {
    // 1. 查询交易单（本地）
    Trading tradingHandler = tradingService.findTradByTradingOrderNo(tradingVo.getTradingOrderNo());
    
    // 2. 调用微信退款（外部）
    RefundResponse refundResponse = factory.Common().refund(...);
    
    // 3. 更新本地交易单（累计退款金额）
    tradingHandler.setIsRefund(SuperConstant.YES);
    tradingHandler.setRefund(refunded.add(tradingVo.getOperTionRefund()));
    tradingService.saveOrUpdate(tradingHandler);
    
    // 4. 保存退款单
    refundRecordService.saveOrUpdate(refundRecord);
}
```

**问题**：
- 步骤 2（微信退款）成功后，步骤 3/4 失败，导致微信已退但本地未记录
- 用户实际已退款，但系统显示未退款（资损）

**当前防护**：
- ✅ 退款请求号幂等（重试时返回微信原结果）
- ✅ 退住清算在事务内先发起退款，事务回滚后重试可复用原退款结果

**改进建议**：

```java
// 方案 1：本地消息表
@Transactional
public TradingVo refundTrading(TradingVo tradingVo) {
    // 1. 调用微信退款
    RefundResponse refundResponse = factory.Common().refund(...);
    
    // 2. 更新本地交易单
    tradingHandler.setRefund(refunded.add(tradingVo.getOperTionRefund()));
    tradingService.saveOrUpdate(tradingHandler);
    
    // 3. 保存退款单（同一事务）
    refundRecordService.saveOrUpdate(refundRecord);
}

// 方案 2：补偿任务
@XxlJob("refundCompensationJob")
public void refundCompensationJob() {
    // 查询退款中但超过 24 小时的退款记录
    List<RefundRecord> records = refundRecordService.findStuckSending();
    for (RefundRecord record : records) {
        // 主动查询微信退款状态
        RefundRecordVo status = wechatCommonPayHandler.queryRefundTrading(record);
        // 如果微信侧已成功，更新本地状态
        if (status.isSuccess()) {
            refundRecordService.updateStatus(record.getId(), SUCCESS);
        }
    }
}
```

---

## 四、数据库并发控制分析

### 4.1 CAS（Compare And Set）实现

#### 4.1.1 退住审批 CAS（✅ 优秀）

**文件**：`RetreatServiceImpl.java:680-687`

```java
private void casFlowStatusOrThrow(Retreat retreat, Integer targetStatus) {
    int rows = retreatMapper.casFlowStatus(retreat.getId(), retreat.getFlowStatus(), targetStatus);
    if (rows == 0) {
        log.warn("退住审批并发拦截：流程状态已变更。retreatId={}, expectFlowStatus={}, targetFlowStatus={}",
                retreat.getId(), retreat.getFlowStatus(), targetStatus);
        throw new BaseException("该退住单已被其他人处理，请刷新后重试");
    }
}
```

**设计亮点**：
- ✅ 使用数据库行级 CAS（`WHERE flow_status = 期望值`）
- ✅ 受影响行数为 0 时抛异常回滚整个事务
- ✅ 防止用户重复点击或消息重投导致的重复执行

#### 4.1.2 订单状态 CAS（✅ 优秀）

**文件**：`OrderMapper.xml`

```xml
<update id="batchUpdateByTradingOrderNoSelective">
    UPDATE order
    SET status = #{targetStatus}
    WHERE trading_order_no IN
    <foreach collection="list" item="item" separator="," open="(" close=")">
        #{item}
    </foreach>
    AND status IN
    <foreach collection="sourceStatuses" item="item" separator="," open="(" close=")">
        #{item}
    </foreach>
</update>
```

**设计亮点**：
- ✅ 源状态过滤（只允许指定状态迁移）
- ✅ 受影响行数为 0 时直接返回（幂等）

### 4.2 唯一索引兜底

#### 4.2.1 余额表唯一索引（✅ 优秀）

**文件**：`BalanceServiceImpl.java:55-77`

```java
@Override
public void save(Balance balance) {
    if (balance.getId() == null) {
        Balance exists = balanceMapper.selectByElderId(balance.getElderId());
        if (ObjectUtil.isEmpty(exists)) {
            try {
                balanceMapper.insertSelective(balance);
                return;
            } catch (DuplicateKeyException e) {
                // 并发场景下其他线程已先插入该 elder_id 的记录，回退到查询已有记录再更新
                exists = balanceMapper.selectByElderId(balance.getElderId());
                if (ObjectUtil.isEmpty(exists)) {
                    throw e;  // 极端情况下仍查不到，直接抛出让上层感知
                }
            }
        }
        balance.setId(exists.getId());
    }
    balanceMapper.updateByPrimaryKeySelective(balance);  // 仅更新非空字段
}
```

**设计亮点**：
- ✅ 查-插 + DuplicateKeyException 兜底
- ✅ 使用 `updateByPrimaryKeySelective`（仅更新非空字段，避免覆盖押金）
- ✅ 依赖 `balance.elder_id` 唯一索引（`uk_elder_id`）

#### 4.2.2 缺失唯一索引建议

| 表 | 建议索引 | 理由 |
|---|---|---|
| `bill` | `uk_elder_id_month (elder_id, bill_month)` | 防止并发生成重复月度账单 |
| `nursing_task` | `uk_elder_id_project_date (elder_id, project_id, task_date)` | 防止重复生成护理任务 |
| `trading` | `uk_product_order_no_type (product_order_no, trading_type)` | 防止重复创建交易单 |

### 4.3 SQL 原子操作

#### 4.3.1 余额增减（✅ 优秀）

**文件**：`BalanceMapper.xml:230-234`

```xml
<update id="incrementPrepaid">
    UPDATE balance
    SET
        prepaid_balance = prepaid_balance + #{amount,jdbcType=DECIMAL},
        update_time = NOW()
    WHERE elder_id = #{elderId,jdbcType=BIGINT}
</update>
```

**设计亮点**：
- ✅ SQL 级别原子操作（`prepaid_balance = prepaid_balance + amount`）
- ✅ 无需先读出再写回（避免并发丢失更新）
- ✅ 支持负数扣减

---

## 五、消息消费幂等性分析

### 5.1 AMQP 设备数据消费（⚠️ 需改进）

**文件**：`AmqpClient.java:171-230`

```java
private void processMessage(Message message) {
    try {
        // 解析消息
        Content c = JSONUtil.toBean(content, Content.class);
        String messageId = message.getStringProperty("messageId");
        
        // 查询设备
        List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(c.getIotId()));
        if (ObjectUtil.isEmpty(devices)) {
            message.acknowledge();  // 设备不存在，丢弃
            return;
        }
        
        // 插入设备数据（❌ 无幂等保护）
        c.getItems().forEach((key, value) -> {
            deviceDataMapper.insert(build);  // ← 重复消费会重复插入
        });
        
        // 更新 Redis 缓存
        redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, c.getIotId(), JSONUtil.toJsonStr(list));
        
        message.acknowledge();
    } catch (Exception e) {
        logger.error("processMessage occurs error ", e);
        // ❌ 异常时不确认，触发重投（无限循环风险）
    }
}
```

**问题**：
- ❌ 无消息去重（messageId），重复消费会重复插入数据
- ❌ 异常时不确认消息，Broker 无限重投（可能死循环）

**修复建议**：

```java
private void processMessage(Message message) {
    try {
        String messageId = message.getStringProperty("messageId");
        
        // 幂等去重：使用 Redis SETNX
        Boolean isNew = redisTemplate.opsForValue()
            .setIfAbsent("mq:device:" + messageId, "1", 7, TimeUnit.DAYS);
        if (!Boolean.TRUE.equals(isNew)) {
            logger.info("消息已消费，跳过。messageId={}", messageId);
            message.acknowledge();
            return;
        }
        
        // 业务逻辑...
        
        message.acknowledge();
    } catch (Exception e) {
        logger.error("processMessage occurs error ", e);
        // 记录异常，避免无限重投
        redisTemplate.opsForList().leftPush("mq:device:dead", content);
        message.acknowledge();  // 确认消息，避免死循环
    }
}
```

---

## 六、分布式锁使用分析

### 6.1 退款分布式锁（✅ 优秀）

**文件**：`CommonPayFeignController.java:60-98`

```java
String key = TradingCacheConstant.REFUND_PAY + productOrderNo
    + (channel == null ? "" : ":" + channel);
RLock lock = redissonClient.getFairLock(key);
boolean locked = false;
try {
    locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
    if (!locked) {
        log.warn("退款获取分布式锁失败, productOrderNo={}", productOrderNo);
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }
    // 业务逻辑...
} catch (InterruptedException e) {
    Thread.currentThread().interrupt();  // 恢复中断标志
    throw new ProjectException(TradingEnum.REFUND_FAIL);
} finally {
    if (locked && lock.isHeldByCurrentThread()) {  // 仅释放自己持有的锁
        lock.unlock();
    }
}
```

**设计亮点**：
- ✅ 使用公平锁（`getFairLock`，防止饥饿）
- ✅ 锁粒度细化到"订单号 + 支付渠道"
- ✅ `tryLock` 带超时（防止死锁）
- ✅ `InterruptedException` 恢复中断标志
- ✅ `finally` 中校验 `isHeldByCurrentThread()`（防止误释放）

### 6.2 限流分布式锁（✅ 优秀）

**文件**：`RateLimitInterceptor.java:56-78`

```java
@Override
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    if (!rateLimitEnabled) {
        return true;
    }
    String ip = getClientIp(request);
    String uri = request.getRequestURI();
    String key = RATE_LIMIT_PREFIX + ip + ":" + uri;
    RRateLimiter rateLimiter = redissonClient.getRateLimiter(key);
    // 初始化限流器（幂等：已初始化则跳过）
    rateLimiter.trySetRate(RateType.OVERALL, rateLimitRate, rateLimitInterval, RateIntervalUnit.SECONDS);
    if (!rateLimiter.tryAcquire(1)) {
        log.warn("接口触发限流, ip={}, uri={}", ip, uri);
        throw new BaseException("请求过于频繁，请稍后再试");
    }
    return true;
}
```

**设计亮点**：
- ✅ 按"IP + URI"维度限流
- ✅ 配置开关控制（默认关闭）
- ✅ 兼容反向代理 X-Forwarded-For

---

## 七、状态机一致性分析

### 7.1 订单状态机

```
┌─────────────┐
│ PENDING_PAY │ ← 待支付（初始状态）
│      1      │
└──────┬──────┘
       │ 支付成功
       ▼
┌─────────────┐
│ PENDING_DO  │ ← 待服务
│      2      │
└──────┬──────┘
       │ 开始服务
       ▼
┌─────────────┐
│    DONE     │ ← 服务中/已完成
│      3      │
└──────┬──────┘
       │ 30分钟后
       ▼
┌─────────────┐
│  FINISHED   │ ← 已完成（终态）
│      4      │
└─────────────┘

可从任意状态迁移到：
┌─────────────┐
│   CLOSE     │ ← 已关闭（终态）
│      5      │
└─────────────┘
┌─────────────┐
│   REFUND    │ ← 已退款（终态）
│      6      │
└─────────────┘
```

**CAS 保护**：
- 支付回调：只允许 `PENDING_PAY → PENDING_DO`
- 退款回调：只允许 `PENDING_DO/DONE/FINISHED → REFUND`
- 超时关单：只允许 `PENDING_PAY → CLOSE`

### 7.2 退住流程状态机

```
┌──────────┐    ┌──────────┐    ┌──────────┐    ┌──────────┐
│  申请退住 │───▶│ 申请审批  │───▶│ 解除合同  │───▶│ 调整账单  │
│APPLY(0)  │    │APPROVAL  │    │RESCISSION│    │RECONCILIATION│
└──────────┘    └──────────┘    └──────────┘    └──────────┘
                                                       │
┌──────────┐    ┌──────────┐    ┌──────────┐           │
│ 费用清算  │◀───│ 退住审批  │◀───│ 账单审批  │◀──────────┘
│SETTLEMENT│    │RETREAT   │    │BILL      │
└──────────┘    └──────────┘    └──────────┘

退住单状态：
┌─────────────┐
│APPLICATION  │ ← 申请中（初始）
│     1       │
└──────┬──────┘
       │
   ┌───┴───┐
   │       │
   ▼       ▼
┌─────┐  ┌───────┐
│CLOSE│  │FINISHED│
│  3  │  │   2    │
└─────┘  └───────┘
```

**CAS 保护**：
- 每步审批通过 `casFlowStatusOrThrow` 推进
- 受影响行数为 0 时抛异常（防止并发重复处理）

### 7.3 退款记录状态机

```
┌─────────────┐
│  SENDING    │ ← 退款中（初始）
│     1       │
└──────┬──────┘
       │
   ┌───┴───┐
   │       │
   ▼       ▼
┌─────┐  ┌───────┐
│SUCCESS│ │ FAIL  │
│  2   │  │  0    │
└─────┘  └───────┘
```

---

## 八、退款金额安全分析

### 8.1 退款金额校验（✅ 优秀）

**文件**：`WechatCommonPayHandler.java:162-178`

```java
BigDecimal tradingAmount = tradingHandler.getTradingAmount() == null
        ? BigDecimal.ZERO : tradingHandler.getTradingAmount();
BigDecimal refunded = tradingHandler.getRefund() == null
        ? BigDecimal.ZERO : tradingHandler.getRefund();
tradingVo.setTradingAmount(tradingAmount);
tradingVo.setRefund(refunded);

// 只在调用方未指定金额时才默认全额
BigDecimal operTionRefund = tradingVo.getOperTionRefund();
if (operTionRefund == null || operTionRefund.compareTo(BigDecimal.ZERO) <= 0) {
    operTionRefund = tradingAmount.subtract(refunded);  // 可退余额
}
// 校验不得超过可退余额
if (operTionRefund.compareTo(tradingAmount.subtract(refunded)) > 0) {
    log.error("退款金额超过可退余额, tradingOrderNo={}, 申请={}, 可退={}",
            tradingVo.getTradingOrderNo(), operTionRefund, tradingAmount.subtract(refunded));
    throw new ProjectException(TradingEnum.REFUND_FAIL);
}
```

**设计亮点**：
- ✅ 空值防御（null → ZERO）
- ✅ 部分退款支持（调用方可指定金额）
- ✅ 默认全额退款（未指定金额时）
- ✅ 可退余额校验（累计退款不超过订单金额）

### 8.2 支付金额核对（✅ 优秀）

**文件**：`WechatCommonPayHandler.java:94-151`

```java
// 支付成功时必须核对微信返回的实付金额与本地交易单金额
if (TradingConstant.WECHAT_TRADE_SUCCESS.equals(queryResponse.getTradeState())
        && !amountMatched(tradingHandler, queryResponse)) {
    log.error("微信支付金额核对失败，拒绝置为已结算。tradingOrderNo={}, 本地金额={}, 微信返回={}",
            tradingVo.getTradingOrderNo(), tradingHandler.getTradingAmount(), ...);
    // 金额不符时不置成功态
}
```

**设计亮点**：
- ✅ 状态 + 金额双重校验
- ✅ 防止前端改价攻击

---

## 九、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| ⚠️ | 取消订单无事务 + 外部调用无补偿 | `OrderServiceImpl.java:161` | 需修复 |
| ⚠️ | 退款分布式事务无补偿机制 | `WechatCommonPayHandler.java:155` | 建议补偿任务 |
| ⚠️ | 设备数据消费无幂等保护 | `AmqpClient.java:207` | 建议 messageId 去重 |
| ⚠️ | 护理任务生成无幂等保护 | `NursingTaskServiceImpl.java:314` | 建议唯一索引 |
| ⚠️ | 月度账单生成无唯一索引兜底 | `BillServiceImpl.java:116` | 建议添加唯一索引 |
| — | 退款接口幂等设计完善 | `BasicBeforePayHandler.java:54` | ✅ 优秀 |
| — | 支付回调幂等设计完善 | `OrderServiceImpl.java:278` | ✅ 优秀 |
| — | 退款回调幂等设计完善 | `OrderServiceImpl.java:321` | ✅ 优秀 |
| — | 退住审批 CAS 并发控制完善 | `RetreatServiceImpl.java:680` | ✅ 优秀 |
| — | 余额扣减 SQL 原子操作 | `BalanceMapper.xml:230` | ✅ 优秀 |
| — | 余额充值唯一索引兜底 | `BalanceServiceImpl.java:55` | ✅ 优秀 |
| — | 退款分布式锁设计完善 | `CommonPayFeignController.java:60` | ✅ 优秀 |
| — | 退款金额安全校验完善 | `WechatCommonPayHandler.java:162` | ✅ 优秀 |
| — | 支付金额核对完善 | `WechatCommonPayHandler.java:94` | ✅ 优秀 |
| — | 限流分布式锁设计完善 | `RateLimitInterceptor.java:56` | ✅ 优秀 |

---

## 十、幂等性与事务优化建议

### 立即（部署前必须）

- [ ] 取消订单补充 `@Transactional`（或改为本地事务消息）
- [ ] 退款补偿任务（定时查询"退款中"超时记录，主动查询微信侧状态）

### 短期（1-2 周）

- [ ] 设备数据消费添加 messageId 去重（Redis SETNX）
- [ ] 护理任务生成添加唯一索引（`elder_id + project_id + task_date`）
- [ ] 月度账单生成添加唯一索引（`elder_id + bill_month`）
- [ ] 支付下单添加唯一索引（`product_order_no + trading_type`）

### 中期（1-2 月）

- [ ] 引入本地消息表（保证跨服务最终一致性）
- [ ] 引入 Seata AT 模式（分布式事务）
- [ ] 引入 Canal（MySQL binlog 订阅，异步同步）

---

_本轮审查方式：支付接口幂等性深度分析 + 分布式事务边界审计 + 数据库并发控制评估 + 消息消费幂等分析 + 状态机一致性验证 + 退款金额安全审查 + 分布式锁使用分析。_
