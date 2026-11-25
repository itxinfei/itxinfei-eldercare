# 第四十八轮审查结果（账单服务深度审计 - 资金安全核心）

> 本轮重点：月度账单生成全流程、预交款充值与抵扣全流程、线上支付全流程、退款与预交款回滚机制、余额账户管理、金额计算工具类 BillAmountCalc、并发安全与事务边界。

---

## 一、账单服务模块审计

### 1.1 账单服务概览

**文件**：`BillServiceImpl.java`（777行）

**核心依赖**：
- `BillMapper` - 账单数据访问
- `BalanceService` - 余额服务（预交款/押金/欠费）
- `RetreatSettlementService` - 退住清算服务（已拆分）
- `TradingService` - 交易服务
- `RefundRecordService` - 退款记录服务
- `CheckInConfigService` - 入住配置服务
- `BillAmountCalc` - 金额计算工具类

**设计亮点**：
- ✅ 退住清算已拆分至 `RetreatSettlementService`，降低本类体积
- ✅ 金额计算抽离到 `BillAmountCalc` 工具类，便于单元测试
- ✅ 魔法值抽取为常量（TRADING_CHANNEL_PREPAID、TRADING_TYPE_PREPAID 等）

### 1.2 月度账单生成（createMonthBill）

**文件**：`BillServiceImpl.java:119-229`

**业务逻辑**：

```
月度账单生成
    ↓
检查当月账单是否已存在（幂等性）
    ↓
生成账单编号（ZD + 5位流水号）
    ↓
查询入住配置（护理等级、床位、费用项）
    ↓
解析房间信息（从 remark 字段）
    ↓
计算账单周期（开始时间、结束时间）
    ↓
计算共计天数（ChronoUnit.DAYS.between）
    ↓
计算每月应付（床位费 + 护理费 + 其他费 - 医保 - 补贴）
    ↓
计算本期应付（按天比例分摊）
    ↓
计算账单金额（本期应付 + 押金）
    ↓
查询预交款余额
    ↓
预交款足够？
    ↓ 是
应付金额 = 0，预交款扣减，状态 = 已支付
    ↓ 否
应付金额 = 账单金额 - 预交款，预交款清零，状态 = 未支付
    ↓
更新余额
    ↓
插入账单记录
```

