# 第五十八轮审查结果（入住退住流程核心服务+合同/护理等级/护理计划/护理项目服务+前端客户与合同页面深度审计）

> 本轮重点：入住服务（CheckInServiceImpl 471 行）、退住服务（RetreatServiceImpl 518 行）、会员服务（MemberServiceImpl 237 行）、合同服务（ContractServiceImpl 290 行）、护理等级服务（NursingLevelServiceImpl 102 行）、护理计划服务（NursingPlanServiceImpl 154 行）、护理项目服务（NursingProjectServiceImpl 103 行）、前端客户管理页面（client/index.vue + TableList.vue + constants.ts）、前端合同列表与详情页面（liveIn/contract/）。

---

## 一、入住服务模块审计

### 1.1 入住服务概览

**文件**：`CheckInServiceImpl.java`（471行）

**核心方法**：
- `createCheckIn` - 创建/修改入住申请
- `getCheckIn` - 查询入住信息（含评估、配置、合同、审批记录）
- `setVariables` - 设置流程变量（6 个审批节点办理人）
- `submitCheckIn`/`auditReject`/`revocation`/`disapprove`/`cancel`/`review` - 委托 CheckInApprovalService

### 1.2 设计亮点

- ✅ **申请人归属校验**：修改入住申请时校验 `user.getId().equals(checkIn1.getApplicatId())`，防止越权修改
- ✅ **空值防御**：age/sex null 兜底为"0"、入住单不存在时抛业务异常
- ✅ **流程变量安全取值**：`firstOrNull`/`lastOrNull`/`leaderIdOrNull` 避免 NPE
- ✅ **服务拆分清晰**：审批/状态流转域委托 CheckInApprovalService，降低本类体积

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`createCheckIn` 未指定 rollbackFor**：方法签名 `@Transactional` 未指定 `rollbackFor = Exception.class`，RuntimeException 回滚，但 checked exception 不会回滚 | `CheckInServiceImpl.java:81` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **`getCheckIn` remark 解析无防护**：`checkInConfigVo.getRemark().split(":")` 若 remark 为 null 或格式错误会抛 NPE/ArrayIndexOutOfBoundsException | `CheckInServiceImpl.java:258-262` | 查询入住信息时 500 | 添加 null 判断与 split 长度校验 |
| 3 | **`getCheckIn` contract 可能 NPE**：`contract.getReleasePdfUrl()` 在 contract 为 null 时抛 NPE | `CheckInServiceImpl.java:376-382` | 查询退住信息时 500 | 添加 null 判断 |
| 4 | **重复 `getRecoreVo` 方法**：与 LeaveServiceImpl/RetreatServiceImpl 重复，应使用 RecoreVoBuilder 直接构建 | `CheckInServiceImpl.java:205-208` | 代码重复 | 删除私有方法，直接调用 RecoreVoBuilder |

---

## 二、退住服务模块审计

### 2.1 退住服务概览

**文件**：`RetreatServiceImpl.java`（518行）

**核心方法**：
- `createRetreat` - 创建退住申请（含月度账单生成）
- `getRetreat` - 查询退住信息（含审批记录、解除协议、账单）
- `setVariables` - 设置流程变量（7 个审批节点办理人）

### 2.2 设计亮点

- ✅ **入住配置缺失兜底**：未找到入住配置时返回明确业务提示
- ✅ **账单缺失兜底**：首月账单缺失时返回业务提示
- ✅ **月度账单生成异常日志记录**：`log.error` 替代原吞异常
- ✅ **安全取值方法**：`firstOrNull(List<Long> ids)` 避免 IndexOutOfBoundsException
- ✅ **撤回按钮逻辑**：根据流程状态和操作人动态控制撤回按钮显示

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 5 | **`setVariables` 中 `dept.getLeaderId()` 可能 NPE**：`deptMapper.selectByDeptNo` 返回 null 时直接 `.getLeaderId()` 抛 NPE | `RetreatServiceImpl.java:256-259` | 启动退住流程时 500 | 使用 `leaderIdOrNull` 替代直接取值 |
| 6 | **`setVariables` 中 `jsDept.getLeaderId()` 可能 NPE**：同 #5 | `RetreatServiceImpl.java:272-275` | 启动退住流程时 500 | 使用 `leaderIdOrNull` 替代直接取值 |
| 7 | **重复 `getRecoreVo` 方法**：与 LeaveServiceImpl/CheckInServiceImpl 重复 | `RetreatServiceImpl.java:237-240` | 代码重复 | 删除私有方法，直接调用 RecoreVoBuilder |
| 8 | **`selectByPage` 分页后未做数据权限过滤**：虽然 `@DataScope` 注解注入数据权限，但未在代码中显式校验返回数据是否在当前用户权限范围内 | `RetreatServiceImpl.java:511-517` | 潜在越权 | 确认 DataScope 切面正确拦截 |

