# 第四十九轮审查结果（入住与退住流程深度审计 - 业务流程核心）

> 本轮重点：入住申请全流程（6步Activiti审批）、入住配置全流程、退住申请全流程（7步Activiti审批）、请假管理全流程、合同签约全流程、CAS并发控制、评估自动定级联动、状态机守卫。

---

## 一、入住服务模块审计

### 1.1 入住服务概览

**文件**：`CheckInServiceImpl.java`（782行）

**核心依赖**：
- `CheckInMapper` - 入住数据访问
- `ElderService` - 老人服务
- `CheckInConfigService` - 入住配置服务
- `ContractMapper` - 合同数据访问
- `NursingLevelService` - 护理等级服务
- `BedMapper` - 床位数据访问
- `ActFlowCommService` - Activiti流程服务
- `AccraditationRecordService` - 审核记录服务

**6步审批流程**：

```
申请入住(APPLY=0)
    ↓
入住评估(REVIEW=1) - 护理部组长
    ↓
入住审批(APPROVAL=2) - 院长
    ↓
入住配置(CONFIG=3) - 养老顾问
    ↓
签约办理(SIGN=4) - 法务
    ↓
入住完成(FINISHED)
```

### 1.2 入住申请（createCheckIn）

**文件**：`CheckInServiceImpl.java:81-191`

**业务逻辑**：

```
入住申请
    ↓
校验老人状态（已申请且非退住则拒绝）
    ↓
获取当前登录人
    ↓
防空处理（age/sex null → "0"）
    ↓
判断id是否为空
    ↓ 不为空 → 修改模式
校验操作人身份
更新老人信息
更新入住信息
    ↓ 为空 → 新增模式
插入老人信息
生成入住编号（RZ + 5位流水号）
插入入住信息
    ↓
启动/完成 Activiti 流程
    ↓
保存审核记录
```

**关键代码**：

```java
@Transactional
@Override
public ResponseResult<CheckInVo> createCheckIn(CheckInDto checkInDto) {
    // 校验老人状态
    ElderVo elderVo = elderService.selectByIdCardAndName(
            checkInDto.getElderDto().getIdCardNo(), checkInDto.getElderDto().getName());
    if (elderVo != null && checkInDto.getId() == null && !elderVo.getStatus().equals(5)) {
        return ResponseResult.error(checkInDto.getElderDto().getName() + "已经发起了申请入住");
    }
    // ...
    // 修改点：otherApplyInfo 中 age/sex 可能为 null，getInteger 返回 null 时直接 toString 会 NPE；
    // 此处做防空处理，缺省为 0，避免入住申请因 JSON 字段缺失而崩溃
    Integer age = jsonObject.getInteger("age");
    Integer sex = jsonObject.getInteger("sex");
    elderDto.setAge(age == null ? "0" : age.toString());
    elderDto.setSex(sex == null ? "0" : sex.toString());
    // ...
}
```

**设计亮点**：
- ✅ **防空处理**：age/sex 为 null 时默认 "0"，避免 NPE
- ✅ **操作人身份校验**：修改模式时校验申请人身份
- ✅ **Activiti 流程集成**：启动/完成流程实例

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚，Activiti 调用失败时数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 1.3 入住评估（review）

**文件**：`CheckInServiceImpl.java:564-605`

**业务逻辑**：

```
入住评估
    ↓
CAS 抢占推进（REVIEW → APPROVAL）
    ↓
更新流程状态
    ↓
评估自动定级联动
    ↓
完成 Activiti 任务
    ↓
保存审核记录
```

**关键代码**：

```java
@Transactional
@Override
public ResponseResult<CheckInVo> review(CheckInDto checkInDto) {
    CheckIn checkIn = checkInMapper.selectByPrimaryKey(checkInDto.getId());
    JSONObject jsonObject = JSON.parseObject(checkInDto.getReviewInfo(), JSONObject.class);
    jsonObject.put("r1", checkInDto.getReviewInfo1());
    jsonObject.put("r2", checkInDto.getReviewInfo2());
    checkIn.setReviewInfo(JSONUtil.toJsonStr(jsonObject));
    // 修改点：CAS 抢占推进（入住评估 REVIEW → 入住审核 APPROVAL），阻断并发/重复提交导致的状态回退
    casFlowStatusOrThrow(checkIn, CheckIn.FlowStatus.APPROVAL.getCode());
    checkIn.setFlowStatus(CheckIn.FlowStatus.APPROVAL.getCode());
    checkInMapper.updateByPrimaryKeySelective(checkIn);
    // ...
    // 修改点：评估通过后自动定级联动（评估分→护理等级→入住配置）。
    applyAssessmentGrade(checkIn);
    // ...
}
```

**评估自动定级联动**：