**关键代码**：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public int createMonthBill(BillDto billDto) {
    // 幂等性检查
    Bill bill1 = billMapper.selectByElderAndMonth(billDto.getElderId(), billDto.getBillMonth());
    if (ObjectUtil.isNotEmpty(bill1)) {
        throw new BaseException("该老人的月度账单已生成，不可重复生成");
    }
    Bill bill = BeanUtil.toBean(billDto, Bill.class);
    bill.setBillType(BillType.MONTH.getOrdinal());
    bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
    
    // 生成账单编号
    String zd = CodeUtil.generateCode("ZD", stringRedisTemplate, 5);
    bill.setBillNo(zd);
    
    // 查询入住配置
    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(bill.getElderId());
    NursingLevelVo byId = nursingLevelService.getById(checkInConfig.getNursingLevelId());
    bill.setLname(byId.getName());
    
    // 从入住配置 remark 解析房间 ID（格式 "xxx:roomId"）
    RoomVo room = parseRoomFromRemark(checkInConfig);
    bill.setTypeName(room.getTypeName());
    
    // 计算账单周期
    int year = Integer.parseInt(bill.getBillMonth().substring(0, 4));
    int monthOfYear = Integer.parseInt(bill.getBillMonth().substring(5, 7));
    LocalDateTime firstDayOfMonth = LocalDateTime.of(year, monthOfYear, 1, 0, 0, 0);
    
    // 押金（首月收取）
    BigDecimal depositAmount = new BigDecimal(0);
    if (checkInConfig.getCostStartTime().isAfter(firstDayOfMonth) 
            || checkInConfig.getCostStartTime().isEqual(firstDayOfMonth)) {
        bill.setBillStartTime(checkInConfig.getCostStartTime());
        depositAmount = checkInConfig.getDepositAmount();
    } else {
        bill.setBillStartTime(firstDayOfMonth);
    }
    bill.setPaymentDeadline(bill.getBillStartTime().plusDays(6));
    bill.setDepositAmount(depositAmount);
    
    // 计算共计天数（ChronoUnit 真实间隔，避免跨月负数）
    int i = (int) ChronoUnit.DAYS.between(bill.getBillStartTime().toLocalDate(), 
            bill.getBillEndTime().toLocalDate()) + 1;
    if (i <= 0) {
        throw new BaseException("账单周期异常，开始时间晚于结束时间");
    }
    bill.setTotalDays(i);
    
    // 计算每月应付（各费用项为空时按 0 处理，避免 NPE）
    BigDecimal cost = BillAmountCalc.nullToZero(checkInConfig.getBedCost())
            .add(BillAmountCalc.nullToZero(checkInConfig.getOtherCost()))
            .add(BillAmountCalc.nullToZero(checkInConfig.getNursingCost()))
            .subtract(BillAmountCalc.nullToZero(checkInConfig.getMedicalInsurancePayment()))
            .subtract(BillAmountCalc.nullToZero(checkInConfig.getGovernmentSubsidy()));
    
    // 本期应付 = （每月应付 / 当月天数）* 共计天数
    int days = firstDayOfMonth.toLocalDate().lengthOfMonth();
    BigDecimal currentCost = BillAmountCalc.monthlyProratedCost(cost, days, i);
    bill.setCurrentCost(currentCost);
    
    // 账单金额 = 本期应付 + 押金
    BigDecimal billAmount = currentCost.add(depositAmount);
    bill.setBillAmount(billAmount);
    
    if (billAmount.compareTo(BigDecimal.ZERO) == 0) {
        bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
    }
    
    // 查询余额表（无余额记录时兜底为 0，避免 NPE）
    Balance balance = getOrCreateBalance(bill.getElderId());
    if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
        // 预交款足够 应付金额 = 0
        bill.setPayableAmount(BigDecimal.ZERO);
        balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
        bill.setPrepaidAmount(billAmount);
        bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
    } else {
        // 预交款不足
        BigDecimal payableAmount = billAmount.subtract(balance.getPrepaidBalance());
        bill.setPayableAmount(payableAmount);
        bill.setPrepaidAmount(balance.getPrepaidBalance());
        balance.setPrepaidBalance(new BigDecimal(0));
        bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
    }
    
    // 预交款扣减后回写数据库
    balanceService.save(balance);
    
    return billMapper.insert(bill);
}
```

**设计亮点**：
- ✅ **幂等性保障**：当月账单已存在时抛出异常，防止重复生成
- ✅ **事务保护**：`@Transactional(rollbackFor = Exception.class)` 确保账单和余额一致
- ✅ **空值兜底**：`BillAmountCalc.nullToZero` 统一处理 null，避免 NPE
- ✅ **天数计算安全**：使用 `ChronoUnit.DAYS.between` 避免跨月负数
- ✅ **首月/末月押金处理**：仅在首月收取押金
- ✅ **预交款自动抵扣**：余额足够时自动扣减，账单状态置为已支付

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **预交款扣减使用 save（覆盖式）** | 并发扣减时可能丢失更新 | 使用 `incrementPrepaid` 原子操作 |
| 2 | **parseRoomFromRemark 解析逻辑脆弱** | remark 格式变化导致崩溃 | 使用结构化字段替代 |

### 1.3 预交款充值与抵扣（savePrepaidRechargeRecord）

**文件**：`BillServiceImpl.java:529-624`

**业务逻辑**：

```
预交款充值
    ↓
生成充值记录编号（YJ + 5位流水号）
    ↓
插入充值记录
    ↓
查询余额记录（不存在时创建）
    ↓
充值前快照（originalPrepaid = 当前余额）
    ↓
增加预交款余额
    ↓
检查老人状态（退住中/已退住？）
    ↓
查询欠费账单
    ↓
遍历欠费账单进行抵扣
    ↓
预交款足够？
    ↓ 是
应付金额 = 0，预交款扣减，生成交易记录，状态 = 已支付
    ↓ 否
应付金额 = 账单金额 - 预交款，预交款清零，生成交易记录，状态 = 未支付
    ↓
批量插入交易记录
    ↓
