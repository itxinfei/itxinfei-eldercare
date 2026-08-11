# 第三十七轮审查结果（后端并发控制与事务边界深度审计）

> 本轮重点：分布式锁使用（Redisson）、数据库 CAS 乐观锁、SQL 原子操作、事务注解规范、事务隔离级别、唯一索引幂等兜底、并发场景下的余额与退款安全。

---

## 一、并发控制架构总览

### 1.1 并发控制层次图

```
┌─────────────────────────────────────────────────────────────────────┐
│                     并发控制层次架构                                  │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  第一层：Redis 分布式锁（Redisson）                                   │
│       │                                                             │
│       ├─ OrderController.refundTrading()      退款锁（订单号）       │
│       ├─ CustomOrderController.refundTrading() C端退款锁（订单号）   │
│       └─ CommonPayFeignController.refundTrading() 支付退款锁（订单+渠道）│
│                                                                     │
│  第二层：数据库 CAS 乐观锁                                            │
│       │                                                             │
│       ├─ RetreatMapper.casFlowStatus()        退住流程状态推进       │
│       ├─ RetreatMapper.casStatus()            退住业务状态变更       │
│       └─ CheckInServiceImpl (多处)            入住流程状态推进       │
│                                                                     │
│  第三层：SQL 原子操作                                                 │
│       │                                                             │
│       └─ BalanceMapper.incrementPrepaid()    余额原子增减（upsert）  │
│                                                                     │
│  第四层：唯一索引幂等兜底                                             │
│       │                                                             │
│       ├─ balance.uk_elder_id                 余额唯一索引 + DKE 捕获 │
│       ├─ member.uk_open_id                   会员唯一索引 + DKE 捕获 │
│       └─ member_elder                        家人绑定唯一索引        │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

### 1.2 并发控制使用统计

| 机制 | 使用位置数 | 文件 | 评分 |
|---|---|---|---|
| **Redis 分布式锁** | 3 | OrderController / CustomOrderController / CommonPayFeignController | ⭐⭐⭐⭐ |
| **CAS 乐观锁** | 5+ | RetreatMapper / CheckInServiceImpl | ⭐⭐⭐⭐⭐ |
| **SQL 原子操作** | 1 | BalanceMapper.incrementPrepaid | ⭐⭐⭐⭐⭐ |
| **唯一索引 + DKE** | 3 | BalanceServiceImpl / MemberServiceImpl / MemberElderServiceImpl | ⭐⭐⭐⭐⭐ |

---

## 二、Redis 分布式锁审计

### 2.1 分布式锁使用位置

| 文件 | 方法 | 锁 Key | 锁类型 | 超时 |
|---|---|---|---|---|
| `OrderController.java:128` | `refundTrading` | `REFUND_PAY + productOrderNo` | FairLock | 10秒 |
| `CustomOrderController.java:172` | `refundTrading` | `REFUND_PAY + productOrderNo` | FairLock | 10秒 |
| `CommonPayFeignController.java:73` | `refundTrading` | `REFUND_PAY + productOrderNo + channel` | FairLock | 10秒 |

### 2.2 分布式锁实现分析

#### 2.2.1 OrderController 退款锁

**文件**：`OrderController.java:126-152`

```java
String key = TradingCacheConstant.REFUND_PAY + productOrderNo;
RLock lock = redissonClient.getFairLock(key);
boolean locked = false;
try {
    locked = lock.tryLock(TradingCacheConstant.REDIS_WAIT_TIME, TimeUnit.SECONDS);
    if (!locked) {
        log.warn("退款获取分布式锁失败, productOrderNo={}", productOrderNo);
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    }
    tradingVo.setCreateType(2);
    return ResponseResult.success(wechatCommonPayHandler.refundTrading(tradingVo));
} catch (InterruptedException e) {
    Thread.currentThread().interrupt();
    log.error("退款加锁被中断, productOrderNo={}, 异常:{}", productOrderNo, ExceptionsUtil.getStackTraceAsString(e));
    throw new ProjectException(TradingEnum.REFUND_FAIL);
} catch (ProjectException e) {
    throw e;
} catch (RuntimeException e) {
    log.error("统一收单交易退款接口异常, productOrderNo={}, 异常:{}", productOrderNo, ExceptionsUtil.getStackTraceAsString(e));
    throw new ProjectException(TradingEnum.REFUND_FAIL);
} finally {
    if (locked && lock.isHeldByCurrentThread()) {
        lock.unlock();
    }
}
```

**设计亮点**：
- ✅ 使用 `tryLock` 避免死锁
- ✅ 记录 `locked` 状态，未持锁不调用 `unlock()`
- ✅ 检查 `isHeldByCurrentThread()` 防止误释放其他线程锁
- ✅ `InterruptedException` 恢复中断标志
- ✅ 使用公平锁（FairLock）避免饥饿

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **锁超时 10 秒可能不足** | 微信支付退款网络调用可能超过 10 秒，导致锁过期被其他线程获取 | 增加超时时间（30 秒）或启用看门狗 |
| 2 | **锁粒度不一致** | OrderController 仅用订单号，CommonPayFeignController 细化到订单号+渠道 | 统一锁粒度 |
| 3 | **无看门狗机制** | Redisson 默认看门狗 30 秒，但 `tryLock` 带参数时不启用看门狗 | 确认 Redisson 配置或使用 `lock()` |

#### 2.2.2 CommonPayFeignController 退款锁（优化版）

**文件**：`CommonPayFeignController.java:69-72`

```java
// 修改点：锁粒度由"订单号"细化为"订单号 + 支付渠道"，避免同一订单不同渠道（如微信/支付宝）退款互相阻塞
String key = TradingCacheConstant.REFUND_PAY + productOrderNo
        + (channel == null ? "" : ":" + channel);