```java
private void applyAssessmentGrade(CheckIn checkIn) {
    try {
        String reviewInfo2 = checkInDtoReviewInfo2(checkIn);
        if (reviewInfo2 == null) return;
        JSONObject review = JSON.parseObject(reviewInfo2, JSONObject.class);
        String lastGrade = review.getString("lastGrade");
        if (lastGrade == null || lastGrade.trim().isEmpty()) {
            log.warn("评估自动定级跳过：评估报告缺少 lastGrade, checkInId={}", checkIn.getId());
            return;
        }
        // 修改点：若评估报告含评估总分(assessmentTotal)，用 CareGrade.ofTotal 反算等级做交叉校验，
        // 防止前端传错的等级名导致定级偏差；以总分反算结果为准更可信。
        String targetGradeName = lastGrade.trim();
        if (review.containsKey("assessmentTotal")) {
            try {
                int total = review.getInteger("assessmentTotal");
                CareGrade computed = CareGrade.ofTotal(total);
                if (computed != null && !computed.getName().equals(lastGrade.trim())) {
                    log.info("评估定级交叉校验不一致：前端等级[{}]与总分反算[](total={})不符，以总分反算为准, checkInId={}",
                            lastGrade, computed.getName(), total, checkIn.getId());
                    targetGradeName = computed.getName();
                }
            } catch (Exception e) {
                log.warn("评估总分反算失败，沿用前端等级名, checkInId={}", checkIn.getId(), e);
            }
        }
        NursingLevel nursingLevel = nursingLevelService.findByName(targetGradeName);
        if (nursingLevel == null) {
            log.warn("评估自动定级跳过：未匹配到护理等级, lastGrade={}, checkInId={}", lastGrade, checkIn.getId());
            return;
        }
        if (nursingLevel.getPlanId() == null) {
            // 修改点：等级已匹配但缺少关联护理计划，属配置断点，告警提示业务先完善 NursingLevel.planId，
            // 避免"定级成功却无护理计划"的静默断点。仍写入护理等级，保证入住配置可见。
            log.warn("评估自动定级告警：护理等级[{}]未配置关联护理计划(planId为空)，将导致后续无法生成护理任务, checkInId={}",
                    lastGrade, checkIn.getId());
        }
        checkInConfigService.applyNursingLevel(checkIn.getElderId(), nursingLevel.getId());
    } catch (Exception e) {
        // 定级联动失败不应阻断主流程（评估已审批通过），仅记录日志人工跟进
        log.error("评估自动定级联动异常, checkInId={}, elderId={}", checkIn.getId(), checkIn.getElderId(), e);
    }
}
```

**设计亮点**：
- ✅ **CAS 并发控制**：`casFlowStatusOrThrow` 防止并发重复提交
- ✅ **评估自动定级联动**：评估分→护理等级→入住配置自动写入
- ✅ **交叉校验**：前端等级名与总分反算等级交叉校验，以总分为准
- ✅ **配置断点告警**：护理等级无关联计划时日志告警
- ✅ **异常隔离**：定级联动失败不阻断主流程

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **评估定级异常仅记录日志** | 定级失败无感知 | 添加告警通知 |

### 1.4 院长审批（submitCheckIn）

**文件**：`CheckInServiceImpl.java:323-353`

**关键代码**：

```java
@Transactional
@Override
public ResponseResult<CheckInVo> submitCheckIn(Long id, String info, String taskId) {
    CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
    // 修改点：CAS 抢占推进（院长审批 APPROVAL → 入住配置 CONFIG），阻断并发/重复提交导致的状态回退
    casFlowStatusOrThrow(checkIn, CheckIn.FlowStatus.CONFIG.getCode());
    checkIn.setFlowStatus(CheckIn.FlowStatus.CONFIG.getCode());
    checkInMapper.updateByPrimaryKeySelective(checkIn);
    // ...
}
```

**设计亮点**：
- ✅ **CAS 并发控制**：防止并发重复提交

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 1.5 撤回（revocation）

**文件**：`CheckInServiceImpl.java:420-474`

**关键代码**：

```java
@Transactional
@Override
public ResponseResult<CheckInVo> revocation(Long id, Integer flowStatus, String taskId) {
    CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
    // 修改点：撤回前守卫——① 已完成（FINISHED）入住单禁止撤回，避免已签约/已入住状态被回退；
    // ② 已是最初状态（APPLY=0）时 flowStatus-1 会越界为 -1 污染状态码，直接拦截。
    if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
        throw new BaseException("已完成入住流程，不可撤回");
    }
    if (CheckIn.FlowStatus.APPLY.getCode().equals(checkIn.getFlowStatus())) {
        throw new BaseException("已是入住申请状态，不可撤回");
    }
    checkIn.setFlowStatus(checkIn.getFlowStatus() - 1);
    // ...
}
```

**设计亮点**：
- ✅ **终态守卫**：已完成入住单禁止撤回
- ✅ **初始态守卫**：已是最初状态时直接拦截，避免状态码越界

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 1.6 驳回（disapprove）

**文件**：`CheckInServiceImpl.java:482-518`

**关键代码**：

```java
@Transactional
@Override
public ResponseResult<CheckInVo> disapprove(Long id, String message, String taskId) {
    CheckIn checkIn = checkInMapper.selectByPrimaryKey(id);
    // 修改点：驳回前终态校验——已完成（FINISHED）入住单禁止驳回回退；
    // 已进入签约办理（SIGN=4，法务节点）后状态已接近落定，同样禁止驳回回退到申请态。
    if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
        throw new BaseException("已完成入住流程，不可驳回");
    }
    if (CheckIn.FlowStatus.SIGN.getCode().equals(checkIn.getFlowStatus())) {
        throw new BaseException("已进入签约办理，不可驳回");
    }
    checkIn.setFlowStatus(CheckIn.FlowStatus.APPLY.getCode());
    checkIn.setReviewInfo(null);
    checkInMapper.updateByPrimaryKeySelective(checkIn);
    // ...
}
```

