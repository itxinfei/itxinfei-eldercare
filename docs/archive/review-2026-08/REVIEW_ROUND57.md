# 第五十七轮审查结果（Activiti工作流与审批模块 + 房间类型管理深度审计）

> 本轮重点：Activiti 流程引擎公共服务（ActFlowCommServiceImpl 691 行）、退住审批服务（RetreatApprovalServiceImpl 572 行）、入住审批服务（CheckInApprovalServiceImpl 379 行）、操作记录服务（AccraditationRecordServiceImpl 89 行）、申请服务（ApplicationsServiceImpl 36 行）、房间类型服务（RoomTypeServiceImpl 145 行）全量审计。

---

## 一、Activiti 流程引擎公共服务模块审计

### 1.1 流程引擎服务概览

**文件**：`ActFlowCommServiceImpl.java`（691行）

**核心方法**：
- `getNextAssignee` - 获取下一节点办理人
- `saveNewDeploy` - 部署流程定义
- `startProcess` - 启动流程实例
- `myTaskList` / `myTaskInfoList` - 个人任务列表
- `completeProcess` - 完成流程任务
- `start` - 启动流程（含自动完成首任务）
- `closeProcess` - 关闭流程实例
- `rollBackTask` / `withdrawTask` / `jumpTask` / `anyJump` - 流程跳转

### 1.2 设计亮点

- ✅ **任务归属校验 `assertTaskAssignable`**：签收任务校验 assignee、未签收任务校验候选人、老数据兼容放行并告警
- ✅ **CAS 式流程推进**：完成/跳转任务前校验任务存在性，避免静默失败
- ✅ **BpmnModel 连线备份恢复**：`trunToTarget` 中 try/finally 恢复原始连线，避免污染进程级缓存
- ✅ **历史任务 null 防御**：`getStartTime`/`getFinishTime` 在无记录时返回 null，避免 NPE
- ✅ **流程变量安全解析**：`myTaskInfoList` 中 formKey 空值与数字格式校验
- ✅ **流程跳转失败回滚**：`anyJump` 异常时抛出业务异常触发事务回滚

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`getNextAssignee` 无 null 防御**：`task.getAssignee()` 可能为 null（未签收任务），`Long.valueOf(null)` 抛 NPE | `ActFlowCommServiceImpl.java:67-76` | 查询下一节点办理人接口 500 | 添加 null 检查，null 时返回 null 或抛业务异常 |
| 2 | **`closeProcess` 取首任务无空判断**：`taskService.createTaskQuery().processInstanceId(...).list().get(0)` 流程已无运行时任务时抛 IndexOutOfBoundsException | `ActFlowCommServiceImpl.java:407` | 撤销/关闭流程时 500 | 先 `CollUtil.isEmpty(list)` 判断 |
| 3 | **删除历史任务魔法数字**：`Integer.valueOf(3).equals(code) && "0".equals(formKey)` 语义不清 | `ActFlowCommServiceImpl.java:349-351` | 代码可读性差、维护困难 | 抽取为常量（如 `REVOKE_CODE=3`、`START_FORM_KEY="0"`）或枚举 |
| 4 | **撤回/驳回共用 `anyJump` 但删除节点语义混淆**：撤回应删最后节点（`!first` 分支）、驳回应删第一个节点（`first` 分支），但两者都走 `anyJump(taskId, first)` 导致撤回时 `first=false` 与撤回语义不符 | `ActFlowCommServiceImpl.java:494-518` | 撤回操作可能误删首节点历史任务 | 撤回/驳回语义差异化处理，或明确 first 参数语义 |
| 5 | **`getRejectTargetActivity` first 模式无空判断**：`historicActivityInstances.get(0)` 在列表为空时抛 IndexOutOfBoundsException | `ActFlowCommServiceImpl.java:666-668` | 驳回到首节点时 500 | 先 `CollUtil.isEmpty` 判断 |
| 6 | **撤回/驳回操作缺少任务归属校验**：`rollBackTask`/`withdrawTask`/`jumpTask` 直接调用 `anyJump`，未校验当前用户是否为任务办理人/候选人 | `ActFlowCommServiceImpl.java:494-518` | 任意登录用户可撤回/驳回他人任务 | 在 `anyJump` 入口或 `rollBackTask`/`withdrawTask`/`jumpTask` 调用前校验任务归属 |