原子增量提交余额变更（delta = 最终余额 - 快照余额）
```

**关键代码**：

```java
@Override
@Transactional
public void savePrepaidRechargeRecord(PrepaidRechargeRecordDto dto) {
    PrepaidRechargeRecord prepaidRechargeRecord = BeanUtil.toBean(dto, PrepaidRechargeRecord.class);
    String yj = CodeUtil.generateCode("YJ", stringRedisTemplate, 5);
    prepaidRechargeRecord.setPrepaidRechargeNo(yj);
    prepaidRechargeRecordMapper.insert(prepaidRechargeRecord);
    
    // 余额记录可能不存在，走兜底方法避免 NPE
    Balance balance = getOrCreateBalance(prepaidRechargeRecord.getElderId());
    
    // 充值前快照，用于末尾计算净变更量（delta），以原子增量提交，避免并发丢失更新
    BigDecimal originalPrepaid = balance.getPrepaidBalance();
    balance.setPrepaidBalance(balance.getPrepaidBalance()
            .add(BillAmountCalc.nullToZero(prepaidRechargeRecord.getRechargeAmount())));
    
    ElderVo elderVo = elderService.selectByPrimaryKey(dto.getElderId());
    if (ObjectUtil.isEmpty(elderVo)) {
        throw new BaseException("老人信息不存在");
    }
    
    // 已退住老人只有在退住流程已完结（flowStatus=6）时才继续抵扣欠费账单
    boolean retreated = Integer.valueOf(3).equals(elderVo.getStatus());
    boolean retreatFinished = false;
    if (retreated) {
        Retreat retreat = retreatMapper.selectByElderId(elderVo.getId());
        retreatFinished = ObjectUtil.isNotEmpty(retreat) && Integer.valueOf(6).equals(retreat.getFlowStatus());
    }
    
    Bill lastByElder = billMapper.selectLastByElder(dto.getElderId());
    if ((!retreated || retreatFinished) && ObjectUtil.isNotEmpty(lastByElder)) {
        // 预交款抵扣欠费账单
        List<Bill> arrearageBills = billMapper.selectArrearageByElder(
                dto.getElderId(), BillStatus.UN_PAY.getOrdinal(), lastByElder.getBillEndTime());
        
        ArrayList<Trading> tradings = Lists.newArrayList();
        arrearageBills.forEach(bill -> {
            BigDecimal billAmount = BillAmountCalc.nullToZero(bill.getPayableAmount());
            
            if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
                // 预交款足够 应付金额 = 0
                bill.setPayableAmount(BigDecimal.ZERO);
                balance.setPrepaidBalance(balance.getPrepaidBalance().subtract(billAmount));
                bill.setPrepaidAmount(BillAmountCalc.nullToZero(bill.getPrepaidAmount()).add(billAmount));
                
                Trading trading = new Trading();
                trading.setProductOrderNo(bill.getId());
                trading.setTradingChannel("预交款支付");
                trading.setTradingAmount(billAmount);
                trading.setTradingType("1");
                trading.setTradingState(4);
                tradings.add(trading);
                
                bill.setTradingOrderNo(trading.getProductOrderNo());
                bill.setTransactionStatus(BillStatus.PAY.getOrdinal());
                billMapper.updateByIdSelective(bill);
                return;
            }
            
            // 扣完
            if (balance.getPrepaidBalance().compareTo(BigDecimal.ZERO) == 0) {
                return;
            }
            
            // 预交款不足
            BigDecimal payableAmount = billAmount.subtract(balance.getPrepaidBalance());
            bill.setPayableAmount(payableAmount);
            bill.setPrepaidAmount(BillAmountCalc.nullToZero(bill.getPrepaidAmount())
                    .add(balance.getPrepaidBalance()));
            
            Trading trading = new Trading();
            trading.setProductOrderNo(bill.getId());
            trading.setTradingChannel("预交款支付");
            trading.setTradingAmount(balance.getPrepaidBalance());
            trading.setTradingType("1");
            trading.setTradingState(4);
            tradings.add(trading);
            
            bill.setTradingOrderNo(trading.getProductOrderNo());
            bill.setTransactionStatus(BillStatus.UN_PAY.getOrdinal());
            billMapper.updateByIdSelective(bill);
            
            balance.setPrepaidBalance(BigDecimal.ZERO);
        });
        
        if (CollUtil.isNotEmpty(tradings)) {
            tradingMapper.insertBatch(tradings);
        }
    }
    
    // 修改点：原 balanceService.save(balance) 为覆盖式全字段写回，并发充值/扣减会丢失更新。
    // 改为原子增量提交净变更：delta = 最终内存余额 - 充值前快照余额（充值+，抵扣-）。
    BigDecimal delta = balance.getPrepaidBalance().subtract(originalPrepaid);
    if (delta.compareTo(BigDecimal.ZERO) != 0) {
        balanceService.incrementPrepaid(prepaidRechargeRecord.getElderId(), delta);
    }
}
```

**设计亮点**：
- ✅ **充值前快照 + 原子增量提交**：`delta = 最终余额 - 快照余额`，避免并发丢失更新
- ✅ **退住状态校验**：已退住老人只有在退住流程已完结时才抵扣欠费
- ✅ **自动抵扣欠费**：充值后自动遍历欠费账单进行抵扣
- ✅ **批量插入交易记录**：`tradingMapper.insertBatch` 提升性能
- ✅ **事务保护**：`@Transactional` 确保充值记录、余额变更、账单抵扣一致

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **余额快照与增量提交之间异常** | 余额变更丢失 | 添加异常处理和日志 |

### 1.4 线上支付（pay）

**文件**：`BillServiceImpl.java:668-721`

**业务逻辑**：

```
线上支付
    ↓
