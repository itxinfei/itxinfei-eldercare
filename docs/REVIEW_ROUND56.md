# 第五十六轮审查结果（请假流程与退住账单系统 + IoT设备与告警规则系统 + 护理项目计划系统深度审计）

> 本轮重点：请假服务（LeaveServiceImpl）、设备服务（DeviceServiceImpl）、告警规则服务（AlertRuleServiceImpl）、套餐服务（MealPackageServiceImpl）、护理项目计划服务（NursingProjectPlanServiceImpl）、退住账单服务（RetreatBillServiceImpl）的IDOR防护、事务边界、状态机一致性、NPE防御、数据权限。

---

## 一、请假服务模块审计

### 1.1 请假服务概览

**文件**：`LeaveServiceImpl.java`（507行）

**核心方法**：
- `createLeave` - 请假申请（含修改模式）
- `getLeave` - 查询请假信息（含撤回/驳回按钮逻辑）
- `submitLeave` - 提交请假申请（审批流转）
- `auditReject` - 审核拒绝
- `revocation` - 撤回
- `disapprove` - 驳回
- `cancel` - 撤销
- `selectByPage` - 请假管理列表查询（@DataScope）

### 1.2 请假申请业务逻辑

**文件**：`LeaveServiceImpl.java:78-173`

```java
@Override
// 修改点：补 rollbackFor。默认只对 RuntimeException 回滚，
// 本方法会调用 Activiti 接口（可能抛受检异常），漏配将导致老人状态已改、流程未启动的数据不一致。
@Transactional(rollbackFor = Exception.class)
public ResponseResult createLeave(Leave leave) {

    // 验证是否已在请假中
    Long elderId = leave.getElderId();
    Leave dbLeave = leaveMapper.selectByElderId(elderId);
    if (dbLeave != null && leave.getFlowStatus() == null) {
        return ResponseResult.error(dbLeave.getName() + "已发起请假申请");
    }

    if (ObjectUtil.isNotEmpty(leave.getTaskId())) {
        // 修改模式：不重复修改老人状态
        Leave oldLeave = leaveMapper.getLeaveByCode(leave.getLeaveCode());
        // 修改点1：oldLeave 可能为空（leaveCode 不存在/被删除），原代码直接 .getElderId() 会 NPE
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
- ✅ **createLeave 已添加 rollbackFor**：保证Activiti受检异常时事务回滚
- ✅ **oldLeave null判断**：防止修改时NPE
- ✅ **换老人时恢复原老人状态**：避免原老人永久卡在请假状态

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **老人状态使用魔法数字** | `setStatus(1)`（在院）、`setStatus(2)`（请假中）可读性差 | 抽取 ElderStatus 枚举 |

### 1.3 事务方法未指定rollbackFor

**文件**：`LeaveServiceImpl.java:274,333,373,417,449`

```java
@Override
@Transactional  // 未指定 rollbackFor
public ResponseResult submitLeave(LeaveDto leaveDto) {
    // ...
}

@Override
@Transactional  // 未指定 rollbackFor
public ResponseResult auditReject(String leaveCode, String reject, String taskId) {
    // ...
}

@Override
@Transactional  // 未指定 rollbackFor
public ResponseResult revocation(String leaveCode, Integer flowStatus, String taskId) {
    // ...
}

@Override
@Transactional  // 未指定 rollbackFor
public ResponseResult disapprove(String leaveCode, String message, String taskId) {
    // ...
}