---

## 二、退住审批服务模块审计

### 2.1 退住审批服务概览

**文件**：`RetreatApprovalServiceImpl.java`（572行）

**核心方法**：
- `submitRetreat` - 提交退住审批（7 步流程推进）
- `auditReject` - 审核拒绝
- `revocation` - 撤回
- `disapprove` - 驳回
- `cancel` - 撤销

### 2.2 设计亮点

- ✅ **CAS 幂等推进**：`casFlowStatusOrThrow` 抢不到状态则抛异常回滚整个审批事务
- ✅ **终态护栏**：`assertRetreatRollbackable` 禁止对已清算完成退住单进行撤回/驳回/撤销
- ✅ **else if 互斥分支**：审批流程各状态分支互斥，避免误读为可级联执行
- ✅ **空值兜底**：押金/欠费金额、退住账单退款金额、床位记录均做空值防御
- ✅ **并发拦截友好提示**：CAS 抢占失败返回"已被其他人处理，请刷新后重试"

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 7 | **`submitRetreat` taskId 归属权未校验**：方法内通过 `retreatDto.getTaskId()` 调用 `actFlowCommService.completeProcess`，但未校验 taskId 的办理人/候选人是否为当前用户（仅校验了 `assigneeId` 与登录人一致） | `RetreatApprovalServiceImpl.java:84-301` | 越权完成他人流程任务 | 在 `completeProcess` 调用前增加 `assertTaskAssignable` 校验 |
| 8 | **撤回/驳回/撤销操作缺少任务归属校验**：`auditReject`/`revocation`/`disapprove`/`cancel` 均直接调用 `actFlowCommService.closeProcess`/`withdrawTask`/`rollBackTask`，未校验 taskId 归属 | `RetreatApprovalServiceImpl.java:303-487` | 越权关闭/撤回/驳回他人流程任务 | 在调用 `actFlowCommService` 方法前校验任务归属 |
| 9 | **`revocation` 删除解除协议图片时机错误**：当 `flowStatus==RECONCILIATION_BILL(3)` 时才恢复合同为生效，但法务上传的解除协议 PDF 应在状态回退到 RESCISSION_CONTRACT(2) 前删除 | `RetreatApprovalServiceImpl.java:369-373` | 已撤回退住单仍保留解除协议 PDF，数据残留 | 在状态回退前（flowStatus==RESCISSION_CONTRACT 时）删除 PDF 并清空合同解除字段 |

---

## 三、入住审批服务模块审计

### 3.1 入住审批服务概览

**文件**：`CheckInApprovalServiceImpl.java`（379行）

**核心方法**：
- `submitCheckIn` - 提交入住审批（院长审批 → 入住配置）
- `auditReject` - 审核拒绝
- `revocation` - 撤回
- `disapprove` - 驳回
- `cancel` - 撤销
- `review` - 入住评估提交（含自动定级联动）

### 3.2 设计亮点

- ✅ **CAS 抢占推进**：`casFlowStatusOrThrow` 阻断并发/重复提交导致的状态回退
- ✅ **撤回前守卫**：已完成（FINISHED）入住单禁止撤回；已是最初状态（APPLY=0）时直接拦截避免越界
- ✅ **驳回前终态校验**：已完成（FINISHED）和已进入签约办理（SIGN=4）均禁止驳回
- ✅ **评估自动定级联动**：评估通过后解析 lastGrade/assessmentTotal 匹配护理等级并写入入住配置
- ✅ **交叉校验**：前端等级名与总分反算等级不一致时以总分反算为准
- ✅ **床位释放顺序正确**：先释放床位再删除老人数据

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 10 | **撤回操作释放床位但未删除入住配置**：`revocation` 中 `flowStatus<=CONFIG` 时释放床位，但未删除 `check_in_config` 记录，导致后续重新申请时读到脏配置 | `CheckInApprovalServiceImpl.java:136-148` | 数据不一致、入住配置脏数据 | 撤回时同时删除/失效入住配置记录 |
| 11 | **撤回/撤销操作缺少任务归属校验**：`revocation`/`cancel` 直接调用 `actFlowCommService.withdrawTask`/`closeProcess`，未校验 taskId 归属 | `CheckInApprovalServiceImpl.java:122-240` | 越权撤回/撤销他人流程任务 | 在调用前校验任务归属 |
| 12 | **`cancel` 先减状态再置 CLOSED 存在状态错乱风险**：`checkIn.setFlowStatus(checkIn.getFlowStatus() - 1)` 后再 `setStatus(CLOSED)`，若后续代码读取 flowStatus 会读到错误值 | `CheckInApprovalServiceImpl.java:219-222` | 状态不一致、后续逻辑误判 | 撤销操作应直接 `setStatus(CLOSED)`，不修改 flowStatus |