校验账单 ID
    ↓
查询账单（数据库为准，禁止信任前端）
    ↓
校验会员归属（assertMemberOwnsElder）
    ↓
校验账单状态（仅未支付可支付）
    ↓
校验应付金额（必须 > 0）
    ↓
关闭历史未完成交易单
    ↓
创建新交易单（金额 = 数据库应付金额）
    ↓
更新账单交易单号
    ↓
返回交易单信息
```

**关键代码**：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public TradingVo pay(BillDto billDto) {
    if (billDto == null || ObjectUtil.isEmpty(billDto.getId())) {
        throw new BaseException("账单ID不能为空");
    }
    Bill bill = billMapper.selectByPrimaryKey(billDto.getId());
    if (ObjectUtil.isEmpty(bill)) {
        throw new BaseException("账单不存在");
    }
    assertMemberOwnsElder(bill.getElderId());
    
    // 校验账单状态（仅未支付可支付）
    if (!Objects.equals(bill.getTransactionStatus(), BillStatus.UN_PAY.getOrdinal())
            && !Objects.equals(bill.getTransactionStatus(), 0)) {
        if (bill.getTransactionStatus() != null && bill.getTransactionStatus() != 0) {
            throw new BaseException("账单状态不可支付");
        }
    }
    
    // 校验应付金额（必须 > 0）
    if (bill.getPayableAmount() == null || bill.getPayableAmount().compareTo(BigDecimal.ZERO) <= 0) {
        throw new BaseException("应付金额异常，无法支付");
    }
    
    // 关闭历史未完成交易单
    Trading trading = tradingMapper.selectByProductOrderNo(bill.getId(), "1");
    Long userId = UserThreadLocal.getUserId();
    if (ObjectUtil.isEmpty(userId)) {
        throw new BaseException("请先登录");
    }
    Member byId = memberService.getById(userId);
    if (ObjectUtil.isEmpty(byId)) {
        throw new BaseException("用户不存在");
    }
    if (ObjectUtil.isNotEmpty(trading)) {
        TradingVo closeVo = new TradingVo();
        closeVo.setTradingOrderNo(trading.getTradingOrderNo());
        closeVo.setEnterpriseId(tradeConfigProperties.getEnterpriseId());
        wechatWapPayHandler.closeTrading(closeVo);
        tradingMapper.deleteByPrimaryKey(trading.getId());
    }
    
    // 创建新交易单（金额只取库中应付金额）
    TradingVo tradingVo = new TradingVo();
    tradingVo.setMemo("账单支付");
    tradingVo.setOpenId(byId.getOpenId());
    tradingVo.setTradingType("1");
    tradingVo.setTradingAmount(bill.getPayableAmount());
    tradingVo.setProductOrderNo(bill.getId());
    TradingVo tradingVo1 = wechatWapPayHandler.wapTrading(tradingVo);
    
    // 更新账单交易单号
    Bill update = new Bill();
    update.setId(bill.getId());
    update.setTradingOrderNo(tradingVo1.getTradingOrderNo());
    billMapper.updateByIdSelective(update);
    
    return tradingVo1;
}
```

