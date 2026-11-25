# 第四十一轮审查结果（业务流程完整性深度审计）

> 本轮重点：老人从入院到出院的完整业务流程审计，包括入住流程、退住流程、请假流程、合同签约、护理任务生成、床位管理、账单生成、余额管理等核心业务链路的数据一致性、状态机完整性、异常处理和并发安全。

---

## 一、入住流程完整性审计

### 1.1 入住流程状态机

**流程状态定义**（CheckIn.FlowStatus）：

| 状态码 | 状态名 | 说明 | 操作人 |
|---|---|---|---|
| 0 | APPLY | 入住申请 | 养老顾问（申请人） |
| 1 | REVIEW | 入住评估 | 护理组组长 |
| 2 | APPROVAL | 入住审批 | 院长 |
| 3 | CONFIG | 入住配置 | 养老顾问 |
| 4 | SIGN | 签约办理 | 法务 |
| 5 | FINISHED | 已完成 | 系统 |

**状态推进机制**：
- ✅ 使用 CAS 乐观锁（casFlowStatus）防止并发状态回退
- ✅ 撤回/驳回有终态校验（FINISHED 不可撤回/驳回）
- ✅ 评估通过后自动定级联动（评估分→护理等级→入住配置）

### 1.2 入住申请（createCheckIn）

**文件**：`CheckInServiceImpl.java:82-191`

**业务逻辑**：

```
1. 验证老人状态（已发起申请且状态≠5则拒绝）
2. 获取当前登录用户
3. 解析 otherApplyInfo JSON（包含 elderDto、checkInOtherDto）
4. 防空处理（age/sex 为 null 时默认 "0"）
5. 判断新增/修改：
   - 新增：插入老人信息 → 生成入住单号 → 插入入住记录
   - 修改：验证申请人 → 更新老人信息 → 更新入住记录
6. 启动/完成 Activiti 流程
7. 保存审核记录
```

**关键代码**：

```java
// CAS 状态推进守卫
private void casFlowStatusOrThrow(CheckIn checkIn, Integer targetStatus) {
    int rows = checkInMapper.casFlowStatus(checkIn.getId(), checkIn.getFlowStatus(), targetStatus);
    if (rows == 0) {
        log.warn("入住审批并发拦截：流程状态已变更...");
        throw new BaseException("该入住单已被其他人处理，请刷新后重试");
    }
}

// 评估自动定级联动
private void applyAssessmentGrade(CheckIn checkIn) {
    String reviewInfo2 = checkInDtoReviewInfo2(checkIn);
    JSONObject review = JSON.parseObject(reviewInfo2, JSONObject.class);
    String lastGrade = review.getString("lastGrade");
    // 交叉校验：评估总分反算等级 vs 前端传等级
    if (review.containsKey("assessmentTotal")) {
        int total = review.getInteger("assessmentTotal");
        CareGrade computed = CareGrade.ofTotal(total);
        if (!computed.getName().equals(lastGrade.trim())) {
            // 以总分反算为准
            targetGradeName = computed.getName();
        }
    }
    NursingLevel nursingLevel = nursingLevelService.findByName(targetGradeName);
    checkInConfigService.applyNursingLevel(checkIn.getElderId(), nursingLevel.getId());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **otherApplyInfo JSON 解析脆弱** | elderDto/checkInOtherDto 为 null 时 JSON.parseObject 可能 NPE | 添加 null 检查和格式验证 |
| 2 | **评估定级联动失败不阻断主流程** | 定级失败仅记录日志，可能导致老人无护理等级 | 定级失败时告警并人工跟进 |
| 3 | **护理等级未配置关联护理计划** | 定级成功但无护理计划，导致后续无法生成护理任务 | 配置断点告警 |

### 1.3 入住配置（checkInConfig.checkIn）

**文件**：`CheckInConfigServiceImpl.java:50-110`

**业务逻辑**：

```
1. 校验费用期限在入住期限内
2. 查询床位信息
3. 组装 remark 字段（楼层id:房间id:床位id:楼层名称:入住编码）
4. 新增/更新入住配置
5. 更新床位状态为 2（待入住）
6. 更新老人床位信息
7. 更新入住单流程状态为 SIGN（签约）
8. 生成合同编号
9. 完成流程任务
10. 保存操作记录
```

**关键代码**：

```java
// 组装床位信息，方便前端展示和回视
// 拼接规则：楼层id:房间id:床位id:楼层名称:入住编码
checkInConfig.setRemark(checkInConfigDto.getFloorId() + ":" + checkInConfigDto.getRoomId() 
    + ":" + checkInConfigDto.getBedId()
    + ":" + checkInConfigDto.getFloorName()
    + ":" + checkInConfigDto.getCode());