---

## 三、会员服务模块审计

### 3.1 会员服务概览

**文件**：`MemberServiceImpl.java`（237行）

**核心方法**：
- `save` - 保存会员（新用户随机昵称）
- `login` - 微信登录（openid + 手机号）
- `getByOpenid` - 根据 openid 查询
- `getById` - 根据 id 查询
- `page` - 分页查询（含签约状态、订单数、绑定老人姓名）

### 3.2 设计亮点

- ✅ **DuplicateKeyException 兜底**：并发登录时回退重新查询已有记录
- ✅ **手机号获取失败拦截**：避免产生"无手机号 + 无 id"的幽灵用户
- ✅ **memberId 就绪校验**：登录前强制校验，杜绝 null userId 写入 token
- ✅ **随机昵称生成**：DEFAULT_NICKNAME_PREFIX + 手机号后 4 位

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 9 | **`page` 方法 N+1 查询**：每条会员记录都触发 `contractService.listByMemberPhone`、`orderService.listByMemberId`、`memberElderService.listByMemberId` 三次 DB 查询 | `MemberServiceImpl.java:226-234` | 性能灾难（100 条记录 = 300 次查询） | 批量查询后转为 Map |
| 10 | **`login` 新用户 save 无 rollbackFor**：`save` 方法未标注事务，若后续步骤失败，已 save 的会员不会回滚 | `MemberServiceImpl.java:65-75` | 孤儿会员记录 | 在 login 方法添加 `@Transactional(rollbackFor = Exception.class)` |

---

## 四、合同服务模块审计

### 4.1 合同服务概览

**文件**：`ContractServiceImpl.java`（290行）

**核心方法**：
- `sign` - 签约（入住状态变更 + 余额处理 + 床位状态 + 首月账单 + 护理任务）
- `getById` - 根据 id 查询
- `update` - 更新合同
- `deleteById` - 根据 id 删除
- `selectByPage` - 分页查询（通过丙方手机号关联）
- `updateBatchById` - 批量更新

### 4.2 设计亮点

- ✅ **入住状态终态校验**：已完成入住办理的不可再次签约
- ✅ **余额记录先查后插**：已存在余额记录时只更新押金，避免清零预交款/欠费
- ✅ **床位不存在拦截**：避免 BeanUtil 转换空对象后更新失败无提示
- ✅ **合同先落库再做后续步骤**：避免后续步骤抛异常导致"已签约"假象
- ✅ **PageHelper.startPage 位置修正**：移到最后一次 DB 查询之前，避免 memberService.getById 消耗分页参数
- ✅ **批量更新逐条状态**：避免整批合同统一更新为同一状态

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 11 | **`getById` 无 IDOR 防护**：任意登录用户可查看任意合同详情 | `ContractServiceImpl.java:87-90` | 越权查看合同 | 添加归属校验或确认 Controller 层已校验 |
| 12 | **`deleteById` 无 IDOR 防护 + 无关联校验**：任意用户可删除合同，且删除前未校验是否有入住/退住关联数据 | `ContractServiceImpl.java:234-237` | 越权删除、数据不一致 | 添加归属校验 + 关联校验 |
| 13 | **`update` 无 IDOR 防护**：任意用户可修改任意合同 | `ContractServiceImpl.java:222-227` | 越权修改 | 添加归属校验 |
| 14 | **`sign` taskId 归属权未校验**：直接调用 `actFlowCommService.completeProcess`，未校验 taskId 归属 | `ContractServiceImpl.java:184` | 越权完成流程任务 | 在调用前校验任务归属 |

---

## 五、护理等级服务模块审计

### 5.1 护理等级服务概览

**文件**：`NursingLevelServiceImpl.java`（102行）

### 5.2 设计亮点

- ✅ **findByName 空值防御**：name 为空时返回 null

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`findByName` 全表扫描**：每次调用都 `nursingLevelMapper.listAll()` 全表查询后过滤 | `NursingLevelServiceImpl.java:97-100` | 性能问题 | 添加 `getByName` Mapper 方法走索引查询 |
| 16 | **无 IDOR 防护**：所有操作（getById/update/delete/enableOrDisable）均无归属校验 | `NursingLevelServiceImpl.java` | 越权操作（低风险，公共数据） | 确认是否为公共数据，否则添加操作日志 |