**设计亮点**：
- ✅ **终态守卫**：已完成入住单禁止驳回
- ✅ **签约态守卫**：已进入签约办理的入住单禁止驳回

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 1.7 关闭入住申请（close）

**文件**：`CheckInServiceImpl.java:395-411`

**关键代码**：

```java
private void close(CheckIn checkIn) {
    // 修改点：必须先按老人ID查出入住配置并释放床位，再删除老人数据。
    // 原顺序先删老人，若删除级联清理了入住配置则床位永远无法释放（床位泄漏）。
    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
    if (ObjectUtil.isNotEmpty(checkInConfig)) {
        Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
        if (ObjectUtil.isNotEmpty(bedByNum)) {
            bedByNum.setBedStatus(0);
            bedMapper.updateBed(bedByNum);
        } else {
            log.warn("关闭入住申请时未找到床位, elderId={}, bedNo={}", checkIn.getElderId(), checkInConfig.getBedNo());
        }
    }
    elderService.deleteByPrimaryKey(checkIn.getElderId());
}
```

**设计亮点**：
- ✅ **顺序保护**：先释放床位再删除老人，避免床位泄漏

### 1.8 CAS 并发控制

**文件**：`CheckInServiceImpl.java:774-781`

```java
private void casFlowStatusOrThrow(CheckIn checkIn, Integer targetStatus) {
    int rows = checkInMapper.casFlowStatus(checkIn.getId(), checkIn.getFlowStatus(), targetStatus);
    if (rows == 0) {
        log.warn("入住审批并发拦截：流程状态已变更。checkInId={}, expectFlowStatus={}, targetFlowStatus={}",
                checkIn.getId(), checkIn.getFlowStatus(), targetStatus);
        throw new BaseException("该入住单已被其他人处理，请刷新后重试");
    }
}
```

**设计亮点**：
- ✅ **数据库行级 CAS**：`where flow_status = 期望值` 作为并发闸门
- ✅ **受影响行数为 0 时阻断**：防止状态回退

---

## 二、入住配置服务模块审计

### 2.1 入住配置服务概览

**文件**：`CheckInConfigServiceImpl.java`（195行）

**核心方法**：
- `findCurrentConfigByElderId` - 根据老人ID查询当前入住配置
- `checkIn` - 入住选择配置（选择床位/费用）
- `applyNursingLevel` - 评估定级联动

### 2.2 入住选择配置（checkIn）

**文件**：`CheckInConfigServiceImpl.java:76-146`

**业务逻辑**：

```
入住选择配置
    ↓
校验费用期限在入住期限内
    ↓
查询床位信息
    ↓
组装床位信息（楼层id:房间id:床位id:楼层名称:入住编码）
    ↓
新增/更新入住配置
    ↓
更新床位状态为占用
    ↓
更新老人床位数据
    ↓
更新入住单流程状态（CONFIG → SIGN）
    ↓
生成合同编号
    ↓
完成 Activiti 任务
```

**关键代码**：

```java
@Transactional(rollbackFor = Exception.class)
@Override
public int checkIn(CheckInConfigDto checkInConfigDto) {
    if (checkInConfigDto.getCheckInStartTime().isAfter(checkInConfigDto.getCostStartTime())
            || checkInConfigDto.getCheckInEndTime().isBefore(checkInConfigDto.getCostEndTime()))  {
        throw new BaseException("费用期限应该在入住期限内");
    }
    CheckInConfig checkInConfig = BeanUtil.toBean(checkInConfigDto, CheckInConfig.class);
    BedVo bedById = bedService.getBedById(checkInConfigDto.getBedId());
    checkInConfig.setBedNo(bedById.getBedNumber());
    // 组装床位信息，方便前端展示和回显 拼接规则：楼层id:房间id:床位id:楼层名称:入住编码
    checkInConfig.setRemark(checkInConfigDto.getFloorId() + ":" + checkInConfigDto.getRoomId()  + ":" + checkInConfigDto.getBedId()
            + ":" + checkInConfigDto.getFloorName()
            + ":" + checkInConfigDto.getCode());
    // ...
    bedById.setBedStatus(2);
    bedService.updateBed(bedDto);
    // ...
    checkIn.setFlowStatus(CheckIn.FlowStatus.SIGN.getCode());
    // ...
}
```

**设计亮点**：
- ✅ **事务指定 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **费用期限校验**：费用期限必须在入住期限内
- ✅ **床位状态更新**：占用状态（bedStatus=2）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **remark 字段拼接解析脆弱** | remark 格式变化导致崩溃 | 使用结构化字段替代 |

### 2.3 评估定级联动（applyNursingLevel）

**文件**：`CheckInConfigServiceImpl.java:175-194`