RLock lock = redissonClient.getFairLock(key);
```

**设计亮点**：
- ✅ 锁粒度细化到订单号+支付渠道
- ✅ 避免跨渠道误串行
- ✅ channel 为空时回退兼容旧行为

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **OrderController 未同步优化** | 同一订单不同渠道退款仍会互相阻塞 | 同步细化锁粒度 |

---

## 三、数据库 CAS 乐观锁审计

### 3.1 CAS 使用位置

| 文件 | 方法 | 用途 | 评分 |
|---|---|---|---|
| `RetreatMapper.java:39` | `casFlowStatus` | 退住流程状态推进 | ⭐⭐⭐⭐⭐ |
| `RetreatMapper.java:56` | `casStatus` | 退住业务状态变更 | ⭐⭐⭐⭐⭐ |
| `CheckInServiceImpl.java:328` | 院长审批 | 入住流程 CAS 推进 | ⭐⭐⭐⭐⭐ |
| `CheckInServiceImpl.java:572` | 入住评估 | 入住流程 CAS 推进 | ⭐⭐⭐⭐⭐ |
| `CheckInServiceImpl.java:769` | 入住审批 | 入住流程 CAS 推进 | ⭐⭐⭐⭐⭐ |

### 3.2 RetreatMapper CAS 实现

**文件**：`RetreatMapper.java:27-58`

```java
/**
 * 修改点：CAS 方式推进退住流程状态。
 * 仅当数据库中当前流程状态等于 expectFlowStatus 时才更新，返回受影响行数。
 * 用于防止同一退住单被并发/重复提交审批（重复推进会造成重复清算、重复退款等资损）。
 */
@Update("update retreat set flow_status = #{flowStatus} "
        + "where id = #{id} and flow_status = #{expectFlowStatus}")
int casFlowStatus(@Param("id") long id,
                  @Param("expectFlowStatus") Integer expectFlowStatus,
                  @Param("flowStatus") Integer flowStatus);

/**
 * 修改点：CAS 方式变更退住单业务状态。
 * 仅当数据库中当前状态等于 expectStatus 时才更新，用于防止「算清费用」等终态操作被重复执行。
 */
@Update("update retreat set status = #{status} where id = #{id} and status = #{expectStatus}")
int casStatus(@Param("id") Long id,
              @Param("expectStatus") Integer expectStatus,
              @Param("status") Integer status);