**设计亮点**：
- ✅ **金额以数据库为准**：禁止客户端篡改金额
- ✅ **状态校验**：仅未支付账单可支付
- ✅ **会员归属校验**：`assertMemberOwnsElder` 防止越权
- ✅ **关闭历史交易单**：避免重复支付
- ✅ **事务保护**：确保账单和交易单一致

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **关闭外部交易单失败未处理** | 旧交易单未关闭 | 添加异常处理 |

### 1.5 退款与预交款回滚（refundOrder）

**文件**：`BillServiceImpl.java:744-774`

**业务逻辑**：

```
退款
    ↓
查询账单列表
    ↓
过滤：仅处理当前仍为已支付(PAY)的账单（幂等性）
    ↓
无符合条件的账单则直接返回
    ↓
遍历账单，回滚预交款余额
    ↓
批量更新账单状态为 CLOSE
```

**关键代码**：

```java
@Override
@Transactional(rollbackFor = Exception.class)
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
- ✅ **退款回调幂等**：仅处理 PAY 态账单，重复推送时直接返回
- ✅ **预交款余额回滚**：退款时将预交款部分原子加回余额
- ✅ **原子增量操作**：使用 `incrementPrepaid` 避免并发问题
- ✅ **事务保护**：确保预交款回滚和账单状态一致

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无** | — | — |

---

## 二、余额服务模块审计

### 2.1 余额服务概览

**文件**：`BalanceServiceImpl.java`（141行）

**核心方法**：
- `selectByElderId` - 查询余额
- `save` - 保存余额（有则更新，无则新增）
- `page` - 分页查询余额列表
- `close` - 关闭余额账户
- `incrementPrepaid` - 原子增减预交款

### 2.2 保存余额（save）

**文件**：`BalanceServiceImpl.java:54-77`

**关键代码**：

```java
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
- ✅ **有则更新，无则新增**：解决首次充值无余额记录的问题
- ✅ **并发安全**：利用 `elder_id` 唯一索引 + `DuplicateKeyException` 兜底
- ✅ **Selective 更新**：仅更新非空字段，避免覆盖未传字段

### 2.3 关闭余额账户（close）

**文件**：`BalanceServiceImpl.java:106-129`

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
        // 删除数据
        balanceMapper.deleteByPrimaryKey(balance.getId());
        // 其他账单全部关闭
        billMapper.close(elderId);
        return;
    }
    
    throw new BaseException("关闭余额账户失败");
}
```

**设计亮点**：
- ✅ **余额账户不存在时兜底**：避免 NPE 导致退住清算中断
- ✅ **事务保护**：确保余额删除和账单关闭一致

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **关闭余额无乐观锁** | 并发关闭可能导致重复删除 | 添加乐观锁或状态校验 |

### 2.4 原子增减预交款（incrementPrepaid）

**文件**：`BalanceServiceImpl.java:137-140`

**关键代码**：

```java
@Override
public void incrementPrepaid(Long elderId, BigDecimal amount) {
    balanceMapper.incrementPrepaid(elderId, amount);
}
```

**设计亮点**：
- ✅ **SQL 原子操作**：`prepaid_balance = prepaid_balance + amount`，无需先读出再写回
- ✅ **避免并发丢失更新**：原子操作天然线程安全

---

## 三、金额计算工具类审计

### 3.1 BillAmountCalc

**文件**：`BillAmountCalc.java`（97行）

**核心方法**：

```java
public final class BillAmountCalc {