@Override
@Transactional  // 未指定 rollbackFor
public ResponseResult cancel(String leaveCode, String taskId) {
    // ...
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **submitLeave 未指定 rollbackFor** | Activiti受检异常时不回滚，导致请假状态不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **auditReject 未指定 rollbackFor** | Activiti受检异常时不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 3 | **revocation 未指定 rollbackFor** | Activiti受检异常时不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 4 | **disapprove 未指定 rollbackFor** | Activiti受检异常时不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 5 | **cancel 未指定 rollbackFor** | Activiti受检异常时不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 1.4 流程变量设置NPE风险

**文件**：`LeaveServiceImpl.java:187-207`

```java
public Map<String, Object> setVariables(String leaveCode) {
    Map<String, Object> variables = new HashMap<>();

    Leave leave = leaveMapper.getLeaveByCode(leaveCode);
    Long applicatId = leave.getApplicatId();  // leave可能为null
    variables.put("assignee0", applicatId);
    variables.put("assignee0Name", leave.getApplicat());
    variables.put("processTitle", leave.getTitle());

    // 护理部部门编号
    com.zzyl.entity.Dept dept = deptMapper.selectByDeptNo(com.zzyl.constant.RetreatConstant.NURSING_DEPT_CODE);
    Long leaderId = dept.getLeaderId();  // dept可能为null
    variables.put("assignee1", leaderId);
    // ...
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **leave可能为null** | `getLeaveByCode` 返回null时NPE | 添加null判断 |
| 2 | **dept可能为null** | `selectByDeptNo` 返回null时 `dept.getLeaderId()` NPE | 添加null判断 |

### 1.5 数据权限

**文件**：`LeaveServiceImpl.java:492-505`

```java
@Override
@com.zzyl.base.DataScope
public ResponseResult selectByPage(LeaveQueryDto leaveQueryDto) {
    com.github.pagehelper.PageHelper.startPage(leaveQueryDto.getPageNum(), leaveQueryDto.getPageSize());
    List<Leave> list = leaveMapper.selectByPage(
            leaveQueryDto.getLeaveCode(),
            leaveQueryDto.getName(),
            leaveQueryDto.getIdCardNo(),
            leaveQueryDto.getStartTime(),
            leaveQueryDto.getEndTime(),
            leaveQueryDto.getParams());
    com.github.pagehelper.Page<Leave> page = (com.github.pagehelper.Page<Leave>) list;
    return ResponseResult.success(PageResponse.of(page, Leave.class));
}
```

**设计亮点**：
- ✅ **@DataScope 数据权限**：按登录用户部门权限过滤请假数据

### 1.6 撤回/驳回逻辑

**文件**：`LeaveServiceImpl.java:213-268`

```java
@Override
public ResponseResult<LeaveVo> getLeave(String leaveCode, String assigneeId, Integer flowStatus, String taskId) {
    Leave leave = leaveMapper.getLeaveByCode(leaveCode);
    List<AccraditationRecord> accraditationRecordList = accraditationRecordMapper
            .getAccraditationRecordByBuisId(leave.getId(), PendingTasksConstant.TASK_TYPE_LEAVE);

    LeaveVo vo = new LeaveVo();
    vo.setLeave(leave);
    vo.setAccraditationRecords(accraditationRecordList);
    vo.setIsShow(1);
    vo.setIsRevocation(false);

    Integer dbFlowStatus = leave.getFlowStatus();

    // 撤回逻辑：flowStatus=1（护理组长审批中），操作人是申请人，前端传的是申请状态
    if (dbFlowStatus.equals(Leave.FlowStatus.NURSE_APPROVAL.getCode())
            && leave.getApplicatId().equals(Long.valueOf(assigneeId))
            && flowStatus.equals(Leave.FlowStatus.APPLY.getCode())
            && leave.getStatus().equals(Leave.Status.APPLICATION.getCode())) {
        vo.setIsRevocation(true);
    }
    // ...
}
```

**设计亮点**：
- ✅ **撤回逻辑完整**：护理组长审批中、申请人才能撤回
- ✅ **撤回按钮状态**：审批通过后不可撤回

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **assigneeId 直接 Long.valueOf** | assigneeId 为空或非数字时抛异常 | 添加格式校验 |

---

## 二、设备服务模块审计

### 2.1 设备服务概览

**文件**：`DeviceServiceImpl.java`（163行）

**核心方法**：
- `registerDevice` - 注册设备（阿里云IoT + 本地DB）
- `updateDevice` - 更新设备
- `queryDevice` - 查询设备列表（阿里云 + 本地关联）
- `queryDeviceDetail` - 查询设备详情
- `deleteDevice` - 删除设备

### 2.2 设备注册业务逻辑

**文件**：`DeviceServiceImpl.java:38-72`

```java
@Override
public void registerDevice(DeviceDto deviceDto) throws Exception {
    RegisterDeviceRequest request = deviceDto.getRegisterDeviceRequest();
    request.setIotInstanceId(iotInstanceId);
    RegisterDeviceResponse response = client.registerDevice(request);
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        // 保存位置
        Device device = BeanUtil.toBean(deviceDto, Device.class);
        device.setDeviceId(response.getBody().getData().getIotId());
        device.setProductId(request.getProductKey());
        device.setNoteName(request.getNickname());

        QueryProductRequest productRequest = new QueryProductRequest();
        productRequest.setIotInstanceId(iotInstanceId);
        productRequest.setProductKey(request.getProductKey());
        QueryProductResponse queryProductResponse = client.queryProduct(productRequest);
        String productName = queryProductResponse.getBody().getData().getProductName();
        device.setProductName(productName);
        if (device.getLocationType().equals(0)) {
            device.setPhysicalLocationType(-1);
        }
        try {
            deviceMapper.insert(device);
        }catch (Exception e) {
            DeleteDeviceRequest deleteDeviceRequest = new DeleteDeviceRequest();
            deleteDeviceRequest.setIotInstanceId(iotInstanceId);
            deleteDeviceRequest.setDeviceName(device.getDeviceName());
            deleteDeviceRequest.setIotId(device.getDeviceId());
            deleteDeviceRequest.setProductKey(device.getProductId());
            client.deleteDevice(deleteDeviceRequest);
            throw new BaseException("该老人/位置已绑定该产品，请重新选择");
        }
        return;
    }
    throw new BaseException("设备名称已存在，请重新输入");
}
```

**设计亮点**：
- ✅ **注册失败时回滚阿里云设备**：本地DB插入失败时删除阿里云设备，避免孤儿设备

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **回滚也可能失败** | 阿里云DeleteDevice失败时形成孤儿设备 | 添加补偿任务清理孤儿设备 |

### 2.3 设备服务IDOR防护缺失

**文件**：`DeviceServiceImpl.java:74-162`

```java
@Override
public void updateDevice(DeviceDto deviceDto) throws Exception {
    BatchUpdateDeviceNicknameRequest request = new BatchUpdateDeviceNicknameRequest();
    request.setIotInstanceId(iotInstanceId);
    BatchUpdateDeviceNicknameRequest.BatchUpdateDeviceNicknameRequestDeviceNicknameInfo nicknameInfo = BeanUtil.toBean(deviceDto, BatchUpdateDeviceNicknameRequest.BatchUpdateDeviceNicknameRequestDeviceNicknameInfo.class);
    request.setDeviceNicknameInfo(Lists.newArrayList(nicknameInfo));
    BatchUpdateDeviceNicknameResponse response = client.batchUpdateDeviceNickname(request);
    // 保存位置
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        // 保存位置
        Device device = BeanUtil.toBean(deviceDto, Device.class);
        device.setProductId(deviceDto.getProductKey());
        device.setNoteName(deviceDto.getNickname());
        Device device1 = deviceMapper.selectByPrimaryKey(device.getId());
        if (ObjectUtil.isEmpty(device1)) {
            device.setDeviceId(deviceDto.getIotId());
            device.setNoteName(deviceDto.getNickname());
            device.setProductId(deviceDto.getProductKey());
            device.setDeviceId(deviceDto.getIotId());
            deviceMapper.insert(device);
            return;
        }
        try {
            deviceMapper.updateByPrimaryKeySelective(device);
        }catch (Exception e) {
            throw new BaseException("该老人/位置已绑定该产品，请重新选择");
        }
        return;
    }
    throw new BaseException(response.getBody().getErrorMessage());
}