```java
@Transactional(rollbackFor = Exception.class)
@Override
public void applyNursingLevel(Long elderId, Long nursingLevelId) {
    if (ObjectUtil.isEmpty(elderId) || ObjectUtil.isEmpty(nursingLevelId)) {
        log.warn("评估定级联动跳过：参数缺失, elderId={}, nursingLevelId={}", elderId, nursingLevelId);
        return;
    }
    CheckInConfig exist = checkInConfigMapper.findCurrentConfigByElderId(elderId);
    if (ObjectUtil.isNotEmpty(exist)) {
        // 已存在配置：仅更新护理等级，保留其余字段（床位/费用等）
        exist.setNursingLevelId(nursingLevelId);
        checkInConfigMapper.updateByPrimaryKeySelective(exist);
    } else {
        // 预建最小配置：养老顾问后续补全床位、费用等信息
        CheckInConfig config = new CheckInConfig();
        config.setElderId(elderId);
        config.setNursingLevelId(nursingLevelId);
        checkInConfigMapper.insertSelective(config);
    }
}
```

**设计亮点**：
- ✅ **预建最小配置**：养老顾问后续补全床位/费用
- ✅ **保留已有配置**：仅更新护理等级，保留其余字段

---

## 三、退住服务模块审计

### 3.1 退住服务概览

**文件**：`RetreatServiceImpl.java`（~800行）

**7步审批流程**：

```
申请退住(APPLY=0)
    ↓
申请审批(APPLY_APPROVAL=1) - 护理组长
    ↓
解除合同(RESCISSION_CONTRACT=2) - 法务
    ↓
调整账单(RECONCILIATION_BILL=3) - 结算员
    ↓
账单审批(BILL_APPROVAL=4) - 结算组长
    ↓
退住审批(RETREAT_APPROVAL=5) - 副院长
    ↓
费用清算(BILL_SETTLEMENT=6) - 结算员
    ↓
退住完成(FINISHED)
```

### 3.2 退住申请（createRetreat）

**文件**：`RetreatServiceImpl.java:97-217`

**业务逻辑**：

```
退住申请
    ↓
校验是否已申请退住
    ↓
校验入住配置是否存在
    ↓
校验退住时间是否在费用期限内
    ↓
校验首月账单是否存在
    ↓
生成月度账单到退住日期
    ↓
关闭不在账单周期内的未支付账单
    ↓
新增/修改退住单
    ↓
修改老人状态为退住中
    ↓
启动/完成 Activiti 流程
    ↓
保存审核记录
```

**关键代码**：

```java
@Transactional
@Override
public ResponseResult createRetreat(Retreat retreat) {
    Long elderId = retreat.getElderId();
    Retreat dbRetreat = retreatMapper.selectByElderId(elderId);
    if (dbRetreat != null && retreat.getFlowStatus() == null) {
        return ResponseResult.error(dbRetreat.getName() + "已经发起了申请退住");
    }
    // 是否在入住期限内
    CheckInConfig currentConfigByElderId = checkInConfigService.findCurrentConfigByElderId(retreat.getElderId());
    if (ObjectUtil.isEmpty(currentConfigByElderId)) {
        return ResponseResult.error("未找到该老人的入住配置，无法发起退住");
    }
    if (currentConfigByElderId.getCostStartTime().isAfter(retreat.getCheckOutTime()) 
            || currentConfigByElderId.getCostEndTime().isBefore(retreat.getCheckOutTime())) {
        return ResponseResult.error("请在费用期限内发起退住申请");
    }
    Bill bill = billMapper.selectFirstByElder(elderId);
    if (ObjectUtil.isEmpty(bill) || StringUtils.isEmpty(bill.getBillMonth())) {
        return ResponseResult.error("该老人尚无账单数据，无法发起退住");
    }
    // 生成月度账单
    while (firstDayOfMonth.plusMonths(1).isBefore(retreat.getCheckOutTime())) {
        try {
            billService.createMonthBill(billDto);
        } catch (Exception e) {
            log.error("生成月度账单失败, elderId={}, billMonth={}", elderId, format, e);
        }
    }
    // 关闭不在账单周期内的未支付账单
    billMapper.delete(elderId, retreat.getCheckOutTime());
    // ...
    // 修改老人状态为退住中
    Elder elder = new Elder();
    elder.setId(retreat.getElderId());
    elder.setStatus(3);
    elderMapper.updateByPrimaryKeySelective(elder);
    // ...
}
```

**设计亮点**：
- ✅ **入住配置校验**：缺失时返回明确业务提示
- ✅ **费用期限校验**：退住时间必须在费用期限内
- ✅ **月度账单生成**：自动生成到退住日期的月度账单
- ✅ **异常记录**：月度账单生成失败记录日志

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **月度账单生成失败仅记录日志** | 账单缺失无感知 | 添加告警通知 |

### 3.3 退住审批流转（submitRetreat）

**文件**：`RetreatServiceImpl.java:446-665`

**业务逻辑**：

```
退住审批流转
    ↓
校验操作人身份
    ↓
校验退住单是否存在
    ↓
校验是否已完成退住
    ↓
按流程状态分支处理
    ↓
1: 护理组长审批 → CAS → 解除合同
    ↓
2: 法务解除合同 → 更新合同 → CAS → 调整账单
    ↓
3: 结算员调整账单 → 保存账单 → CAS → 账单审批
    ↓
4: 结算组长审批 → CAS → 退住审批
    ↓
5: 副院长审批 → CAS → 费用清算 → 触发退款 → 关闭账户
    ↓
6: 算清费用 → CAS 状态 → 关闭余额 → 释放床位 → 老人状态禁用
```