---

## 四、操作记录服务模块审计

### 4.1 操作记录服务概览

**文件**：`AccraditationRecordServiceImpl.java`（89行）

### 4.2 设计亮点

- ✅ **Redis 步骤号 key 改进**：由 `RECORD:{业务id}` 改为 `RECORD:{业务类型}:{业务id}`，避免不同业务 id 重叠时步骤号串号

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 13 | **`approverNameRole` 字段语义不清**：该字段实际存储 IP 地址（`ClientIpUtil.clientIp(request)`），但命名暗示"审批人姓名+角色" | `AccraditationRecordServiceImpl.java:65-66` | 字段语义误解、后续维护困难 | 拆分为 `approverName`、`approverRole`、`clientIp` 三个独立字段，或重命名为 `clientIp` |
| 14 | **`userRoleVoList.get(0)` 无空判断**：若 Redis 中角色列表为空，直接 `get(0)` 抛 IndexOutOfBoundsException | `AccraditationRecordServiceImpl.java:60-63` | 插入操作记录时 500 | 先 `CollUtil.isEmpty` 判断 |

---

## 五、房间类型服务模块审计

### 5.1 房间类型服务概览

**文件**：`RoomTypeServiceImpl.java`（145行）

### 5.2 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`removeRoomType` 无关联校验 + 图片删除前置**：删除房间类型前未校验是否有关联房间；且先删图片后删 DB 记录，若 DB 删除失败则图片已删无法回滚 | `RoomTypeServiceImpl.java:48-56` | 数据不一致、孤儿图片/孤儿记录 | 先校验无关联房间，再删 DB 记录，最后删图片（或异步清理） |
| 16 | **`findRoomTypeById` 可能返回 null 导致 NPE**：`removeRoomType` 中 `roomType.getPhoto()` 在 roomType 为 null 时抛 NPE | `RoomTypeServiceImpl.java:52-53` | 删除房间类型时 500 | 添加 null 判断 |
| 17 | **`enableOrDisable` 无状态校验**：直接更新状态，未校验目标状态合法性（如重复启用/禁用） | `RoomTypeServiceImpl.java:117-119` | 状态误操作 | 添加状态合法性校验 |
| 18 | **`convertToVOList` 使用 `==` 比较枚举**：`RoomType::getName` 返回字符串，但使用 `==` 比较可能因字符串驻留导致意外行为 | `RoomTypeServiceImpl.java:127` | 潜在比较错误 | 使用 `.equals` 或 `Objects.equals` |

---

## 六、申请服务模块审计

### 6.1 申请服务概览

**文件**：`ApplicationsServiceImpl.java`（36行）

**说明**：该服务为简洁委托层，直接委托给 `actFlowCommService.myTaskInfoList`，无业务逻辑，✅ 通过审计。

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 18 项 | 越权审批/撤回/驳回、NPE、状态错乱、字段语义不清 |

### 7.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **撤回/驳回/撤销操作缺少任务归属校验**（#6、#8、#11）：任意登录用户可操作他人流程任务
2. **`closeProcess` 取首任务无空判断**（#2）：撤销/关闭流程时 500
3. **`getRejectTargetActivity` first 模式无空判断**（#5）：驳回到首节点时 500
4. **`removeRoomType` NPE**（#16）：删除房间类型时 500