```

**设计亮点**：
- ✅ SQL 级别 CAS，天然原子性
- ✅ 返回受影响行数，0 表示并发冲突
- ✅ 防止重复推进导致重复清算、重复退款
- ✅ 注释清晰说明设计意图

**使用示例**：

```java
// CheckInServiceImpl.java:769
int affected = checkInMapper.casFlowStatus(checkInId, expectFlowStatus, targetFlowStatus);
if (affected == 0) {
    log.warn("入住审批并发拦截：流程状态已变更。checkInId={}, expectFlowStatus={}, targetFlowStatus={}",
            checkInId, expectFlowStatus, targetFlowStatus);
    throw new BaseException("该入住单已被其他人处理，请刷新后重试");
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **CAS 失败仅抛异常** | 用户需手动重试 | 可考虑自动重试 1-2 次 |
| 2 | **无版本号字段** | 依赖业务状态字段做 CAS，语义不够清晰 | 可考虑添加 version 字段 |

---

## 四、SQL 原子操作审计

### 4.1 BalanceMapper.incrementPrepaid

**文件**：`BalanceMapper.xml:221-236`

```xml
<!-- 修改点：原子增减预交款余额，避免并发充值/扣减时的丢失更新（读-改-写非原子问题）。
     amount 为正充值、为负扣减；同时刷新 update_time。
     注意：where 条件仅按 elder_id，若 balance 表存在同一 elder_id 多条记录（save 查-插竞态下可能出现），
     不加 LIMIT 1 会导致一次更新影响多行、余额计算被放大。此处加 LIMIT 1 兜底，
     根本治理需在 balance.elder_id 上建唯一索引（DDL），使 save 的"查-插"转为 INSERT ... ON DUPLICATE KEY UPDATE。 -->
<!-- 修改点：原为纯 UPDATE，余额行不存在（首充）时影响 0 行导致首笔充值静默丢失。
     改为 INSERT ... ON DUPLICATE KEY UPDATE 原子 upsert（依赖 uk_elder_id 唯一索引）：
     首充自动插行（elder_id+prepaid_balance+create_time，create_time 为 NOT NULL 列必须显式提供），
     后续走原子累加，天然防并发丢失更新。 -->
<insert id="incrementPrepaid">
    insert into balance (elder_id, prepaid_balance, create_time, update_time)
    values (#{elderId,jdbcType=BIGINT}, #{amount,jdbcType=DECIMAL}, NOW(), NOW())
    on duplicate key update
    prepaid_balance = prepaid_balance + #{amount,jdbcType=DECIMAL},
    update_time     = NOW()
</insert>
```

**设计亮点**：
- ✅ `INSERT ... ON DUPLICATE KEY UPDATE` 原子 upsert
- ✅ 首充自动插行，后续原子累加
- ✅ 天然防并发丢失更新
- ✅ 依赖 `uk_elder_id` 唯一索引
- ✅ 注释清晰说明竞态问题与解决方案

**问题**：

| # |问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **依赖唯一索引已创建** | 若 DDL 未执行，upsert 失效 | 部署前验证索引存在 |
| 2 | **无返回值校验** | 调用方未检查影响行数 | 返回 boolean 表示成功/失败 |

### 4.2 BillServiceImpl 充值流程分析

**文件**：`BillServiceImpl.java:529-624`

```java
@Transactional
@Override
public void savePrepaidRechargeRecord(PrepaidRechargeRecordDto dto) {
    // 1. 插入充值记录
    prepaidRechargeRecordMapper.insert(prepaidRechargeRecord);
    
    // 2. 获取或创建余额记录
    Balance balance = getOrCreateBalance(prepaidRechargeRecord.getElderId());
    
    // 3. 充值前快照
    BigDecimal originalPrepaid = balance.getPrepaidBalance();
    balance.setPrepaidBalance(balance.getPrepaidBalance().add(...));
    
    // 4. 抵扣欠费账单（循环）
    arrearageBills.forEach(bill -> {
        // 读-改-写余额
        balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
    });
    
    // 5. 原子增量提交净变更
    BigDecimal delta = balance.getPrepaidBalance().subtract(originalPrepaid);
    if (delta.compareTo(BigDecimal.ZERO) != 0) {
        balanceService.incrementPrepaid(prepaidRechargeRecord.getElderId(), delta);
    }
}
```

**设计亮点**：
- ✅ 充值前快照，计算净变更量（delta）
- ✅ 原子增量提交，避免覆盖式写回
- ✅ 避免并发充值/扣减丢失更新

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **读-改-写过程非原子** | 并发充值同一老人时，两个线程都读到相同余额，各自计算 delta 后提交，可能丢失更新 | 使用分布式锁或 CAS |
| 2 | **事务内大量业务逻辑** | 充值+抵扣+交易记录插入在同一事务，事务时间长 | 拆分事务或异步处理 |
| 3 | **未指定 rollbackFor** | 默认只回滚 RuntimeException | 添加 `rollbackFor = Exception.class` |

---

## 五、唯一索引幂等兜底审计

### 5.1 唯一索引 + DuplicateKeyException 使用位置

| 文件 | 唯一索引 | 场景 | 评分 |
|---|---|---|---|
| `BalanceServiceImpl.java:65` | `balance.uk_elder_id` | 余额记录唯一 | ⭐⭐⭐⭐⭐ |
| `MemberServiceImpl.java:147` | `member.uk_open_id` | 会员 open_id 唯一 | ⭐⭐⭐⭐⭐ |
| `MemberElderServiceImpl.java:66` | `member_elder` 唯一索引 | 家人绑定唯一 | ⭐⭐⭐⭐⭐ |

### 5.2 BalanceServiceImpl 查-插竞态处理

**文件**：`BalanceServiceImpl.java:48-77`

```java
// 修改点：配合 balance.elder_id 唯一索引（uk_elder_id，见 docs/sql/balance_elder_id_unique_index.sql），
// 解决"查-插"非原子竞态导致的并发双记录与余额放大问题：
// 1) insertSelective 用 INSERT IGNORE 语义的 try-catch 兜底——并发首次充值时后者撞唯一索引被 Spring
//    转为 DuplicateKeyException，捕获后回退到按 elderId 重新 select 拿回已有记录 id，再更新，避免抛错中断业务。
// 2) 更新改用 updateByPrimaryKeySelective（仅更新非空字段），避免更新时把未传字段（如 deposit_amount）
//    覆盖成 null 而清掉押金，造成资损。
@Override
public void save(Balance balance) {
    if (balance == null) {
        return;
    }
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
                    // 极端情况下仍查不到（如唯一索引尚未创建），直接抛出让上层感知，避免静默丢数据
                    throw e;
                }
            }
        }
        balance.setId(exists.getId());
    }
    balanceMapper.updateByPrimaryKeySelective(balance);
}
```

**设计亮点**：
- ✅ 唯一索引 + DuplicateKeyException 兜底
- ✅ 查-插竞态后回退查询再更新
- ✅ 极端情况仍查不到时抛出异常，避免静默丢数据
- ✅ 使用 `updateByPrimaryKeySelective` 避免覆盖未传字段
- ✅ 注释清晰说明竞态问题与解决方案

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **查-插仍非原子** | 极端并发下仍可能重复查询 | 使用 `INSERT ... ON DUPLICATE KEY UPDATE` |
| 2 | **依赖唯一索引已创建** | 若 DDL 未执行，并发会创建重复记录 | 部署前验证索引存在 |

### 5.3 唯一索引 DDL 脚本

**文件**：`docs/sql/balance_elder_id_unique_index.sql`

```sql
-- 检查索引是否存在，不存在则创建
SELECT COUNT(*)
INTO @idx_exists
FROM INFORMATION_SCHEMA.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME   = 'balance'
  AND INDEX_NAME   = 'uk_elder_id';

SET @sql = IF(@idx_exists = 0,
    'ALTER TABLE balance ADD UNIQUE KEY uk_elder_id (elder_id);',
    'SELECT ''uk_elder_id already exists, skip'' AS msg;');

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
```

**设计亮点**：
- ✅ 幂等 DDL（存在则跳过）
- ✅ 自动检测索引是否存在

---

## 六、事务注解规范审计

### 6.1 事务注解使用统计

| 注解 | 使用次数 | 文件数 | 评分 |
|---|---|---|---|
| `@Transactional` | 30+ | 15+ | ⭐⭐⭐ |
| `@Transactional(rollbackFor = Exception.class)` | 15+ | 10+ | ⭐⭐⭐⭐⭐ |

### 6.2 事务注解问题

#### 6.2.1 未指定 rollbackFor

**问题文件**：

| 文件 | 方法 | 风险 |
|---|---|---|
| `BillServiceImpl.java:451` | `savePrepaidRechargeRecord` | 受检异常不回滚 |
| `BillServiceImpl.java:529` | `savePrepaidRechargeRecord` | 受检异常不回滚 |
| `CheckInServiceImpl.java:81` | 多个方法 | 受检异常不回滚 |
| `RoleServiceImpl.java:116,131` | 角色操作 | 受检异常不回滚 |
| `LeaveServiceImpl.java:274,333,373,417,450` | 请假操作 | 受检异常不回滚 |

**风险**：
- 默认 `@Transactional` 只回滚 `RuntimeException` 和 `Error`
- 受检异常（如 `SQLException`、`IOException`）不会触发回滚
- 可能导致数据不一致

**建议**：统一使用 `@Transactional(rollbackFor = Exception.class)`

#### 6.2.2 事务隔离级别未配置

**问题**：全项目未显式配置事务隔离级别，使用 MySQL 默认 `REPEATABLE_READ`。

| 隔离级别 | 脏读 | 不可重复读 | 幻读 | 适用场景 |
|---|---|---|---|---|
| `READ_UNCOMMITTED` | ✅ | ✅ | ❌ | 不推荐 |
| `READ_COMMITTED` | ❌ | ✅ | ❌ | Oracle 默认 |
| `REPEATABLE_READ` | ❌ | ❌ | ❌* | MySQL 默认 |
| `SERIALIZABLE` | ❌ | ❌ | ❌ | 高一致性 |

**MySQL InnoDB 默认 REPEATABLE_READ**：
- 通过 MVCC 避免不可重复读
- 通过 Gap Lock 避免大部分幻读
- 但高并发下仍可能出现幻读

**建议**：
- 余额操作：使用 `REPEATABLE_READ` + 乐观锁（当前实现）
- 退款操作：使用分布式锁（当前实现）
- 统计查询：可考虑 `READ_COMMITTED` 提升并发

#### 6.2.3 事务传播行为未配置

**问题**：全项目未显式配置事务传播行为，使用默认 `REQUIRED`。

| 传播行为 | 说明 | 适用场景 |
|---|---|---|
| `REQUIRED`（默认） | 有事务则加入，无则新建 | 大部分场景 |
| `REQUIRES_NEW` | 始终新建事务 | 独立子操作（如日志记录） |
| `NESTED` | 嵌套事务（保存点） | 部分回滚 |
| `SUPPORTS` | 有事务则加入，无则非事务 | 只读查询 |
| `NOT_SUPPORTED` | 非事务执行 | 非关键操作 |
| `MANDATORY` | 必须有事务 | 强制事务上下文 |
| `NEVER` | 必须无事务 | 非事务强制 |

**建议**：
- 日志记录使用 `REQUIRES_NEW`，避免主事务回滚导致日志丢失
- 统计查询使用 `SUPPORTS`，减少事务开销

---

## 七、并发场景安全审计

### 7.1 余额充值并发安全

**场景**：同一老人同时发起两笔充值

**当前实现**：
1. 线程 A 读取余额 100，充值 50，计算 delta = +50
2. 线程 B 读取余额 100，充值 30，计算 delta = +30
3. 线程 A 提交 `incrementPrepaid(elderId, +50)` → 余额 = 150
4. 线程 B 提交 `incrementPrepaid(elderId, +30)` → 余额 = 180 ✅

**结论**：✅ 安全（SQL 级别原子累加）

### 7.2 退款并发安全

**场景**：同一订单同时发起两次退款

**当前实现**：
1. 线程 A 获取分布式锁 `REFUND_PAY + orderId`
2. 线程 B 尝试获取锁，等待 10 秒后失败
3. 线程 A 执行退款，释放锁
4. 线程 B 抛出 `REFUND_FAIL` 异常

**结论**：✅ 安全（分布式锁互斥）

### 7.3 退住审批并发安全

**场景**：同一退住单同时被两人审批

**当前实现**：
1. 线程 A 执行 `casFlowStatus(id, 2, 3)` → 影响行数 1 ✅
2. 线程 B 执行 `casFlowStatus(id, 2, 3)` → 影响行数 0 ❌
3. 线程 B 抛出异常"该退住单已被其他人处理"

**结论**：✅ 安全（CAS 乐观锁）

### 7.4 余额记录创建并发安全

**场景**：首次充值时并发创建余额记录

**当前实现**：
1. 线程 A 查询余额（不存在）
2. 线程 B 查询余额（不存在）
3. 线程 A 执行 `insertSelective` → 成功
4. 线程 B 执行 `insertSelective` → 抛出 `DuplicateKeyException`
5. 线程 B 捕获异常，重新查询并更新

**结论**：✅ 安全（唯一索引 + DKE 兜底）

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 退款分布式锁超时 10 秒可能不足 | `TradingCacheConstant.java:10` | 微信支付退款超时导致锁过期 |
| ⚠️ P2 | 退款锁粒度不一致（OrderController 未细化到渠道） | `OrderController.java:127` | 跨渠道退款互相阻塞 |
| ⚠️ P2 | 充值事务未指定 rollbackFor | `BillServiceImpl.java:529` | 受检异常不回滚 |
| ⚠️ P2 | 充值读-改-写过程非原子 | `BillServiceImpl.java:538-622` | 极端并发下可能丢失更新 |
| ⚠️ P2 | 部分事务未指定 rollbackFor | `CheckInServiceImpl` / `RoleServiceImpl` / `LeaveServiceImpl` | 受检异常不回滚 |
| ⚠️ P2 | 事务隔离级别未显式配置 | 全局 | 依赖默认 REPEATABLE_READ |
| ⚠️ P2 | 事务传播行为未显式配置 | 全局 | 日志记录可能随主事务回滚 |
| ⚠️ P2 | 分布式锁无看门狗机制 | `OrderController` / `CustomOrderController` / `CommonPayFeignController` | 业务超时导致锁过期 |
| ⚠️ P2 | CAS 失败仅抛异常，无自动重试 | `RetreatMapper` / `CheckInServiceImpl` | 用户需手动重试 |
| ⚠️ P2 | 唯一索引依赖 DDL 已执行 | `BalanceServiceImpl` / `MemberServiceImpl` | 未执行时并发创建重复记录 |
| — | 分布式锁使用规范（tryLock + locked 状态） | 3 个退款 Controller | ✅ 避免死锁、误释放 |
| — | CAS 乐观锁设计完善 | RetreatMapper / CheckInServiceImpl | ✅ SQL 级别原子性 |
| — | SQL 原子 upsert（incrementPrepaid） | BalanceMapper | ✅ 防并发丢失更新 |
| — | 唯一索引 + DuplicateKeyException 兜底 | BalanceServiceImpl / MemberServiceImpl | ✅ 查-插竞态防护 |
| — | 充值前快照 + 原子增量提交 | BillServiceImpl:538-622 | ✅ 避免覆盖式写回 |

### 8.2 并发控制检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **分布式锁** | ⚠️ 部分 | 3 处使用，锁粒度不一致、超时可能不足 |
| **CAS 乐观锁** | ✅ 通过 | RetreatMapper / CheckInServiceImpl 完善 |
| **SQL 原子操作** | ✅ 通过 | incrementPrepaid 使用 upsert |
| **唯一索引幂等** | ✅ 通过 | 3 处使用 + DDL 脚本 |
| **事务注解规范** | ⚠️ 部分 | 部分未指定 rollbackFor |
| **事务隔离级别** | ⚠️ 部分 | 未显式配置 |
| **事务传播行为** | ⚠️ 部分 | 未显式配置 |
| **并发场景安全** | ✅ 通过 | 充值/退款/审批/创建均安全 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **验证唯一索引已创建**：`balance.uk_elder_id`、`member.uk_open_id`
- [ ] **增加退款锁超时时间**：10 秒 → 30 秒
- [ ] **统一退款锁粒度**：OrderController 细化到订单号+渠道

### 9.2 短期（1-2 周）

- [ ] **统一事务注解**：全部使用 `@Transactional(rollbackFor = Exception.class)`
- [ ] **充值操作添加分布式锁**：避免极端并发下读-改-写问题
- [ ] **CAS 失败自动重试**：重试 1-2 次后抛异常
- [ ] **日志记录使用 REQUIRES_NEW**：避免主事务回滚丢失日志

### 9.3 中期（1-2 月）

- [ ] **显式配置事务隔离级别**：余额操作 REPEATABLE_READ，统计查询 READ_COMMITTED
- [ ] **显式配置事务传播行为**：日志 REQUIRES_NEW，查询 SUPPORTS
- [ ] **分布式锁启用看门狗**：避免业务超时导致锁过期
- [ ] **添加并发测试**：模拟充值/退款/审批并发场景

### 9.4 长期（2-3 月）

- [ ] **引入 Seata 分布式事务**：跨服务事务一致性
- [ ] **引入消息队列**：充值/退款异步处理
- [ ] **引入 Sentinel 限流**：防止恶意并发请求

---

## 十、附录：最佳实践示例

### 10.1 正确的分布式锁使用

```java
public void refundTrading(TradingVo tradingVo) {
    Long productOrderNo = tradingVo.getProductOrderNo();
    String channel = tradingVo.getTradingChannel();
    String key = TradingCacheConstant.REFUND_PAY + productOrderNo
            + (channel == null ? "" : ":" + channel);
    RLock lock = redissonClient.getFairLock(key);
    boolean locked = false;
    try {
        // 等待 10 秒，锁持有 30 秒（看门狗自动续期）
        locked = lock.tryLock(10, 30, TimeUnit.SECONDS);
        if (!locked) {
            log.warn("退款获取分布式锁失败, productOrderNo={}", productOrderNo);
            throw new ProjectException(TradingEnum.REFUND_FAIL);
        }
        // 业务逻辑
        doRefund(tradingVo);
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        log.error("退款加锁被中断, productOrderNo={}", productOrderNo, e);
        throw new ProjectException(TradingEnum.REFUND_FAIL);
    } finally {
        if (locked && lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}
```

### 10.2 正确的 CAS 使用（带重试）

```java
public void approveRetreat(Long retreatId, Integer expectStatus, Integer targetStatus) {
    int maxRetries = 3;
    for (int i = 0; i < maxRetries; i++) {
        int affected = retreatMapper.casFlowStatus(retreatId, expectStatus, targetStatus);
        if (affected > 0) {
            return;  // 成功
        }
        // CAS 失败，刷新状态重试
        Retreat retreat = retreatMapper.selectByPrimaryKey(retreatId);
        if (retreat.getFlowStatus().equals(targetStatus)) {
            return;  // 已被其他线程更新到目标状态
        }
        expectStatus = retreat.getFlowStatus();
    }
    throw new BaseException("退住审批失败，请刷新后重试");
}
```

### 10.3 正确的事务注解

```java
@Service
public class BillServiceImpl implements BalanceService {

    // ✅ 正确：指定 rollbackFor
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void savePrepaidRechargeRecord(PrepaidRechargeRecordDto dto) {
        // 业务逻辑
    }

    // ✅ 正确：日志记录独立事务
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public void saveOperationLog(OperationLog log) {
        // 日志记录
    }

    // ✅ 正确：只读查询无事务开销
    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    @Override
    public BillVo getBill(Long id) {
        return billMapper.selectById(id);
    }
}
```

### 10.4 正确的余额原子操作

```java
// Mapper 层：SQL 级别原子 upsert
@Insert("insert into balance (elder_id, prepaid_balance, create_time, update_time) " +
        "values (#{elderId}, #{amount}, NOW(), NOW()) " +
        "on duplicate key update " +
        "prepaid_balance = prepaid_balance + #{amount}, " +
        "update_time = NOW()")
int incrementPrepaid(@Param("elderId") Long elderId, @Param("amount") BigDecimal amount);

// Service 层：直接调用，无需读-改-写
@Override
public void recharge(Long elderId, BigDecimal amount) {
    // 1. 插入充值记录
    insertRechargeRecord(elderId, amount);
    // 2. 原子增减余额
    int affected = balanceMapper.incrementPrepaid(elderId, amount);
    if (affected == 0) {
        throw new BaseException("余额更新失败");
    }
}
```

---

_本轮审查方式：分布式锁全量审计（3 个退款 Controller）+ CAS 乐观锁全量审计（RetreatMapper / CheckInServiceImpl）+ SQL 原子操作审计（BalanceMapper.incrementPrepaid）+ 唯一索引幂等审计（3 个 Service）+ 事务注解全量审计（30+ 处 @Transactional）+ 并发场景安全分析（充值/退款/审批/创建）。_