**关键代码（副院长审批分支 - 触发退款）**：

```java
// 审核状态为5，副院长审核
else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.RETREAT_APPROVAL.getCode())) {
    recoreVo.setOption("同意");
    recoreVo.setStep("院长审批-退住审批");
    recoreVo.setNextStep("结算处理-费用算清");
    recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_AUDIT);
    // CAS 幂等推进：本分支后续会触发真实退款+清算，
    // 必须先抢到状态，避免并发/重复提交造成重复退款资损
    casFlowStatusOrThrow(retreat, Retreat.FlowStatus.BILL_SETTLEMENT.getCode());

    // 停止老人合同
    contractMapper.updateStatusByElderId(retreat.getElderId(), 3);

    // 处理账单，应退&&转为余额
    RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreat.getId());
    if (retreatBill != null && StringUtils.isNotEmpty(retreatBill.getBillJson())) {
        RetreatBillVo billVo = JSONUtil.toBean(retreatBill.getBillJson(), RetreatBillVo.class);
        // 处理退款
        List<DueBack> dueBackList = billVo.getDueBackList();
        dueBackList.stream()
                .filter(x -> x.getType() == 1)
                .forEach(v -> {
                    TradingVo tradingVo = new TradingVo();
                    tradingVo.setTradingOrderNo(v.getTradingOrderNo());
                    tradingVo.setCreateType(2);
                    commonPayHandler.refundTrading(tradingVo);
                });
        // ...
        // 余额扣减金额：押金余额 - 欠费，负数记为 0（不反向补差）
        retreatClearingBillDto.setDepositDeductions(
                BillAmountCalc.depositDeductions(depositAmount, arrearsAmount));
        // 关闭账户，清空数据
        billService.retreatClearingBill(retreatClearingBillDto);
    }
}
```

**关键代码（算清费用分支 - 释放床位）**：

```java
// 审核状态为6，结算员算清费用
else if (retreat.getFlowStatus().equals(Retreat.FlowStatus.BILL_SETTLEMENT.getCode())) {
    recoreVo.setOption("同意");
    recoreVo.setStep("结算处理-费用算清");
    recoreVo.setNextStep("");
    recoreVo.setHandleType(AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);

    // 修改点：先用 CAS 抢占「已完成」状态，抢不到说明其他请求已完成算清，
    // 直接放弃本次，避免 balanceService.close 重复执行造成重复退款/重复关账。
    int finished = retreatMapper.casStatus(retreat.getId(), retreat.getStatus(),
            Retreat.Status.FINISHED.getCode());
    if (finished == 0) {
        log.warn("退住算清并发拦截：状态已变更，放弃本次处理。retreatId={}, expectStatus={}",
                retreat.getId(), retreat.getStatus());
        return ResponseResult.error("该退住单已被处理，请刷新后重试");
    }
    retreat.setStatus(Retreat.Status.FINISHED.getCode());

    RetreatBill retreatBill1 = retreatBillMapper.selectByRetreatId(retreat.getId());
    BigDecimal refundAmount = (retreatBill1 == null || retreatBill1.getRefundAmount() == null)
            ? BigDecimal.ZERO : retreatBill1.getRefundAmount();
    balanceService.close(retreat.getElderId(), refundAmount);

    // 老人状态改为禁用
    Elder elder = new Elder();
    elder.setId(retreat.getElderId());
    elder.setStatus(5);
    elderMapper.updateByPrimaryKeySelective(elder);

    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(retreat.getElderId());
    if (ObjectUtil.isNotEmpty(checkInConfig)) {
        Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
        if (ObjectUtil.isNotEmpty(bedByNum)) {
            bedByNum.setBedStatus(0);
            bedMapper.updateBed(bedByNum);
            elderMapper.clearBedNum(retreat.getElderId());
        } else {
            log.warn("退住结算未找到床位, elderId={}, bedNo={}", retreat.getElderId(), checkInConfig.getBedNo());
        }
    }
}
```

**设计亮点**：
- ✅ **CAS 幂等推进**：每步都 CAS 抢占状态，防止并发重复提交
- ✅ **退款前抢状态**：副院长审批分支先抢状态再退款，防止重复退款
- ✅ **算清费用 CAS**：用 casStatus 抢占「已完成」状态，防止重复关账
- ✅ **空值兜底**：押金/欠费为空时默认 0
- ✅ **床位缺失告警**：床位记录缺失时仅告警，不影响退住流程收尾
- ✅ **复用 BillAmountCalc**：押金扣减公式复用工具类

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 3.4 CAS 并发控制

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
- ✅ **数据库行级 CAS**：每步审批都 CAS 抢占状态
- ✅ **受影响行数为 0 时阻断**：防止重复操作

### 3.5 流程变量设置（setVariables）

**文件**：`RetreatServiceImpl.java:236-286`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **dept.getLeaderId() NPE 风险** | 部门不存在时 NPE | 添加空值判断 |

---

## 四、请假服务模块审计

### 4.1 请假服务概览

**文件**：`LeaveServiceImpl.java`（506行）

**3步审批流程**：

```
申请请假(APPLY=0)
    ↓
请假审批(NURSE_APPROVAL=1) - 护理组长
    ↓
请假完成(FINISHED)
```