---

## 六、护理计划服务模块审计

### 6.1 护理计划服务概览

**文件**：`NursingPlanServiceImpl.java`（154行）

### 6.2 设计亮点

- ✅ **更新时查询已存在记录**：避免 NPE
- ✅ **以数据库现有对象为基础更新**：仅覆盖 DTO 中非空字段，避免全字段 UPDATE 把未传字段置为 NULL
- ✅ **先删后增关联项目**：`deleteByIds` + `addList` 保证数据一致性
- ✅ **空集合防御**：`CollUtil.isEmpty(ids)` 提前返回

### 6.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 17 | **`add` 未指定 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class` | `NursingPlanServiceImpl.java:48` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 18 | **`update` 未指定 rollbackFor**：同 #17 | `NursingPlanServiceImpl.java:62` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 19 | **`deleteById` 无关联校验**：删除护理计划前未校验是否被护理等级关联 | `NursingPlanServiceImpl.java:91-94` | 数据不一致 | 添加关联校验或外键约束 |
| 20 | **`enableOrDisable` 无状态校验**：直接更新状态，未校验目标状态合法性 | `NursingPlanServiceImpl.java:150-152` | 状态误操作 | 添加状态合法性校验 |

---

## 七、护理项目服务模块审计

### 7.1 护理项目服务概览

**文件**：`NursingProjectServiceImpl.java`（103行）

### 7.2 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 21 | **无 IDOR 防护**：所有操作（getById/update/deleteById/enableOrDisable）均无归属校验 | `NursingProjectServiceImpl.java` | 越权操作（低风险，公共数据） | 确认是否为公共数据，否则添加操作日志 |
| 22 | **`enableOrDisable` 无状态校验**：直接更新状态，未校验目标状态合法性 | `NursingProjectServiceImpl.java:95-97` | 状态误操作 | 添加状态合法性校验 |

---

## 八、前端客户管理页面审计

### 8.1 客户列表页概览

**文件**：`src/pages/client/index.vue`（89行）+ `components/TableList.vue`（100行）+ `constants.ts`（42行）

### 8.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList 组件化
- ✅ **分页逻辑正确**：翻页时更新 pagination 并重新查询
- ✅ **清空搜索字段**：handleClear 删除对应字段后刷新

### 8.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 23 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 方法开头 `dataLoading.value = false` 应为 `true`，finally 中重复赋值 false 导致 loading 状态失效 | `client/index.vue:47,53` | loading 状态不生效，用户无法感知加载中 | 开头改为 `dataLoading.value = true` |
| 24 | **`rowKey` 使用 `index`**：表格行 key 使用 `index` 而非唯一 id，可能导致增删排序后 key 不稳定 | `TableList.vue:88` | 表格渲染异常 | 使用唯一 id 如 `id` |
| 25 | **手机号明文展示**：`constants.ts` 中 `phone` 列直接展示，未脱敏 | `constants.ts:17-20` | 敏感信息泄露 | 前端脱敏展示（如 138****1234） |
| 26 | **身份证号明文展示**：若后续添加身份证号列，需脱敏处理 | `constants.ts` | 敏感信息泄露 | 前端脱敏展示 |

---

## 九、前端合同列表与详情页面审计

### 9.1 合同列表页概览

**文件**：`src/pages/liveIn/contract/index.vue`（99行）

### 9.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList 组件化
- ✅ **时间范围搜索**：`handleSearch` 使用 `getStartTimeStr`/`getEndTimeStr` 格式化

### 9.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 27 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：同 #23 | `contract/index.vue:48,54` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |

### 9.4 合同详情页概览

**文件**：`src/pages/liveIn/contract/details.vue`（169行）

### 9.5 设计亮点

- ✅ **合同状态枚举展示**：使用 `v-if/v-else-if` 展示 4 种状态（未生效/生效中/已过期/已失效）
- ✅ **解除记录条件展示**：仅在 `releaseSubmitter` 存在且 `status === 3` 时展示
- ✅ **合同文件查看**：使用 `<a :href="pdfUrl" target="black">` 查看 PDF

### 9.6 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 28 | **`target="black"` 拼写错误**：应为 `target="_blank"`，`target="black"` 会在当前页打开新窗口（相当于 `target="_self"`） | `details.vue:75,112` | 合同文件在当前页打开，用户体验差 | 改为 `target="_blank"` |
| 29 | **身份证号明文展示**：`elderVoData.idCardNo` 直接展示，未脱敏 | `details.vue:21` | 敏感信息泄露 | 前端脱敏展示 |
| 30 | **返回路径硬编码**：`handleReturn` 使用 `/liveIn/trackAfter`，但实际可能不存在该路由 | `details.vue:165-167` | 路由跳转失败 | 确认路由存在或使用 `router.back()` |

