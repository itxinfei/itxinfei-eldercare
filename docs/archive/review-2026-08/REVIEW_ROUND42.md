# 第四十二轮审查结果（会员管理与预交款充值系统深度审计）

> 本轮重点：会员注册登录流程、会员-老人绑定关系管理、预交款充值流程、余额变动记录、订单管理、退款记录、资金流水、IDOR归属校验机制。

---

## 一、会员管理模块审计

### 1.1 会员注册登录流程

**文件**：`MemberServiceImpl.java:64-175`

**业务逻辑**：

```
微信小程序登录
    ↓
获取 code → 调用微信API获取 openid
    ↓
根据 openid 查询会员（新会员返回 null）
    ↓
获取微信绑定的手机号（phoneCode → phone）
    ↓
手机号获取失败 → 拒绝登录（防止幽灵用户）
    ↓
新会员 → 保存会员信息（昵称 = 随机词组 + 手机号后4位）
    ↓
老会员 → 手机号变更时更新
    ↓
校验 memberId 非空 → 生成 JWT token
```

**关键代码**：

```java
// 手机号获取失败必须拒绝登录
if (StrUtil.isBlank(phone)) {
    throw new BaseException("微信手机号获取失败，请重试");
}

// 并发注册：唯一索引 + DuplicateKeyException 兜底
if (member.getId() == null) {
    member.setPhone(phone);
    try {
        save(member);
    } catch (DuplicateKeyException e) {
        Member exists = getByOpenid(openId);
        if (ObjectUtil.isEmpty(exists)) {
            throw e;
        }
        member = exists;
    }
}

// 登录前强制校验 memberId 已就绪
if (member.getId() == null) {
    throw new BaseException("登录失败，用户身份创建异常");
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **昵称随机生成可能重复** | 多个用户可能拥有相同昵称 | 添加唯一索引或后缀 |
| 2 | **手机号变更无审计日志** | 手机号变更无法追溯 | 记录手机号变更日志 |
| 3 | **并发注册唯一索引依赖** | 唯一索引未创建时并发注册会失败 | 确认唯一索引已创建 |

### 1.2 会员-老人绑定关系

**文件**：`MemberElderServiceImpl.java:30-191`

**业务逻辑**：

```
绑定家人
    ↓
根据身份证+姓名查询老人
    ↓
校验老人存在且状态为在院（status=1）
    ↓
校验是否已绑定（显式查询判重）
    ↓
插入绑定关系（唯一索引兜底）
```

**关键代码**：

```java
// 用显式查询判重，替代原来的 catch(Exception) 判重
List<MemberElder> bound = memberElderMapper.listByMemberId(currentUserId);
boolean duplicated = bound != null && bound.stream()
        .anyMatch(v -> elder.getId().equals(v.getElderId()));
if (duplicated) {
    throw new BaseException("已绑定过此家人");
}

// 更新时禁止更改 elderId
memberElder1.setElderId(exist.getElderId());

// 强制以当前登录会员为查询维度，忽略前端传入的 memberId
PageHelper.startPage(pageNum, pageSize);
Page<List<MemberElder>> page = memberElderMapper.listByCondition(currentUserId, elderId);
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **绑定家人无数量限制** | 恶意用户可绑定大量老人 | 添加绑定数量限制 |
| 2 | **解绑家人无审计日志** | 解绑操作无法追溯 | 记录解绑日志 |

---

## 二、预交款与充值管理审计

### 2.1 余额表结构

**文件**：`Balance.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| elderId | Long | 老人ID（唯一索引 uk_elder_id） |
| depositAmount | BigDecimal | 押金金额 |
| prepaidBalance | BigDecimal | 预交款余额 |
| arrearsAmount | BigDecimal | 欠费金额 |
| status | Integer | 状态 |
| remark | String | 备注 |

### 2.2 余额保存（并发安全）

**文件**：`BalanceServiceImpl.java:54-77`

**业务逻辑**：

```
余额保存
    ↓
id 为空？
    ↓ 是
按 elderId 查询是否存在
    ↓ 不存在
尝试 insertSelective
    ↓ 失败（DuplicateKeyException）
回退到查询已有记录，再更新
    ↓ 存在