### 4.2 请假申请（createLeave）

**文件**：`LeaveServiceImpl.java:74-173`

**业务逻辑**：

```
请假申请
    ↓
校验是否已在请假中
    ↓
换老人时恢复原老人在院状态
    ↓
新增/修改请假单
    ↓
修改老人状态为请假中
    ↓
启动/完成 Activiti 流程
```

**关键代码**：

```java
@Transactional(rollbackFor = Exception.class)
@Override
public ResponseResult createLeave(Leave leave) {
    Long elderId = leave.getElderId();
    Leave dbLeave = leaveMapper.selectByElderId(elderId);
    if (dbLeave != null && leave.getFlowStatus() == null) {
        return ResponseResult.error(dbLeave.getName() + "已发起请假申请");
    }
    if (ObjectUtil.isNotEmpty(leave.getTaskId())) {
        Leave oldLeave = leaveMapper.getLeaveByCode(leave.getLeaveCode());
        if (oldLeave == null) {
            log.warn("请假单不存在，无法修改, leaveCode={}", leave.getLeaveCode());
            return ResponseResult.error("请假单不存在或已被删除");
        }
        // 修改点2：换老人时，原代码只把「新老人」置为 1（在院），
        // 却没把「原老人」从请假中恢复为在院，导致原老人被永久卡在请假状态。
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
    }
    // ...
}
```

**设计亮点**：
- ✅ **事务指定 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **换老人状态恢复**：原老人恢复在院状态，避免永久卡在请假状态
- ✅ **空值保护**：oldLeave 为空时返回明确提示

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **请假时间冲突检测缺失** | 同一老人可重复请假 | 添加时间段重叠校验 |

### 4.3 请假审批（submitLeave）

**文件**：`LeaveServiceImpl.java:273-327`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 4.4 请假审核拒绝（auditReject）

**文件**：`LeaveServiceImpl.java:332-367`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 4.5 请假撤回（revocation）

**文件**：`LeaveServiceImpl.java:372-411`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 4.6 请假驳回（disapprove）

**文件**：`LeaveServiceImpl.java:416-444`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 4.7 请假撤销（cancel）

**文件**：`LeaveServiceImpl.java:449-484`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

---

## 五、合同服务模块审计

### 5.1 合同服务概览

**文件**：`ContractServiceImpl.java`（293行）

**核心方法**：
- `getById` - 根据id查询合同
- `sign` - 签约办理
- `update` - 更新合同
- `deleteById` - 删除合同
- `selectByPage` - 分页查询合同
- `listAllContracts` - 查询所有合同
- `updateBatchById` - 批量更新合同

### 5.2 签约办理（sign）

**文件**：`ContractServiceImpl.java:97-199`

**业务逻辑**：

```
签约办理
    ↓
校验入住单是否存在
    ↓
校验入住单是否已完成
    ↓
更新入住单状态为已完成
    ↓
更新老人状态为在院
    ↓
更新/创建余额记录（只更新押金）
    ↓
更新床位状态为占用
    ↓
插入合同记录
    ↓
生成首月账单
    ↓
生成护理任务
    ↓
完成 Activiti 任务
```

**关键代码**：

```java
@Transactional(rollbackFor = Exception.class)
@Override
public int sign(ContractDto contractDto) {
    Contract contract = new Contract();
    BeanUtils.copyProperties(contractDto, contract);
    CheckIn checkIn = checkInMapper.selectByPrimaryKey(contractDto.getCheckInId());
    if (ObjectUtil.isEmpty(checkIn)) {
        throw new BaseException("入住申请不存在，checkInId=" + contractDto.getCheckInId());
    }
    if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
        throw new BaseException("该老人已经完成入住办理");
    }
    checkIn.setStatus(CheckIn.Status.FINISHED.getCode());
    checkInMapper.updateByPrimaryKeySelective(checkIn);
    // ...
    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
    if (ObjectUtil.isEmpty(checkInConfig)) {
        throw new BaseException("未找到该老人的入住配置，无法签约");
    }
    // 修改点：原实现"先删后插"会把老人已有的预交款/欠费直接清零。
    // 现改为：已存在余额记录时只更新押金，不存在时才新建。
    Balance existBalance = balanceMapper.selectByElderId(elderDto.getId());
    if (ObjectUtil.isNotEmpty(existBalance)) {
        existBalance.setDepositAmount(checkInConfig.getDepositAmount());
        existBalance.setStatus(0);
        balanceMapper.updateByPrimaryKeySelective(existBalance);
    } else {
        Balance balance = new Balance();
        balance.setElderId(elderDto.getId());
        balance.setPrepaidBalance(BigDecimal.ZERO);
        balance.setArrearsAmount(BigDecimal.ZERO);
        balance.setStatus(0);
        balance.setDepositAmount(checkInConfig.getDepositAmount());
        balanceMapper.insert(balance);
    }
    // ...
    // 修改点：合同先落库再做账单/护理任务/流程流转。
    // 原实现把 insert 放在方法最后，一旦后续步骤抛异常，日志与外部调用会看到"已签约"的假象。
    int rows = contractMapper.insert(contract);
    // 生成首月账单
    BillDto billDto = new BillDto();
    billDto.setElderId(elderVo.getId());
    String format = LocalDateTimeUtil.format(checkInConfig.getCostStartTime(), "yyyy-MM");
    billDto.setBillMonth(format);
    billService.createMonthBill(billDto);
    // 生成护理任务
    nursingTaskService.createMonthTask(elderVo, contract.getSignDate(), null);
    // ...
}
```