---

## 十、总结

### 10.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 30 项 | NPE、越权、数据不一致、敏感信息泄露、性能问题 |

### 10.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`setVariables` dept NPE**（#5、#6）：启动退住流程时 500
2. **`page` 方法 N+1 查询**（#9）：100 条会员记录 = 300 次 DB 查询，性能灾难
3. **`getCheckIn` remark 解析无防护**（#2）：查询入住信息时 500
4. **`dataLoading` 初始化错误**（#23、#27）：loading 状态失效
5. **`target="black"` 拼写错误**（#28）：合同文件在当前页打开

**中等优先级（1-2 周）**：
- `createCheckIn`/`add`/`update` 事务注解未指定 rollbackFor（#1、#17、#18）
- `getById`/`update`/`deleteById` 无 IDOR 防护（#11、#12、#13）
- `findByName` 全表扫描（#15）
- 手机号/身份证号明文展示（#25、#26、#29）
- `enableOrDisable` 无状态校验（#17、#20、#22）
- `sign` taskId 归属权未校验（#14）

**低优先级（1 个月）**：
- 重复 `getRecoreVo` 方法（#4、#7）
- `deleteById` 无关联校验（#19）
- `rowKey` 使用 index（#24）
- 返回路径硬编码（#30）

### 10.3 入住退住流程检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **申请人归属校验** | ✅ 通过 | createCheckIn 校验 applicatId |
| **CAS 状态推进** | ✅ 通过 | CheckInApprovalServiceImpl 完整 |
| **退住 dept 取值安全** | ❌ 失败 | setVariables 可能 NPE |
| **合同签约流程** | ✅ 通过 | 先落库再做后续步骤 |
| **余额记录先查后插** | ✅ 通过 | 避免清零预交款 |
| **PageHelper 分页位置** | ✅ 通过 | 已修正 |

### 10.4 前端页面检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **表格 rowKey** | ⚠️ 部分 | 使用 index 不稳定 |
| **敏感信息脱敏** | ❌ 失败 | 手机号/身份证号明文 |
| **target 拼写** | ❌ 失败 | target="black" 应为 _blank |

---

## 十一、优化建议

### 11.1 立即（部署前必须）

- [ ] **修复 `setVariables` dept NPE**：使用 `leaderIdOrNull` 替代直接 `.getLeaderId()`
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `dataLoading.value = true`
- [ ] **修复 `target="black"` 拼写**：改为 `target="_blank"`
- [ ] **修复 `getCheckIn` remark 解析**：添加 null 判断与 split 长度校验

### 11.2 短期（1-2 周）

- [ ] **修复 `page` N+1 查询**：批量查询 contracts/orders/memberElders 后转为 Map
- [ ] **补充事务 rollbackFor**：createCheckIn/add/update 添加 `rollbackFor = Exception.class`
- [ ] **添加 IDOR 防护**：ContractServiceImpl getById/update/deleteById
- [ ] **手机号/身份证号脱敏**：前端添加脱敏函数
- [ ] **`findByName` 走索引**：添加 getByName Mapper 方法

### 11.3 中期（1-2 月）

- [ ] **抽取重复 `getRecoreVo`**：删除私有方法，直接调用 RecoreVoBuilder
- [ ] **添加关联校验**：deleteById 校验是否被关联
- [ ] **添加状态校验**：enableOrDisable 校验目标状态合法性
- [ ] **统一前端列表页 loading 逻辑**：抽取 useTableList composable

### 11.4 长期（2-3 月）

- [ ] **入住退住流程单元测试**：覆盖 createCheckIn/createRetreat 各分支
- **合同签约流程集成测试**：覆盖 sign 全链路
- **前端敏感信息脱敏统一工具**：抽取 `desensitize.ts` 工具函数

---

_本轮审查方式：入住服务全量审计（CheckInServiceImpl 471 行）、退住服务全量审计（RetreatServiceImpl 518 行）、会员服务全量审计（MemberServiceImpl 237 行）、合同服务全量审计（ContractServiceImpl 290 行）、护理等级服务全量审计（NursingLevelServiceImpl 102 行）、护理计划服务全量审计（NursingPlanServiceImpl 154 行）、护理项目服务全量审计（NursingProjectServiceImpl 103 行）、前端客户管理页面审计（client/index.vue + TableList.vue + constants.ts）、前端合同列表与详情页面审计（liveIn/contract/）。_