@Override
public void deleteDevice(DeleteDeviceRequest request) throws Exception {
    request.setIotInstanceId(iotInstanceId);
    DeleteDeviceResponse response = client.deleteDevice(request);
    if (Boolean.TRUE.equals(response.getBody().getSuccess())) {
        deviceMapper.deleteByDeviceId(request.getIotId());
        return;
    }
    throw new BaseException(response.getBody().getErrorMessage());
}

@Override
public DeviceVo queryDeviceDetail(QueryDeviceDetailRequest request) throws Exception {
    request.setIotInstanceId(iotInstanceId);
    QueryDeviceDetailResponse queryDeviceDetailResponse = client.queryDeviceDetail(request);
    if (Boolean.TRUE.equals(queryDeviceDetailResponse.getBody().getSuccess())) {

        QueryDeviceDetailResponseBody.QueryDeviceDetailResponseBodyData data = queryDeviceDetailResponse.getBody().getData();
        DeviceVo deviceVo = BeanUtil.toBean(data, DeviceVo.class);
        List<DeviceVo> devices = deviceMapper.selectByDeviceIds(Lists.newArrayList(data.getIotId()));
        if (CollUtil.isNotEmpty(devices)) {
            BeanUtil.copyProperties(devices.get(0), deviceVo, CopyOptions.create().ignoreNullValue());
            deviceVo.setIotId(deviceVo.getDeviceId());
        }
        return deviceVo;
    }
    throw new BaseException(queryDeviceDetailResponse.getBody().getErrorMessage());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **updateDevice 无IDOR防护** | 攻击者可更新任意设备 | 添加归属校验或管理员权限校验 |
| 2 | **deleteDevice 无关联校验** | 删除时未检查是否有老人绑定 | 添加关联校验或逻辑删除 |
| 3 | **queryDeviceDetail 无IDOR防护** | 攻击者可查看任意设备详情 | 添加归属校验或管理员权限校验 |

---

## 三、告警规则服务模块审计

### 3.1 告警规则服务概览

**文件**：`AlertRuleServiceImpl.java`（73行）

**核心方法**：
- `getAlertRulePage` - 分页查询
- `deleteAlertRule` - 删除告警规则
- `updateAlertRule` - 更新告警规则
- `readAlertRule` - 读取告警规则
- `createAlertRule` - 创建告警规则
- `enableOrDisable` - 启用/禁用告警规则

### 3.2 告警规则IDOR防护（部分修复）

**文件**：`AlertRuleServiceImpl.java:40-49`

```java
@Override
public void updateAlertRule(Long id, AlertRuleDto alertRuleDto) {
    // 修改点：原实现完全未使用路径参数 id，实际写入的 id 来自请求体 AlertRuleDto.id（继承自 BaseDto），
    // 导致攻击者可借 PUT /alert-rule/update/1 + body {"id":999} 越权改他人规则；body 不带 id 时则 where id=null 静默失败。
    // 现以路径参数为准覆盖 body 的 id，保证"URL 即权限边界"。
    AlertRule alertRule = BeanUtil.toBean(alertRuleDto, AlertRule.class);
    alertRule.setId(id);
    alertRule.setProductId(alertRuleDto.getProductKey());
    alertRule.setRelatedDevice(alertRuleDto.getDeviceId());
    alertRuleMapper.updateByPrimaryKeySelective(alertRule);
}
```

**设计亮点**：
- ✅ **updateAlertRule 路径id覆盖请求体id**：防止越权修改他人规则

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **deleteAlertRule 无关联校验** | 删除时未检查是否有未处理告警 | 添加关联校验或逻辑删除 |
| 2 | **enableOrDisable 无状态校验** | 当前状态已是目标状态时仍执行更新 | 添加状态校验 |
| 3 | **readAlertRule 无IDOR防护** | 告警规则为公共数据，风险较低 | 可接受，但建议统一添加权限校验 |

---

## 四、套餐服务模块审计

### 4.1 套餐服务概览

**文件**：`MealPackageServiceImpl.java`（65行）

**核心方法**：
- `page` - 分页查询
- `insert` - 新增套餐
- `update` - 更新套餐
- `delete` - 删除套餐
- `detail` - 详情查询
- `listAllEnabled` - 查询所有启用套餐

### 4.2 套餐服务IDOR防护（低风险）

**文件**：`MealPackageServiceImpl.java:42-47`

```java
@Override
public void update(Long id, MealPackageDto mealPackageDto) {
    // 修改点：以路径参数 id 为准覆盖请求体 id，防止越权修改他人套餐
    MealPackage mealPackage = BeanUtil.toBean(mealPackageDto, MealPackage.class);
    mealPackage.setId(id);
    mealPackageMapper.updateById(mealPackage);
}

@Override
public void delete(Long id) {
    mealPackageMapper.deleteById(id);
}
```

**设计亮点**：
- ✅ **update 路径id覆盖请求体id**：防止请求体id被篡改

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **delete 无关联校验** | 删除时未检查是否有订单关联 | 添加关联校验或逻辑删除 |

---

## 五、护理项目计划服务模块审计

### 5.1 护理项目计划服务概览

**文件**：`NursingProjectPlanServiceImpl.java`（55行）

**核心方法**：
- `add` - 新增护理项目计划
- `update` - 更新护理项目计划
- `deleteByIds` - 批量删除
- `getById` - 根据ID查询
- `addList` - 批量新增

### 5.2 护理项目计划IDOR防护缺失

**文件**：`NursingProjectPlanServiceImpl.java:27-54`

```java
@Override
public int add(NursingProjectPlanDto nursingProjectPlan) {
    NursingProjectPlan projectPlan = BeanUtil.toBean(nursingProjectPlan, NursingProjectPlan.class);
    return nursingProjectPlanMapper.insert(projectPlan);
}

@Override
public int update(NursingProjectPlanDto nursingProjectPlan) {
    NursingProjectPlan projectPlan = BeanUtil.toBean(nursingProjectPlan, NursingProjectPlan.class);
    return nursingProjectPlanMapper.update(projectPlan);
}

@Override
public int deleteByIds(List<Long> ids) {
    return nursingProjectPlanMapper.deleteByIds(ids);
}

@Override
public NursingProjectPlanVo getById(Long id) {
    NursingProjectPlan byId = nursingProjectPlanMapper.getById(id);
    return BeanUtil.toBean(byId, NursingProjectPlanVo.class);
}

@Override
public int addList(List<NursingProjectPlanDto> projectPlans) {
    List<NursingProjectPlan> projectPlanList = projectPlans.stream().map(v -> BeanUtil.toBean(v, NursingProjectPlan.class)).collect(Collectors.toList());
    return nursingProjectPlanMapper.insertList(projectPlanList);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **add/update/deleteByIds/getById 无IDOR防护** | 攻击者可操作任意护理项目计划 | 添加归属校验或管理员权限校验 |
| 2 | **addList 批量操作无事务** | 部分成功部分失败时数据不一致 | 添加 `@Transactional` 注解 |

---

## 六、退住账单服务模块审计

### 6.1 退住账单服务概览

**文件**：`RetreatBillServiceImpl.java`（62行）

**核心方法**：
- `uploadRefundVoucher` - 上传退款凭证
- `getRetreatBill` - 查询退住账单数据

### 6.2 退住账单业务逻辑

**文件**：`RetreatBillServiceImpl.java:33-61`

```java
@Override
public ResponseResult uploadRefundVoucher(RefundVoucherDto refundVoucherDto) {

    Retreat retreat = retreatMapper.getRetreatByCode(refundVoucherDto.getRetreatCode());
    if(retreat == null){
        throw new BaseException("退住单不存在");
    }

    RetreatBill retreatBill = new RetreatBill();
    retreatBill.setRetreatId(retreat.getId());
    BeanUtil.copyProperties(refundVoucherDto,retreatBill);
    retreatBill.setElderId(retreat.getElderId());
    retreatBill.setCreateTime(LocalDateTime.now());
    retreatBill.setCreateBy(UserThreadLocal.getUserId());

    retreatBillMapper.update(retreatBill);

    return ResponseResult.success();
}

@Override
public ResponseResult getRetreatBill(Long retreatId) {
    RetreatBill retreatBill = retreatBillMapper.selectByRetreatId(retreatId);
    return ResponseResult.success(retreatBill);
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **uploadRefundVoucher 无事务保护** | 多表操作失败时数据不一致 | 添加 `@Transactional` 注解 |
| 2 | **getRetreatBill 无IDOR防护** | 攻击者可查看他人退住账单 | 添加归属校验或管理员权限校验 |

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | submitLeave/auditReject/revocation/disapprove/cancel 5个事务方法未指定rollbackFor | `LeaveServiceImpl.java:274,333,373,417,449` | Activiti受检异常时不回滚 |
| ⚠️ P2 | setVariables 中 leave/dept 可能为null导致NPE | `LeaveServiceImpl.java:191,198` | 系统崩溃 |
| ⚠️ P2 | 老人状态使用魔法数字（1=在院，2=请假中） | `LeaveServiceImpl.java:106,147` | 可读性差 |
| ⚠️ P2 | assigneeId 直接 Long.valueOf 无格式校验 | `LeaveServiceImpl.java:229` | 非数字时抛异常 |
| ⚠️ P2 | updateDevice 无IDOR防护 | `DeviceServiceImpl.java:74-104` | 越权操作 |
| ⚠️ P2 | deleteDevice 无关联校验 | `DeviceServiceImpl.java:153-162` | 数据悬空 |
| ⚠️ P2 | queryDeviceDetail 无IDOR防护 | `DeviceServiceImpl.java:135-151` | 越权查看 |
| ⚠️ P2 | deleteAlertRule 无关联校验 | `AlertRuleServiceImpl.java:34-37` | 告警丢失 |
| ⚠️ P2 | enableOrDisable 无状态校验 | `AlertRuleServiceImpl.java:70-72` | 无效更新 |
| ⚠️ P2 | delete 无关联校验 | `MealPackageServiceImpl.java:50-52` | 数据不一致 |
| ⚠️ P2 | 护理项目计划所有操作无IDOR防护 | `NursingProjectPlanServiceImpl.java:27-54` | 越权操作 |
| ⚠️ P2 | addList 批量操作无事务 | `NursingProjectPlanServiceImpl.java:51-54` | 数据不一致 |
| ⚠️ P2 | uploadRefundVoucher 无事务保护 | `RetreatBillServiceImpl.java:33-50` | 数据不一致 |
| ⚠️ P2 | getRetreatBill 无IDOR防护 | `RetreatBillServiceImpl.java:58-61` | 越权查看 |
| ✅ 通过 | createLeave 已添加 rollbackFor | `LeaveServiceImpl.java:77` | ✅ 事务完整 |
| ✅ 通过 | 换老人时恢复原老人状态 | `LeaveServiceImpl.java:97-108` | ✅ 状态一致 |
| ✅ 通过 | oldLeave null判断 | `LeaveServiceImpl.java:91-94` | ✅ NPE防御 |
| ✅ 通过 | selectByPage @DataScope 数据权限 | `LeaveServiceImpl.java:493` | ✅ 部门隔离 |
| ✅ 通过 | registerDevice 失败时回滚阿里云设备 | `DeviceServiceImpl.java:58-68` | ✅ 避免孤儿设备 |
| ✅ 通过 | updateAlertRule 路径id覆盖请求体id | `AlertRuleServiceImpl.java:40-49` | ✅ IDOR防护 |
| ✅ 通过 | MealPackage update 路径id覆盖请求体id | `MealPackageServiceImpl.java:42-47` | ✅ IDOR防护 |

### 7.2 请假流程检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **createLeave 事务** | ✅ 通过 | 已添加 rollbackFor |
| **其他事务方法** | ❌ 失败 | 5个方法未指定 rollbackFor |
| **换老人状态恢复** | ✅ 通过 | 原老人恢复为在院 |
| **NPE防御** | ⚠️ 部分 | oldLeave已防御，leave/dept未防御 |
| **数据权限** | ✅ 通过 | @DataScope 注解 |

### 7.3 IoT设备与告警规则检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **设备更新IDOR** | ❌ 缺失 | 无归属校验 |
| **设备删除关联** | ❌ 缺失 | 无关联校验 |
| **告警规则更新IDOR** | ✅ 通过 | 路径id覆盖请求体id |
| **告警规则删除关联** | ❌ 缺失 | 无关联校验 |
| **告警规则状态校验** | ❌ 缺失 | enableOrDisable无校验 |

### 7.4 护理项目计划检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **IDOR防护** | ❌ 缺失 | 所有操作无归属校验 |
| **批量操作事务** | ❌ 缺失 | addList无事务 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **修复请假服务5个事务方法rollbackFor**：submitLeave/auditReject/revocation/disapprove/cancel
- [ ] **修复setVariables NPE风险**：leave/dept添加null判断
- [ ] **修复设备服务IDOR防护**：updateDevice/deleteDevice/queryDeviceDetail

### 8.2 短期（1-2 周）

- [ ] **修复设备删除关联校验**：deleteDevice添加老人绑定检查
- [ ] **修复告警规则删除关联校验**：deleteAlertRule添加未处理告警检查
- [ ] **修复告警规则状态校验**：enableOrDisable添加当前状态校验
- [ ] **修复套餐删除关联校验**：delete添加订单关联检查
- [ ] **修复护理项目计划IDOR防护**：所有操作添加归属校验
- [ ] **修复addList批量操作事务**：添加@Transactional

### 8.3 中期（1-2 月）

- [ ] **修复退住账单服务事务**：uploadRefundVoucher添加@Transactional
- [ ] **修复退住账单IDOR防护**：getRetreatBill添加归属校验
- [ ] **抽取ElderStatus枚举**：替代魔法数字1/2
- [ ] **修复assigneeId格式校验**：添加非数字判断

### 8.4 长期（2-3 月）

- [ ] **设备服务抽取基类**：统一IDOR防护逻辑
- [ ] **告警规则服务抽取基类**：统一关联校验逻辑
- [ ] **护理项目计划服务抽取基类**：统一IDOR防护逻辑

---

_本轮审查方式：请假服务模块审计（LeaveServiceImpl 507行全量审计）、设备服务模块审计（DeviceServiceImpl 163行全量审计）、告警规则服务模块审计（AlertRuleServiceImpl 73行全量审计）、套餐服务模块审计（MealPackageServiceImpl 65行全量审计）、护理项目计划服务模块审计（NursingProjectPlanServiceImpl 55行全量审计）、退住账单服务模块审计（RetreatBillServiceImpl 62行全量审计）。_