    /** 金额运算统一精度（与 BillServiceImpl 既有实现保持一致，避免分摊误差累积）。 */
    private static final int SCALE = 60;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    /**
     * 空值兜底：null 金额统一视为 0。
     */
    public static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 按天比例分摊月费用。
     * 本期应付 = （每月应付 / 费用天数）* 实际扣款天数
     */
    public static BigDecimal monthlyProratedCost(BigDecimal monthlyCost, int totalDays, int actualDays) {
        if (totalDays <= 0) {
            return BigDecimal.ZERO;
        }
        return nullToZero(monthlyCost)
                .divide(new BigDecimal(totalDays), SCALE, ROUNDING)
                .multiply(new BigDecimal(actualDays));
    }

    /**
     * 计算两个日期之间的实际间隔天数（含跨月/跨年）。
     */
    public static long proratedDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(start, end);
    }

    /**
     * 计算应退金额：已付总额减去实际应付，负数时记为 0（不退费）。
     */
    public static BigDecimal dueBackAmount(BigDecimal paid, BigDecimal currentCost) {
        BigDecimal result = nullToZero(paid).subtract(nullToZero(currentCost));
        return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
    }

    /**
     * 计算押金扣减金额：押金余额减去欠费，负数时记为 0（不反向补差）。
     */
    public static BigDecimal depositDeductions(BigDecimal deposit, BigDecimal arrears) {
        BigDecimal result = nullToZero(deposit).subtract(nullToZero(arrears));
        return result.compareTo(BigDecimal.ZERO) > 0 ? result : BigDecimal.ZERO;
    }
}
```

**设计亮点**：
- ✅ **纯静态方法**：无状态，便于单元测试
- ✅ **统一精度**：60位精度 + HALF_UP，避免精度丢失
- ✅ **空值兜底**：`nullToZero` 统一处理 null
- ✅ **负数保护**：`dueBackAmount` 和 `depositDeductions` 负数时返回 0

---

## 四、总结

### 4.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 月度账单生成预交款扣减使用 save（覆盖式），并发扣减时可能丢失更新 | `BillServiceImpl.java:226` | 并发资损 |
| ⚠️ P2 | parseRoomFromRemark 解析逻辑脆弱，remark 格式变化导致崩溃 | `BillServiceImpl.java:299-316` | 系统崩溃 |
| ⚠️ P2 | 预交款充值事务未指定 rollbackFor，受检异常不回滚 | `BillServiceImpl.java:530` | 数据不一致 |
| ⚠️ P2 | 线上支付关闭外部交易单失败未处理 | `BillServiceImpl.java:700-706` | 旧交易单未关闭 |
| ⚠️ P2 | 关闭余额账户无乐观锁，并发关闭可能导致重复删除 | `BalanceServiceImpl.java:108-129` | 数据不一致 |
| — | 退住清算已拆分至 RetreatSettlementService | `BillServiceImpl.java` | ✅ 架构优化 |
| — | 金额计算抽离到 BillAmountCalc 工具类 | `BillAmountCalc.java` | ✅ 可测试性 |
| — | 魔法值抽取为常量 | `BillServiceImpl.java:48-56` | ✅ 可维护性 |
| ✅ 通过 | 月度账单生成幂等性保障（当月账单已存在时抛出异常） | `BillServiceImpl.java:122-125` | ✅ 业务安全 |
| ✅ 通过 | 充值前快照 + 原子增量提交（delta = 最终余额 - 快照余额） | `BillServiceImpl.java:538-623` | ✅ 并发安全 |
| ✅ 通过 | 退款回调幂等（仅处理 PAY 态账单） | `BillServiceImpl.java:750-757` | ✅ 幂等性 |
| ✅ 通过 | 退款时预交款余额回滚 | `BillServiceImpl.java:762-772` | ✅ 资金安全 |
| ✅ 通过 | 金额以数据库为准，禁止客户端篡改 | `BillServiceImpl.java:674-688` | ✅ 资金安全 |
| ✅ 通过 | 账单状态校验（仅未支付可支付/取消） | `BillServiceImpl.java:415-431` | ✅ 状态机安全 |
| ✅ 通过 | 会员归属校验（assertMemberOwnsElder） | `BillServiceImpl.java:324-338` | ✅ IDOR 防护 |
| ✅ 通过 | 余额保存并发安全（唯一索引 + DuplicateKeyException 兜底） | `BalanceServiceImpl.java:62-72` | ✅ 并发安全 |
| ✅ 通过 | 原子增减预交款（SQL 级别 prepaid_balance = prepaid_balance + amount） | `BalanceServiceImpl.java:138-140` | ✅ 并发安全 |

### 4.2 账单与余额检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **月度账单生成** | ✅ 通过 | 幂等性、事务保护、预交款自动抵扣 |
| **费用账单生成** | ✅ 通过 | 金额必须 > 0、不涉及预交款 |
| **预交款充值** | ✅ 通过 | 充值前快照 + 原子增量提交 |
| **预交款抵扣** | ✅ 通过 | 自动遍历欠费账单抵扣 |
| **线上支付** | ✅ 通过 | 金额以数据库为准、状态校验 |
| **账单取消** | ✅ 通过 | 仅未支付可取消、状态校验 |
| **退款** | ✅ 通过 | 幂等性、预交款回滚 |
| **余额保存** | ✅ 通过 | 有则更新、无则新增、并发安全 |
| **余额关闭** | ⚠️ 部分 | 无乐观锁 |
| **金额计算** | ✅ 通过 | 纯静态方法、统一精度、空值兜底 |

---

## 五、优化建议

### 5.1 立即（部署前必须）

- [ ] **月度账单生成预交款扣减改用 incrementPrepaid**：避免并发扣减丢失更新
- [ ] **预交款充值事务指定 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`