// 解析 remark（BillServiceImpl.java:139）
RoomVo room = parseRoomFromRemark(checkInConfig);
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **remark 字段存储拼接字符串** | 解析依赖固定格式，格式变化会导致解析失败 | 使用 JSON 或独立字段存储 |
| 2 | **remark 解析无容错** | `split(":")` 数组越界风险 | 添加长度校验 |
| 3 | **床位状态不一致风险** | 入住配置床位 ↔ 老人床位 ↔ 床位表状态未同步校验 | 添加一致性校验 |

### 1.4 合同签约（ContractServiceImpl.sign）

**文件**：`ContractServiceImpl.java:97-199`

**业务逻辑**：

```
1. 校验入住单状态（FINISHED 则拒绝）
2. 更新入住单状态为 FINISHED
3. 校验入住配置存在
4. 更新老人状态为 1（在院）
5. 更新余额记录（已存在则更新押金，不存在则新建）
6. 更新床位状态为 1（已占用）
7. 插入合同记录
8. 生成首月账单
9. 生成护理任务
10. 完成流程任务
11. 保存操作记录
```

**关键代码**：

```java
// 余额记录处理（修复后）
Balance existBalance = balanceMapper.selectByElderId(elderDto.getId());
if (ObjectUtil.isNotEmpty(existBalance)) {
    // 已存在余额记录时只更新押金，保留预交款/欠费
    existBalance.setDepositAmount(checkInConfig.getDepositAmount());
    existBalance.setStatus(0);
    balanceMapper.updateByPrimaryKeySelective(existBalance);
} else {
    // 新建余额记录
    Balance balance = new Balance();
    balance.setElderId(elderDto.getId());
    balance.setPrepaidBalance(BigDecimal.ZERO);
    balance.setArrearsAmount(BigDecimal.ZERO);
    balance.setDepositAmount(checkInConfig.getDepositAmount());
    balanceMapper.insert(balance);
}

// 合同先落库再做后续操作（避免后续步骤抛异常导致"已签约"假象）
int rows = contractMapper.insert(contract);
// 生成首月账单
billService.createMonthBill(billDto);
// 生成护理任务
nursingTaskService.createMonthTask(elderVo, contract.getSignDate(), null);
```

**设计亮点**：
- ✅ 余额记录从"先删后插"改为"更新或插入"，避免预交款丢失
- ✅ 合同先落库再做后续操作，避免"已签约"假象
- ✅ 入住配置缺失时直接拦截，避免 NPE

---

## 二、退住流程完整性审计

### 2.1 退住流程状态机

**流程状态定义**（Retreat.FlowStatus）：

| 状态码 | 状态名 | 说明 | 操作人 |
|---|---|---|---|
| 0 | APPLY_APPROVAL | 申请审批 | 护理组组长 |
| 1 | NURSING_APPROVAL | 护理审批 | 护理部 |
| 2 | DEAN_APPROVAL | 院长审批 | 院长 |
| 3 | SETTLEMENT | 退住清算 | 养老顾问 |
| 4 | FINISHED | 已完成 | 系统 |

### 2.2 退住申请（RetreatServiceImpl.createRetreat）

**文件**：`RetreatServiceImpl.java:98-218`

**业务逻辑**：