**设计亮点**：
- ✅ **事务指定 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **余额记录保护**：已存在只更新押金，不存在才新建，避免预交款清零
- ✅ **合同先落库**：避免后续步骤异常导致"已签约"假象
- ✅ **空值保护**：入住单/入住配置/床位/老人信息缺失时拦截

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无** | — | — |

### 5.3 更新合同（update）

**文件**：`ContractServiceImpl.java:222-227`

**关键代码**：

```java
@Override
public int update(ContractDto contractDto) {
    Contract contract = new Contract();
    BeanUtils.copyProperties(contractDto, contract);
    return contractMapper.updateByPrimaryKey(contract);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无IDOR防护** | 越权修改他人合同 | 添加归属校验 |

### 5.4 删除合同（deleteById）

**文件**：`ContractServiceImpl.java:234-237`

**关键代码**：

```java
@Override
public int deleteById(Long id) {
    return contractMapper.deleteByPrimaryKey(id);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无IDOR防护** | 越权删除他人合同 | 添加归属校验 |
| 2 | **无关联校验** | 删除已签约合同导致数据不一致 | 添加关联校验或逻辑删除 |

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 入住服务7个事务方法未指定 rollbackFor（createCheckIn/review/submitCheckIn/auditReject/revocation/disapprove/cancel） | `CheckInServiceImpl.java` | 受检异常不回滚 |
| ⚠️ P2 | 退住服务3个事务方法未指定 rollbackFor（createRetreat/submitRetreat/auditReject） | `RetreatServiceImpl.java` | 受检异常不回滚 |
| ⚠️ P2 | 请假服务5个事务方法未指定 rollbackFor（submitLeave/auditReject/revocation/disapprove/cancel） | `LeaveServiceImpl.java` | 受检异常不回滚 |
| ⚠️ P2 | 合同更新无IDOR防护 | `ContractServiceImpl.java:222-227` | 越权修改 |
| ⚠️ P2 | 合同删除无IDOR防护、无关联校验 | `ContractServiceImpl.java:234-237` | 越权删除 |
| ⚠️ P2 | 请假时间冲突检测缺失 | `LeaveServiceImpl.java` | 重复请假 |
| ⚠️ P2 | 退住流程变量设置 dept.getLeaderId() NPE 风险 | `RetreatServiceImpl.java:249-252` | 系统崩溃 |
| ⚠️ P2 | 入住配置 remark 字段拼接解析脆弱 | `CheckInConfigServiceImpl.java:90-93` | 系统崩溃 |
| ⚠️ P2 | 评估定级异常仅记录日志不告警 | `CheckInServiceImpl.java:616-660` | 定级失败无感知 |
| ⚠️ P2 | 退住月度账单生成失败仅记录日志不告警 | `RetreatServiceImpl.java:146-150` | 账单缺失无感知 |
| — | 入住/退住/请假流程已集成 Activiti 工作流引擎 | `CheckInServiceImpl`/`RetreatServiceImpl`/`LeaveServiceImpl` | ✅ 流程规范化 |
| — | 评估自动定级联动已实现 | `CheckInServiceImpl.java:616-660` | ✅ 业务自动化 |
| ✅ 通过 | CAS 并发控制（入住/退住审批每步都 CAS 抢占状态） | `CheckInServiceImpl`/`RetreatServiceImpl` | ✅ 并发安全 |
| ✅ 通过 | 状态撤回/驳回守卫（终态校验、初始态校验） | `CheckInServiceImpl`/`RetreatServiceImpl` | ✅ 状态机安全 |
| ✅ 通过 | 评估自动定级交叉校验（总分反算与前端等级校验） | `CheckInServiceImpl.java:628-643` | ✅ 数据一致性 |
| ✅ 通过 | 合同签约先落库后做账单/护理任务 | `ContractServiceImpl.java:174` | ✅ 数据一致性 |
| ✅ 通过 | 余额记录保护（已存在只更新押金，不存在才新建） | `ContractServiceImpl.java:136-149` | ✅ 资金安全 |
| ✅ 通过 | 请假换老人状态恢复 | `LeaveServiceImpl.java:97-108` | ✅ 数据一致性 |
| ✅ 通过 | 退住算清费用 CAS 抢占已完成状态 | `RetreatServiceImpl.java:620-626` | ✅ 并发安全 |
| ✅ 通过 | 退住退款前抢状态防止重复退款 | `RetreatServiceImpl.java:559` | ✅ 资金安全 |
| ✅ 通过 | 关闭入住申请顺序保护（先释放床位再删除老人） | `CheckInServiceImpl.java:395-411` | ✅ 数据一致性 |
| ✅ 通过 | 退住床位缺失告警不影响流程收尾 | `RetreatServiceImpl.java:646-651` | ✅ 容错性 |

### 6.2 入住/退住/请假/合同检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **入住申请** | ⚠️ 部分 | 防空处理完善，但事务未指定 rollbackFor |
| **入住评估** | ✅ 通过 | CAS 并发控制、评估自动定级联动、交叉校验 |
| **院长审批** | ⚠️ 部分 | CAS 并发控制，但事务未指定 rollbackFor |
| **入住配置** | ✅ 部分 | 事务完善，但 remark 解析脆弱 |
| **签约办理** | ✅ 通过 | 合同先落库、余额记录保护、空值防御 |
| **入住撤回** | ✅ 通过 | 终态守卫、初始态守卫 |
| **入住驳回** | ✅ 通过 | 终态守卫、签约态守卫 |
| **退住申请** | ⚠️ 部分 | 校验完善，但事务未指定 rollbackFor、月度账单生成失败仅记录日志 |
| **退住审批流转** | ⚠️ 部分 | CAS 幂等推进优秀，但事务未指定 rollbackFor |
| **退住退款** | ✅ 通过 | 退款前抢状态防止重复退款 |
| **退住算清** | ✅ 通过 | CAS 抢占已完成状态、床位缺失告警 |
| **请假申请** | ⚠️ 部分 | 事务完善、换老人状态恢复，但时间冲突检测缺失 |
| **请假审批** | ⚠️ 部分 | 事务未指定 rollbackFor |
| **合同签约** | ✅ 通过 | 合同先落库、余额记录保护 |
| **合同更新** | ❌ 失败 | 无IDOR防护 |
| **合同删除** | ❌ 失败 | 无IDOR防护、无关联校验 |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **入住服务事务统一指定 rollbackFor**：7个方法改为 `@Transactional(rollbackFor = Exception.class)`
- [ ] **退住服务事务统一指定 rollbackFor**：3个方法改为 `@Transactional(rollbackFor = Exception.class)`
- [ ] **请假服务事务统一指定 rollbackFor**：5个方法改为 `@Transactional(rollbackFor = Exception.class)`
- [ ] **合同更新/删除添加IDOR防护**：防止越权操作

### 7.2 短期（1-2 周）

- [ ] **请假时间冲突检测**：同一老人不可重复请假
- [ ] **退住流程变量设置添加空值保护**：dept.getLeaderId() NPE 风险
- [ ] **入住配置 remark 使用结构化字段**：避免格式变化导致崩溃
- [ ] **评估定级异常添加告警通知**：定级失败时通知运维
- [ ] **退住月度账单生成失败添加告警通知**：账单缺失时通知运维

### 7.3 中期（1-2 月）

- [ ] **合同删除添加关联校验**：删除前检查是否有关联入住单
- [ ] **Activiti 流程变量类型安全**：使用常量替代魔法数字
- [ ] **入住/退住/请假流程状态机文档化**：绘制状态流转图

### 7.4 长期（2-3 月）

- [ ] **引入流程监控面板**：实时监控入住/退住/请假流程状态
- [ ] **引入流程超时告警**：流程节点超时未处理时告警
- [ ] **引入流程统计报表**：统计各环节处理时长、通过率

---

## 八、附录：核心业务流程状态机

### 8.1 入住流程状态机

```
申请入住(APPLY=0)
    ↓ createCheckIn / review / disapprove
入住评估(REVIEW=1)
    ↓ review (CAS → APPROVAL)
入住审批(APPROVAL=2)
    ↓ submitCheckIn (CAS → CONFIG) / auditReject / disapprove
入住配置(CONFIG=3)
    ↓ checkIn (CONFIG → SIGN) / revocation
签约办理(SIGN=4)
    ↓ sign (FINISHED) / revocation / disapprove(禁止)
入住完成(FINISHED)
```

### 8.2 退住流程状态机

```
申请退住(APPLY=0)
    ↓ createRetreat
申请审批(APPLY_APPROVAL=1)
    ↓ submitRetreat (CAS → RESCISSION_CONTRACT) / auditReject
解除合同(RESCISSION_CONTRACT=2)
    ↓ submitRetreat (CAS → RECONCILIATION_BILL)
调整账单(RECONCILIATION_BILL=3)
    ↓ submitRetreat (CAS → BILL_APPROVAL)
账单审批(BILL_APPROVAL=4)
    ↓ submitRetreat (CAS → RETREAT_APPROVAL) / auditReject
退住审批(RETREAT_APPROVAL=5)
    ↓ submitRetreat (CAS → BILL_SETTLEMENT) / auditReject
费用清算(BILL_SETTLEMENT=6)
    ↓ submitRetreat (CAS → FINISHED)
退住完成(FINISHED)
```

### 8.3 请假流程状态机

```
申请请假(APPLY=0)
    ↓ createLeave
请假审批(NURSE_APPROVAL=1)
    ↓ submitLeave (FINISHED) / auditReject / revocation / disapprove
请假完成(FINISHED)
```

---

_本轮审查方式：入住申请全流程审计（6步Activiti审批、CAS并发控制、评估自动定级联动）、入住配置全流程审计（床位选择、费用配置、remark拼接解析）、退住申请全流程审计（7步Activiti审批、月度账单生成、CAS幂等推进）、请假管理全流程审计（3步Activiti审批、换老人状态恢复）、合同签约全流程审计（余额记录保护、合同先落库）、状态机守卫审计（终态校验、初始态校验）。_