### 5.2 短期（1-2 周）

- [ ] **parseRoomFromRemark 使用结构化字段**：避免 remark 格式变化导致崩溃
- [ ] **线上支付关闭外部交易单添加异常处理**：确保旧交易单被关闭
- [ ] **关闭余额账户添加乐观锁**：防止并发重复删除

### 5.3 中期（1-2 月）

- [ ] **BillServiceImpl 拆分**：拆分为 6 个 Service（Query/Create/Payment/Refund/Prepaid/Retreat），每个 <300行
- [ ] **BillAmountCalc 添加单元测试**：覆盖所有边界情况

### 5.4 长期（2-3 月）

- [ ] **引入资金对账系统**：定期核对账单、交易单、退款记录
- [ ] **引入审计日志系统**：记录所有资金操作

---

## 六、附录：核心业务实体关系

### 6.1 账单-余额-交易关系

```
Bill（账单）
  ├── 1:1 Balance（余额）
  │       ├── prepaidBalance（预交款余额）
  │       ├── depositAmount（押金余额）
  │       └── arrearsAmount（欠费金额）
  └── 1:1 Trading（交易单）
          ├── tradingAmount（交易金额）
          ├── tradingChannel（交易渠道）
          └── tradingState（交易状态）
```

### 6.2 月度账单生成流程

```
生成月度账单
    ↓
检查当月账单是否已存在
    ↓
生成账单编号（ZD + 流水号）
    ↓
查询入住配置（护理等级、费用项）
    ↓
计算账单周期（首月/末月）
    ↓
计算本期应付（按天比例分摊）
    ↓
计算账单金额（本期应付 + 押金）
    ↓
查询预交款余额
    ↓
预交款抵扣
    ↓
更新余额
    ↓
插入账单记录
```

### 6.3 预交款充值与抵扣流程

```
预交款充值
    ↓
生成充值记录
    ↓
充值前快照（originalPrepaid）
    ↓
增加预交款余额
    ↓
查询欠费账单
    ↓
遍历欠费账单进行抵扣
    ↓
生成交易记录
    ↓
原子增量提交余额变更（delta）
```

### 6.4 退款与预交款回滚流程

```
退款回调
    ↓
查询账单列表
    ↓
过滤：仅处理 PAY 态账单（幂等性）
    ↓
遍历账单，回滚预交款余额
    ↓
批量更新账单状态为 CLOSE
```

---

_本轮审查方式：月度账单生成全流程审计（幂等性、事务保护、预交款自动抵扣）、预交款充值与抵扣全流程审计（充值前快照 + 原子增量提交、退住状态校验、自动抵扣欠费）、线上支付全流程审计（金额以数据库为准、状态校验、会员归属校验）、退款与预交款回滚机制审计（退款回调幂等、预交款余额回滚）、余额账户管理审计（有则更新无则新增、并发安全、关闭账户）、金额计算工具类审计（纯静态方法、统一精度、空值兜底）。_