```
1. 验证老人是否已发起退住申请
2. 校验入住配置存在
3. 校验退住时间在费用期限内
4. 校验账单数据存在
5. 生成缺失的月度账单（从首月账单到退住时间）
6. 关闭不在账单周期内且未支付的账单
7. 新增/更新退住记录
8. 更新老人状态为 3（退住中）
9. 启动/完成 Activiti 流程
10. 保存审核记录
```

**关键代码**：

```java
// 生成缺失的月度账单
while (firstDayOfMonth.plusMonths(1).isBefore(retreat.getCheckOutTime())) {
    BillDto billDto = new BillDto();
    billDto.setElderId(elderId);
    String format = LocalDateTimeUtil.format(firstDayOfMonth.plusMonths(1), "yyyy-MM");
    billDto.setBillMonth(format);
    try {
        billService.createMonthBill(billDto);
    } catch (Exception e) {
        // 修改点：吞异常改为 SLF4J 记录
        log.error("生成月度账单失败, elderId={}, billMonth={}", elderId, format, e);
    }
    firstDayOfMonth = firstDayOfMonth.plusMonths(1);
}

// 关闭不在账单周期内且未支付的账单
billMapper.delete(elderId, retreat.getCheckOutTime());

// 修改老人状态为退住中
Elder elder = new Elder();
elder.setId(retreat.getElderId());
elder.setStatus(3);
elderMapper.updateByPrimaryKeySelective(elder);
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **月度账单生成失败不阻断主流程** | 吞异常仅记录日志，可能导致账单缺失 | 生成失败时告警并人工跟进 |
| 2 | **退住申请修改时原老人状态未恢复** | 换老人时原老人卡在退住中状态 | 原老人恢复为在院状态 |
| 3 | **退住后老人状态未更新为已退住** | 退住完成后老人状态仍为 3（退住中） | 更新为已退住状态 |

### 2.3 退住清算（RetreatSettlementServiceImpl.retreatClearingBill）

**文件**：`RetreatSettlementServiceImpl.java:118-149`

**业务逻辑**：

```
1. 查询/创建余额记录
2. 押金转预交款（扣除押金扣减项）
3. 应退转预交款（退款金额累加到预交款）
4. 预交款抵扣欠费账单
5. 删除护理任务和护理-老人关联
```

**关键代码**：

```java
// 超退保护（应退转预交款）
if (refundAmount.compareTo(BigDecimal.ZERO) < 0) {
    log.warn("退住清算检测到负退款金额，已截断为0...");
    refundAmount = BigDecimal.ZERO;
}