**中等优先级（1-2 周）**：
5. **`getNextAssignee` 无 null 防御**（#1）
6. **撤回/驳回删除节点语义混淆**（#4）
7. **撤回操作未删除入住配置**（#10）
8. **`cancel` 状态错乱风险**（#12）
9. **`revocation` 删除解除协议 PDF 时机错误**（#9）
10. **`approverNameRole` 字段语义不清**（#13）

**低优先级（1 个月）**：
11. 删除历史任务魔法数字（#3）
12. `submitRetreat` taskId 归属权未校验（#7）
13. `userRoleVoList.get(0)` 无空判断（#14）
14. `removeRoomType` 无关联校验 + 图片删除前置（#15）
15. `enableOrDisable` 无状态校验（#17）
16. `convertToVOList` 使用 `==` 比较枚举（#18）

### 7.3 Activiti 工作流引擎检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **任务归属校验** | ⚠️ 部分 | `completeProcess` 已校验，但 `anyJump`/`closeProcess` 未校验 |
| **CAS 状态推进** | ✅ 通过 | `casFlowStatusOrThrow` 完整 |
| **终态护栏** | ✅ 通过 | `assertRetreatRollbackable` 禁止已完成操作 |
| **BpmnModel 连线恢复** | ✅ 通过 | try/finally 恢复原始连线 |
| **撤回/驳回语义** | ⚠️ 部分 | 撤回/驳回共用 `anyJump`，删除节点语义混淆 |
| **空值防御** | ⚠️ 部分 | `getNextAssignee`/`closeProcess`/`getRejectTargetActivity` 有空值风险 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **修复 `closeProcess` IndexOutOfBoundsException**：先判断运行时任务列表是否为空
- [ ] **修复 `getRejectTargetActivity` first 模式空列表**：先判断历史任务列表是否为空
- [ ] **修复 `removeRoomType` NPE**：添加 null 判断
- [ ] **添加撤回/驳回/撤销任务归属校验**：在 `anyJump`/`closeProcess` 入口校验当前用户是否为任务办理人/候选人

### 8.2 短期（1-2 周）

- [ ] **修复 `getNextAssignee` null 防御**：assignee 为 null 时返回 null 或抛业务异常
- [ ] **撤回/驳回删除节点语义差异化**：撤回删除最后节点、驳回删除第一个节点
- [ ] **撤回操作删除/失效入住配置**：避免脏数据
- [ ] **`cancel` 撤销操作直接置 CLOSED**：不修改 flowStatus
- [ ] **`revocation` 删除解除协议 PDF 时机前移**：在状态回退到 RESCISSION_CONTRACT 前删除
- [ ] **`approverNameRole` 字段拆分**：拆分为 approverName/approverRole/clientIp

### 8.3 中期（1-2 月）

- [ ] **抽取删除历史任务魔法数字为常量**：提高可读性
- [ ] **`submitRetreat` taskId 归属权校验**：在 `completeProcess` 前校验
- [ ] **`userRoleVoList` 空判断**：避免 IndexOutOfBoundsException
- [ ] **`removeRoomType` 添加关联校验**：先校验无关联房间
- [ ] **`enableOrDisable` 添加状态校验**：避免重复启用/禁用
- [ ] **`convertToVOList` 使用 equals 替代 ==**：避免潜在比较错误

### 8.4 长期（2-3 月）

- [ ] **Activiti 流程跳转抽取为独立服务**：将 `anyJump`/`trunToTarget`/`getRejectTargetActivity` 抽取为 `FlowJumpService`
- [ ] **流程操作统一归属校验拦截器**：AOP 或拦截器统一校验任务归属
- [ ] **流程历史任务清理策略**：避免历史任务表无限增长
- [ ] **流程变量类型安全封装**：避免 `variableInstances.get("xxx").toString()` 强转

---

_本轮审查方式：Activiti 流程引擎公共服务全量审计（ActFlowCommServiceImpl 691 行）、退住审批服务全量审计（RetreatApprovalServiceImpl 572 行）、入住审批服务全量审计（CheckInApprovalServiceImpl 379 行）、操作记录服务全量审计（AccraditationRecordServiceImpl 89 行）、申请服务审计（ApplicationsServiceImpl 36 行）、房间类型服务全量审计（RoomTypeServiceImpl 145 行）。_