updateByPrimaryKeySelective（仅更新非空字段）
```

**关键代码**：

```java
// 配合 balance.elder_id 唯一索引，解决"查-插"非原子竞态
@Override
public void save(Balance balance) {
    if (balance.getId() == null) {
        Balance exists = balanceMapper.selectByElderId(balance.getElderId());
        if (ObjectUtil.isEmpty(exists)) {
            try {
                balanceMapper.insertSelective(balance);
                return;
            } catch (DuplicateKeyException e) {
                // 并发场景下其他线程已先插入，回退到查询已有记录再更新
                exists = balanceMapper.selectByElderId(balance.getElderId());
                if (ObjectUtil.isEmpty(exists)) {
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
- ✅ 使用"查询-插入-捕获异常-更新"模式处理并发插入
- ✅ 更新使用 `updateByPrimaryKeySelective`（仅更新非空字段），避免覆盖押金
- ✅ 唯一索引兜底并发重复插入

### 2.3 原子增量操作

**文件**：`BalanceServiceImpl.java:137-140`

```java
// 原子增减预交款余额，避免并发充值/扣减时的丢失更新
// 直接走 SQL 级别 prepaid_balance = prepaid_balance + amount
@Override
public void incrementPrepaid(Long elderId, BigDecimal amount) {
    balanceMapper.incrementPrepaid(elderId, amount);
}
```

**SQL 实现**：
```sql
UPDATE balance 
SET prepaid_balance = prepaid_balance + #{amount}
WHERE elder_id = #{elderId}
```

**设计亮点**：
- ✅ 使用 SQL 级别原子操作，避免先读再写的并发问题
- ✅ 无需分布式锁或乐观锁

### 2.4 余额关闭（退住清算）

**文件**：`BalanceServiceImpl.java:106-129`

**业务逻辑**：

```
关闭余额账户
    ↓
查询余额记录
    ↓
余额不存在？→ 直接关闭账单，避免 NPE
    ↓ 存在
扣除金额 ≤ 预交款余额？
    ↓ 是
预交款清零 → 删除余额记录 → 关闭所有账单
    ↓ 否
抛出异常：关闭余额账户失败
```

**关键代码**：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void close(Long elderId, BigDecimal deductions) throws BaseException {
    Balance balance = balanceMapper.selectByElderId(elderId);
    if (ObjectUtil.isEmpty(deductions)) {
        deductions = new BigDecimal(0);
    }
    // 余额账户不存在时直接关账单，避免 NPE 导致退住清算中断
    if (ObjectUtil.isEmpty(balance)) {
        billMapper.close(elderId);
        return;
    }
    BigDecimal prepaid = ObjectUtil.isEmpty(balance.getPrepaidBalance())
            ? BigDecimal.ZERO : balance.getPrepaidBalance();
    if (deductions.compareTo(prepaid) <= 0) {
        balance.setPrepaidBalance(new BigDecimal(0));
        balanceMapper.deleteByPrimaryKey(balance.getId());
        billMapper.close(elderId);
        return;
    }
    throw new BaseException("关闭余额账户失败");
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **余额关闭无乐观锁** | 并发关闭可能导致重复扣款 | 添加乐观锁或分布式锁 |
| 2 | **余额记录物理删除** | 删除后无法追溯历史余额 | 改为逻辑删除 |

---

## 三、订单管理审计

### 3.1 订单状态机

**状态定义**（OrderStatus）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 1 | PENDING_PAY | 待付款 |
| 2 | PAY | 已付款 |
| 3 | DONE | 已完成 |
| 4 | CLOSE | 已关闭 |

### 3.2 创建订单

**文件**：`OrderServiceImpl.java:95-148`

**业务逻辑**：

```
创建订单
    ↓
校验「当前登录会员是否是该老人的家属」（IDOR 防护）
    ↓
校验老人存在且不在退住中/已退住
    ↓
插入订单（状态=待付款）
    ↓
调用微信支付统一下单 API
    ↓
更新订单交易单号
    ↓
创建费用账单
```

**关键代码**：

```java
// 下单前校验「当前登录会员是否是该老人的家属」，防止 IDOR 越权给任意老人下单
elderOwnershipGuard.assertOwns(orderDto.getElderId());

// 校验老人状态
ElderVo elderVo = elderService.selectByPrimaryKey(orderDto.getElderId());
if (elderVo.getStatus() == 3) {
    throw new BaseException("退住中，不可下单");
}
if (elderVo.getStatus() == 5) {
    throw new BaseException("已退住，不可下单");
}
```

### 3.3 取消订单

**文件**：`OrderServiceImpl.java:160-191`

**业务逻辑**：

```
取消订单
    ↓
校验订单存在
    ↓
校验「当前登录会员是否是该订单的创建者」（IDOR 防护）
    ↓
校验订单状态（已关闭则拒绝）
    ↓
更新订单状态=已关闭
    ↓
关闭账单
    ↓
关闭交易单（微信）
```

**关键代码**：

```java
// 取消订单前校验归属，防止越权操作他人订单（IDOR）
assertOwnedByCurrentMember(order1);

// 关闭微信交易单
TradingVo tradingVo = new TradingVo();
tradingVo.setProductOrderNo(order1.getId());
tradingVo.setTradingOrderNo(order1.getTradingOrderNo());
wechatWapPayHandler.closeTrading(tradingVo);
```

### 3.4 IDOR 归属校验机制

**文件**：`ElderOwnershipGuard.java`

**核心方法**：

```java
// 获取当前登录会员已绑定的全部老人 id
public List<Long> currentOwnedElderIds() {
    Long memberId = currentMemberId();
    List<MemberElder> list = memberElderMapper.listByMemberId(memberId);
    return list.stream()
            .map(MemberElder::getElderId)
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
}

// 判定当前登录会员是否绑定了指定老人
public boolean owns(Long elderId) {
    return currentOwnedElderIds().contains(elderId);
}

// 断言当前登录会员拥有该老人的数据访问权
public void assertOwns(Long elderId) {
    if (!owns(elderId)) {
        log.warn("拦截越权访问老人数据：memberId={}, 请求 elderId={}", currentMemberId(), elderId);
        throw new BaseException("无权查看该老人的信息");
    }
}

// 归一化 elderId（前端传了校验归属，未传返回绑定列表）
public List<Long> resolveAccessibleElderIds(Long elderId) {
    List<Long> owned = currentOwnedElderIds();
    if (elderId == null) {
        return owned;
    }
    if (!owned.contains(elderId)) {
        throw new BaseException("无权查看该老人的信息");
    }
    return Collections.singletonList(elderId);
}
```

**设计亮点**：
- ✅ 单一可信入口（ElderOwnershipGuard）统一校验归属
- ✅ 各 C 端接口在使用 elderId 之前必须调用
- ✅ 日志记录越权访问尝试

---

## 四、退款记录管理审计

### 4.1 退款记录表结构

**文件**：`RefundRecord.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| tradingOrderNo | Long | 交易订单号 |
| productOrderNo | Long | 业务订单号 |
| refundNo | Long | 退款订单号 |
| tradingChannel | String | 退款渠道（支付宝、微信、现金） |
| refundStatus | Integer | 退款状态 |
| refundCode | String | 返回编码 |
| refundMsg | String | 返回信息 |
| memo | String | 备注 |
| refundAmount | BigDecimal | 退款金额 |
| total | BigDecimal | 原订单金额 |
| dataState | String | 数据状态 |
| createType | Integer | 创建类型 |

### 4.2 退款状态定义

**状态定义**（RefundStatusEnum）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 1 | SENDING | 退款中 |
| 2 | SUCCESS | 退款成功 |
| 3 | FAIL | 退款失败 |

### 4.3 退款记录查询

**文件**：`RefundRecordMapper.java`

```java
// 根据退款编号查询记录
RefundRecordVo selectByRefundNo(@Param("refundNo")Long refundNo);

// 根据交易订单号查询记录列表
List<RefundRecord> selectListByTradingOrderNo(@Param("tradingOrderNo")Long tradingOrderNo);

// 根据商品订单号查询记录列表
List<RefundRecord> selectListByProductOrderNo(@Param("productOrderNo")Long productOrderNo);

// 根据退款状态查询记录列表
List<RefundRecord> selectListByRefundStatus(@Param("refundStatus")Integer refundStatus, @Param("count")Integer count);
```

---

## 五、交易单管理审计

### 5.1 交易单表结构

**文件**：`Trading.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| openId | String | 微信 openId |
| productOrderNo | Long | 业务订单号 |
| tradingOrderNo | Long | 交易订单号 |
| tradingChannel | String | 支付渠道（支付宝、微信、现金、免单挂账） |
| tradingType | String | 交易类型（1账单，2订单） |
| tradingState | Integer | 交易状态 |
| tradingAmount | BigDecimal | 交易金额 |
| refund | BigDecimal | 退款金额 |
| isRefund | String | 是否有退款（YES/NO） |
| resultCode | String | 第三方交易返回编码 |
| resultMsg | String | 第三方交易返回信息 |
| placeOrderCode | String | 统一下单返回编码 |
| placeOrderMsg | String | 统一下单返回信息 |
| enterpriseId | Long | 商户号 |
| memo | String | 备注 |

### 5.2 交易状态定义

**状态定义**（TradingStateEnum）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 1 | DFK | 待付款 |
| 2 | FKZ | 付款中 |
| 3 | QXDD | 取消订单 |
| 4 | YJS | 已结算 |
| 5 | MD | 免单 |
| 6 | GZ | 挂账 |

---

## 六、资金流水审计

### 6.1 资金流水表结构

**文件**：`FundFlow.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| balanceType | Integer | 余额类型 |
| fundDirection | Integer | 资金流向 |
| relatedBillNo | String | 相关单据号 |
| flowReason | String | 流水原因 |
| amount | BigDecimal | 金额 |
| elderId | Long | 老人ID |
| elderName | String | 老人姓名 |
| bedNo | String | 床位号 |

### 6.2 资金流水场景

| 场景 | 资金流向 | 余额类型 | 说明 |
|---|---|---|---|
| 预交款充值 | 收入 | 预交款 | 老人预交款增加 |
| 月度账单生成 | 支出 | 预交款 | 预交款抵扣账单 |
| 退住清算-押金转预交款 | 内部转账 | 押金→预交款 | 押金转为预交款 |
| 退住清算-应退转预交款 | 收入 | 预交款 | 应退金额转为预交款 |
| 退住清算-预交款抵扣欠费 | 支出 | 预交款 | 预交款抵扣欠费 |
| 退款 | 支出 | 预交款 | 预交款退款 |

---

## 七、IDOR 归属校验机制审计

### 7.1 归属校验覆盖范围

| 模块 | 接口 | 校验方式 | 状态 |
|---|---|---|---|
| 订单 | createOrder | elderOwnershipGuard.assertOwns | ✅ 已覆盖 |
| 订单 | cancelOrder | assertOwnedByCurrentMember | ✅ 已覆盖 |
| 订单 | doOrder | assertOwnedByCurrentMember | ✅ 已覆盖 |
| 订单 | getOrderById | assertOwnedByCurrentMember | ✅ 已覆盖 |
| 会员-老人 | add | 身份证+姓名查询 | ✅ 已覆盖 |
| 会员-老人 | update | 校验 memberId | ✅ 已覆盖 |
| 会员-老人 | deleteById | assertOwnedByCurrentMember | ✅ 已覆盖 |
| 会员-老人 | getById | 校验 memberId | ✅ 已覆盖 |
| 会员-老人 | listByPage | 强制 currentUserId | ✅ 已覆盖 |
| 账单 | 按老人查询 | elderOwnershipGuard.assertOwns | ✅ 已覆盖 |
| 健康数据 | 按老人查询 | elderOwnershipGuard.assertOwns | ✅ 已覆盖 |
| 护理记录 | 按老人查询 | elderOwnershipGuard.assertOwns | ✅ 已覆盖 |

### 7.2 归属校验缺失风险（已修复）

| # | 风险 | 影响 | 修复状态 |
|---|---|---|---|
| 1 | 订单创建不校验老人归属 | 越权给任意老人下单 | ✅ 已修复 |
| 2 | 订单操作不校验创建者 | 越权操作他人订单 | ✅ 已修复 |
| 3 | 会员-老人关系可越权查看 | 隐私泄露 | ✅ 已修复 |
| 4 | 会员-老人关系可越权删除 | 数据篡改 | ✅ 已修复 |
| 5 | elderId 可传任意值 | 越权查看他人数据 | ✅ 已修复 |

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 余额关闭无乐观锁，并发关闭可能导致重复扣款 | `BalanceServiceImpl.java:106` | 资金损失 |
| ⚠️ P2 | 余额记录物理删除，删除后无法追溯历史余额 | `BalanceServiceImpl.java:123` | 审计困难 |
| ⚠️ P2 | 绑定家人无数量限制，恶意用户可绑定大量老人 | `MemberElderServiceImpl.java:43` | 数据滥用 |
| ⚠️ P2 | 解绑家人无审计日志，解绑操作无法追溯 | `MemberElderServiceImpl.java:102` | 审计困难 |
| ⚠️ P2 | 会员昵称随机生成可能重复 | `MemberServiceImpl.java:69` | 用户体验差 |
| ⚠️ P2 | 手机号变更无审计日志，手机号变更无法追溯 | `MemberServiceImpl.java:155` | 审计困难 |
| — | 会员登录手机号获取失败拒绝登录 | `MemberServiceImpl.java:127` | ✅ 安全 |
| ✅ 通过 | 并发注册唯一索引 + DuplicateKeyException 兜底 | `MemberServiceImpl.java:143-153` | ✅ 并发安全 |
| ✅ 通过 | 余额保存"查询-插入-捕获异常-更新"模式 | `BalanceServiceImpl.java:54-77` | ✅ 并发安全 |
| ✅ 通过 | 原子增量操作（SQL 级别） | `BalanceServiceImpl.java:137-140` | ✅ 并发安全 |
| ✅ 通过 | 订单操作全部添加 IDOR 归属校验 | `OrderServiceImpl.java` | ✅ IDOR 防护 |
| ✅ 通过 | 会员-老人关系更新禁止更改 elderId | `MemberElderServiceImpl.java:93` | ✅ IDOR 防护 |
| ✅ 通过 | ElderOwnershipGuard 单一可信入口 | `ElderOwnershipGuard.java` | ✅ IDOR 防护 |

### 8.2 会员与预交款检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **会员注册登录** | ✅ 通过 | 手机号获取失败拒绝登录，并发注册安全 |
| **会员-老人绑定** | ✅ 通过 | 唯一索引兜底，禁止更改 elderId |
| **余额保存** | ✅ 通过 | "查询-插入-捕获异常-更新"模式 |
| **原子增量** | ✅ 通过 | SQL 级别原子操作 |
| **余额关闭** | ⚠️ 部分 | 无乐观锁，并发关闭有风险 |
| **订单管理** | ✅ 通过 | IDOR 归属校验完善 |
| **退款记录** | ✅ 通过 | 表结构完整，查询接口完善 |
| **交易单管理** | ✅ 通过 | 表结构完整，状态定义清晰 |
| **资金流水** | ✅ 通过 | 表结构完整，覆盖主要场景 |
| **IDOR 归属校验** | ✅ 通过 | 单一可信入口，覆盖所有 C 端接口 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **余额关闭添加乐观锁**：使用 CAS 或分布式锁防止并发关闭
- [ ] **余额记录改为逻辑删除**：保留历史余额记录，便于审计

### 9.2 短期（1-2 周）

- [ ] **绑定家人添加数量限制**：每个会员最多绑定 5-10 个老人
- [ ] **解绑家人添加审计日志**：记录解绑操作
- [ ] **手机号变更添加审计日志**：记录手机号变更历史

### 9.3 中期（1-2 月）

- [ ] **会员昵称唯一性保障**：添加唯一索引或后缀
- [ ] **资金流水添加索引**：按 elderId、relatedBillNo 添加索引
- [ ] **退款记录添加唯一索引**：按 tradingOrderNo + refundNo 添加唯一索引

### 9.4 长期（2-3 月）

- [ ] **引入资金对账系统**：定时对账余额、账单、交易单
- [ ] **引入风控系统**：监控异常充值、退款行为
- [ ] **引入审计日志系统**：统一记录所有资金变动操作

---

## 十、附录：核心业务实体关系

### 10.1 会员-老人-余额关系

```
Member (会员)
  ├── 1:N MemberElder (会员-老人绑定)
  │       └── 1:1 Elder (老人)
  │               └── 1:1 Balance (余额)
  │                       ├── depositAmount (押金)
  │                       ├── prepaidBalance (预交款)
  │                       └── arrearsAmount (欠费)
  └── 1:N Order (订单)
          ├── 1:1 Trading (交易单)
          └── 1:1 Bill (账单)
                  └── 1:N RefundRecord (退款记录)
```

### 10.2 预交款资金流向

```
充值 → 预交款余额增加
    ↓
月度账单生成 → 预交款余额减少 → 账单状态=已支付
    ↓
退住清算 → 押金转预交款 → 预交款余额增加
    ↓
退住清算 → 应退转预交款 → 预交款余额增加
    ↓
退住清算 → 预交款抵扣欠费 → 预交款余额减少
    ↓
退款 → 预交款余额减少 → 退款记录生成
```

---

_本轮审查方式：会员注册登录流程审计（并发注册、手机号获取、幽灵用户防护）+ 会员-老人绑定关系审计（唯一索引、IDOR防护、elderId禁止更改）+ 预交款充值管理审计（余额保存并发安全、原子增量、余额关闭）+ 订单管理审计（IDOR归属校验、状态机）+ 退款记录管理审计（表结构、查询接口）+ 交易单管理审计（表结构、状态定义）+ 资金流水审计（表结构、场景覆盖）+ IDOR归属校验机制审计（覆盖范围、缺失风险）。_