// 超退保护（退款-扣减净额）
if (subtract.compareTo(BigDecimal.ZERO) < 0) {
    log.warn("退住清算检测到负净额（退款-扣减），已截断为0...");
    subtract = BigDecimal.ZERO;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无事务注解** 🔴 | 部分操作成功、部分失败导致数据不一致 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **护理任务删除无状态校验** | 已执行的护理任务被删除，导致护理记录丢失 | 仅删除待执行任务 |
| 3 | **退款记录 refundNo 为 null** | TradeJob 分片取模可能 NPE | 生成退款单号 |

---

## 三、请假流程完整性审计

### 3.1 请假流程状态机

**流程状态定义**（Leave.FlowStatus）：

| 状态码 | 状态名 | 说明 | 操作人 |
|---|---|---|---|
| 0 | APPLY | 请假申请 | 申请人 |
| 1 | NURSING_APPROVAL | 护理审批 | 护理组组长 |
| 2 | FINISHED | 已完成 | 系统 |

### 3.2 请假申请（LeaveServiceImpl.createLeave）

**文件**：`LeaveServiceImpl.java:63-146`

**业务逻辑**：

```
1. 验证老人是否已发起请假申请
2. 修改模式：换老人时原老人恢复为在院
3. 新增/更新请假记录
4. 更新老人状态为 2（请假中）
5. 启动/完成 Activiti 流程
6. 保存审核记录
```

**关键代码**：

```java
// 换老人时原老人恢复为在院
if (!oldLeave.getElderId().equals(leave.getElderId())) {
    // 原老人恢复为在院
    Elder oldElder = new Elder();
    oldElder.setId(oldLeave.getElderId());
    oldElder.setStatus(1);
    elderMapper.updateByPrimaryKeySelective(oldElder);
    // 新老人置为请假中
    Elder elder = new Elder();
    elder.setId(leave.getElderId());
    elder.setStatus(2);
    elderMapper.updateByPrimaryKeySelective(elder);
}

// 新增模式：老人状态变为请假中
Elder elder = new Elder();
elder.setId(leave.getElderId());
elder.setStatus(2);
elderMapper.updateByPrimaryKeySelective(elder);
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **请假完成后老人状态未恢复** | 请假结束后老人状态仍为 2（请假中） | 请假完成/超期自动恢复为在院 |
| 2 | **请假期间护理任务未处理** | 请假期间护理任务仍在生成，导致任务积压 | 请假期间暂停生成护理任务 |

---

## 四、护理任务管理完整性审计

### 4.1 护理任务状态机

**状态定义**（NursingTask）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 1 | PENDING | 待执行 |
| 2 | DONE | 已执行 |
| 3 | CANCELLED | 已取消 |

### 4.2 护理任务生成（NursingTaskServiceImpl.createMonthTask）

**文件**：`NursingTaskServiceImpl.java:221-300`

**业务逻辑**：

```
1. 查询老人入住配置
2. 查询护理等级
3. 查询护理等级关联的护理计划
4. 查询当月账单
5. 遍历护理项目，生成护理任务
6. 批量插入护理任务
```

**关键代码**：

```java
// 护理等级未配置关联护理计划时跳过
if (ObjectUtil.isEmpty(nursingLevelVo.getPlanId())) {
    log.warn("护理等级未关联护理计划(planId为空)，跳过护理任务生成...");
    return;
}

// 护理项目执行频次非法时跳过
if (executeFrequency == null || executeFrequency <= 0) {
    log.warn("护理项目执行频次非法，已跳过...");
    continue;
}

// 护理项目执行时间格式非法时跳过
if (StringUtils.isEmpty(executeTime) || executeTime.length() < 5) {
    log.warn("护理项目执行时间格式非法，已跳过...");
    continue;
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **护理任务生成依赖多个前置条件** | 任一条件不满足则整月任务缺失 | 前置条件缺失时告警并人工跟进 |
| 2 | **护理任务无幂等性保障** | 重复执行生成重复任务 | 添加唯一索引或幂等校验 |
| 3 | **护理任务取消/改期无状态校验** | 已执行任务可被取消/改期 | 添加状态机校验 |

### 4.3 护理任务状态机校验（已修复）

**文件**：`NursingTaskServiceImpl.java:119-190`

```java
// 取消任务：仅待执行状态可取消
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许取消, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法取消");
}

// 改期任务：仅待执行状态可改期
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许改期, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法改期");
}

// 执行任务：仅待执行状态可执行
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法重复执行");
}
```

**设计亮点**：
- ✅ 状态机校验完善，防止重复执行、取消已完成任务
- ✅ 魔法值抽取为常量，便于维护

---

## 五、床位管理完整性审计

### 5.1 床位状态定义

**状态定义**（Bed.bedStatus）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 0 | 空闲 | 可分配 |
| 1 | 已占用 | 已入住 |
| 2 | 待入住 | 已分配待入住 |

### 5.2 床位状态流转

```
入住申请 → 入住配置（床位状态 0→2） → 合同签约（床位状态 2→1）
退住清算 → 释放床位（床位状态 1→0）
关闭入住申请 → 释放床位（床位状态 2→0）
```

### 5.3 床位状态不一致风险

| 场景 | 入住配置床位 | 老人床位 | 床位表状态 | 一致性 |
|---|---|---|---|---|
| 入住配置后 | bedNo=A | bedNo=A | 2（待入住） | ✅ 一致 |
| 合同签约后 | bedNo=A | bedNo=A | 1（已占用） | ✅ 一致 |
| 退住清算后 | bedNo=A | bedNo=null | 0（空闲） | ✅ 一致 |
| 撤回入住配置 | bedNo=A | bedNo=null | 0（空闲） | ✅ 一致 |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **床位状态无事务保护** | 床位状态更新失败时数据不一致 | 添加事务注解 |
| 2 | **床位释放无状态校验** | 已占用床位可被重复释放 | 添加状态校验 |

---

## 六、账单管理完整性审计

### 6.1 账单类型

**类型定义**（BillType）：

| 类型码 | 类型名 | 说明 |
|---|---|---|
| 0 | MONTH | 月度账单 |
| 1 | PROJECT | 费用账单 |

### 6.2 账单状态定义

**状态定义**（BillStatus）：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 0 | UN_PAY | 未支付 |
| 1 | PAY | 已支付 |
| 2 | CLOSE | 已关闭 |

### 6.3 月度账单生成（BillServiceImpl.createMonthBill）

**文件**：`BillServiceImpl.java:119-229`

**业务逻辑**：

```
1. 校验月度账单未重复生成
2. 查询入住配置
3. 查询护理等级
4. 从 remark 解析房间信息
5. 计算账单周期（首月/末月/中间月）
6. 计算押金（仅首月）
7. 计算本期应付（按天折算）
8. 查询余额，预交款抵扣
9. 更新余额
10. 插入账单记录
```

**关键代码**：

```java
// 预交款抵扣
Balance balance = getOrCreateBalance(bill.getElderId());
if (balance.getPrepaidBalance().compareTo(billAmount) >= 0) {
    // 预交款足够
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
balanceService.save(balance);
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **预交款抵扣无事务保护** | 余额扣减成功、账单插入失败导致余额丢失 | 添加事务注解（已修复） |
| 2 | **remark 解析无容错** | 格式变化导致解析失败 | 使用 JSON 或独立字段 |
| 3 | **账单金额为 0 时自动标记已支付** | 押金为 0 且无护理费用时账单自动支付 | 确认业务合理性 |

---

## 七、余额管理完整性审计

### 7.1 余额表结构

**文件**：`Balance.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| elderId | Long | 老人ID（唯一索引） |
| depositAmount | BigDecimal | 押金金额 |
| prepaidBalance | BigDecimal | 预交款余额 |
| arrearsAmount | BigDecimal | 欠费金额 |

### 7.2 余额变动场景

| 场景 | 押金 | 预交款 | 欠费 |
|---|---|---|---|
| 合同签约 | +押金 | — | — |
| 月度账单生成 | — | -抵扣金额 | — |
| 预交款充值 | — | +充值金额 | — |
| 退住清算-押金转预交款 | -押金 | +押金-扣减 | — |
| 退住清算-应退转预交款 | — | +应退金额 | — |
| 退住清算-预交款抵扣欠费 | — | -抵扣金额 | — |

### 7.3 余额一致性保障

**唯一索引兜底**：
```sql
-- 余额表 elder_id 唯一索引
CREATE UNIQUE INDEX uk_elder_id ON balance(elder_id);
```

**充值前快照 + 原子增量提交**：
```java
// 充值前快照
BigDecimal snapshot = balance.getPrepaidBalance();
// 原子增量提交
BigDecimal delta = finalBalance - snapshot;
balanceService.incrementPrepaid(elderId, delta);
```

---

## 八、业务流程数据一致性审计

### 8.1 关键数据一致性约束

| 约束 | 说明 | 保障机制 |
|---|---|---|
| 老人状态 ↔ 入住单状态 | 在院/请假中/退住中 与 入住流程状态一致 | 流程状态变更时同步更新老人状态 |
| 床位状态 ↔ 入住配置 | 床位状态与入住配置床位号一致 | 入住时同步更新床位状态 |
| 余额 ↔ 账单 | 预交款余额与账单抵扣一致 | 账单生成时同步扣减预交款 |
| 护理任务 ↔ 护理计划 | 护理任务与护理计划一致 | 按护理计划生成护理任务 |

### 8.2 数据一致性风险

| # | 风险 | 影响 | 建议 |
|---|---|---|---|
| 1 | **退住清算无事务** | 部分操作成功、部分失败导致数据不一致 | 添加事务注解 |
| 2 | **护理任务删除无状态校验** | 已执行任务被删除 | 仅删除待执行任务 |
| 3 | **床位状态更新无事务** | 床位状态与入住配置不一致 | 添加事务注解 |
| 4 | **余额扣减无乐观锁** | 并发扣减导致余额不一致 | 添加乐观锁或分布式锁 |

---

## 九、总结

### 9.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 退住清算方法无事务注解，部分失败导致数据不一致 | `RetreatSettlementServiceImpl.java:119` | 数据不一致、资金损失 |
| ⚠️ P2 | remark 字段存储拼接字符串，解析无容错 | `CheckInConfigServiceImpl.java:75` | 解析失败、NPE |
| ⚠️ P2 | 护理任务生成依赖多个前置条件，任一缺失则整月任务缺失 | `NursingTaskServiceImpl.java:221` | 护理任务缺失 |
| ⚠️ P2 | 请假完成后老人状态未恢复为在院 | `LeaveServiceImpl.java` | 老人状态错误 |
| ⚠️ P2 | 退住后老人状态未更新为已退住 | `RetreatServiceImpl.java` | 老人状态错误 |
| ⚠️ P2 | 护理任务无幂等性保障，重复执行生成重复任务 | `NursingTaskServiceImpl.java` | 任务重复 |
| ⚠️ P2 | 床位状态更新无事务保护 | `BedServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 余额扣减无乐观锁，并发扣减导致余额不一致 | `BalanceServiceImpl.java` | 余额不一致 |
| ⚠️ P2 | 评估定级联动失败不阻断主流程 | `CheckInServiceImpl.java:616` | 老人无护理等级 |
| ⚠️ P2 | 月度账单生成失败不阻断退住主流程 | `RetreatServiceImpl.java:147` | 账单缺失 |
| — | CAS 乐观锁防止并发状态回退 | `CheckInServiceImpl.java:774` | ✅ 安全 |
| ✅ 通过 | 状态机校验完善（护理任务取消/改期/执行） | `NursingTaskServiceImpl.java:119-190` | ✅ 状态机安全 |
| ✅ 通过 | 余额记录从"先删后插"改为"更新或插入" | `ContractServiceImpl.java:136` | ✅ 预交款不丢失 |
| ✅ 通过 | 合同先落库再做后续操作 | `ContractServiceImpl.java:174` | ✅ 避免"已签约"假象 |
| ✅ 通过 | 超退保护（负数截断为0） | `RetreatSettlementServiceImpl.java:484` | ✅ 资金安全 |

### 9.2 业务流程检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **入住流程完整性** | ✅ 通过 | 5步流程完整，CAS防护，评估定级联动 |
| **退住流程完整性** | ⚠️ 部分 | 退住清算无事务保护 |
| **请假流程完整性** | ⚠️ 部分 | 请假完成后老人状态未恢复 |
| **合同签约完整性** | ✅ 通过 | 余额记录处理正确，合同先落库 |
| **护理任务生成** | ⚠️ 部分 | 前置条件缺失时整月任务缺失 |
| **护理任务状态机** | ✅ 通过 | 状态机校验完善 |
| **床位管理** | ⚠️ 部分 | 床位状态更新无事务保护 |
| **账单生成** | ✅ 通过 | 预交款抵扣正确，事务保护 |
| **余额管理** | ⚠️ 部分 | 并发扣减无乐观锁 |
| **数据一致性** | ⚠️ 部分 | 多处数据一致性依赖应用层 |

---

## 十、优化建议

### 10.1 立即（部署前必须）

- [ ] **退住清算添加事务注解**：`RetreatSettlementServiceImpl.retreatClearingBill` 添加 `@Transactional(rollbackFor = Exception.class)`
- [ ] **护理任务删除添加状态校验**：仅删除待执行任务，已执行任务不可删除
- [ ] **余额扣减添加乐观锁**：使用 CAS 或分布式锁防止并发扣减

### 10.2 短期（1-2 周）

- [ ] **remark 字段改为 JSON 存储**：避免拼接字符串解析风险
- [ ] **请假完成后自动恢复老人状态**：定时任务检查请假到期，自动恢复为在院
- [ ] **退住完成后更新老人状态**：退住清算完成后更新老人状态为已退住
- [ ] **护理任务生成添加幂等性保障**：添加唯一索引或幂等校验
- [ ] **床位状态更新添加事务保护**：确保床位状态与入住配置一致

### 10.3 中期（1-2 月）

- [ ] **评估定级联动失败告警**：定级失败时发送告警通知人工跟进
- [ ] **月度账单生成失败告警**：生成失败时发送告警通知人工跟进
- [ ] **护理任务前置条件缺失告警**：护理等级未配置计划时告警
- [ ] **添加数据一致性定时校验**：定时检查老人状态、床位状态、余额一致性

### 10.4 长期（2-3 月）

- [ ] **引入工作流引擎高级特性**：流程变量持久化、流程超时处理
- [ ] **引入事件驱动架构**：业务事件发布/订阅，解耦业务流程
- [ ] **添加业务监控大盘**：实时监控各业务流程状态、异常告警

---

## 十一、附录：业务流程全景图

### 11.1 老人生命周期状态机

```
┌─────────────┐     入住申请      ┌─────────────┐
│   待入住    │ ───────────────→ │  入住申请中  │
│  (status=5) │                  │ (status=0)  │
└─────────────┘                  └─────────────┘
                                       │
                  入住评估 ←────────────┤
                  入住审批 ←────────────┤
                  入住配置 ←────────────┤
                  签约办理 ←────────────┤
                                       ↓
┌─────────────┐     退住申请      ┌─────────────┐
│   已退住    │ ←─────────────── │   在院      │
│ (status=4)  │                  │ (status=1)  │
└─────────────┘                  └─────────────┘
                                       │
                  请假申请 ←────────────┤
                                       ↓
                                 ┌─────────────┐
                                 │   请假中    │
                                 │ (status=2)  │
                                 └─────────────┘
                                       │
                  请假到期/销假 ←────────┤
                                       ↓
                                 ┌─────────────┐
                                 │   在院      │
                                 │ (status=1)  │
                                 └─────────────┘
```

### 11.2 核心业务实体关系

```
Elder (老人)
  ├── 1:1 CheckInConfig (入住配置)
  ├── 1:1 Balance (余额)
  ├── 1:N CheckIn (入住申请)
  ├── 1:N Retreat (退住申请)
  ├── 1:N Leave (请假申请)
  ├── 1:N Bill (账单)
  ├── 1:N NursingTask (护理任务)
  └── 1:1 Contract (合同)

Bed (床位)
  ├── 1:1 Room (房间)
  └── 1:1 Floor (楼层)

NursingLevel (护理等级)
  └── 1:1 NursingPlan (护理计划)
        └── 1:N NursingProjectPlan (护理项目计划)
```

---

_本轮审查方式：入住流程完整性审计（5步流程、CAS防护、评估定级联动）+ 退住流程完整性审计（退住申请、退住清算、超退保护）+ 请假流程完整性审计（老人状态切换）+ 合同签约完整性审计（余额记录处理、合同先落库）+ 护理任务管理完整性审计（状态机校验、幂等性）+ 床位管理完整性审计（状态流转、一致性）+ 账单管理完整性审计（预交款抵扣、事务保护）+ 余额管理完整性审计（唯一索引、原子增量）+ 数据一致性审计（约束、风险）。_
