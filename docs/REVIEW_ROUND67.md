# 第六十七轮审查结果（护理任务服务+订单服务+前端护理任务详情页+前端用户权限页面深度审计）

> 本轮重点：护理任务服务（NursingTaskServiceImpl 434 行，含状态机+任务生成算法）、订单服务（OrderServiceImpl 377 行，含 IDOR 防护+微信支付）、前端护理任务详情页+列表页（serve/task/details.vue + index.vue + DialogFormExecute.vue）、前端用户权限页（permission/user/index.vue + DialogForm.vue + TableList.vue）。

---

## 一、护理任务服务模块审计

### 1.1 护理任务服务概览

**文件**：`NursingTaskServiceImpl.java`（434行）

**核心方法**：
- `insert` - 插入单条任务
- `selectByPrimaryKey` - 查询任务详情（含护理等级名称降级）
- `batchInsert` - 批量插入
- `cancelTask` - 取消任务（含状态机校验）
- `rescheduleTask` - 任务改期（含状态机校验）
- `executeTask` - 任务执行（含状态机校验）
- `getTasksByPage` - 分页查询
- `createMonthTask` - 月度护理任务生成（含护理等级-计划-项目关联）
- `createTaskByDay/Week/Month` - 按日/周/月生成任务

### 1.2 设计亮点
- ✅ **状态常量抽取**：`NURSING_TASK_STATUS_PENDING=1/DONE=2/CANCELLED=3` 替代魔法数字
- ✅ **selectByPrimaryKey 护理等级降级**：护理等级名称属于展示性字段，缺失时降级为不展示，不阻断详情接口
- ✅ **cancelTask 状态机校验**：仅允许取消待执行任务，防止已执行/已取消任务被重复取消
- ✅ **rescheduleTask 状态机+参数校验**：仅允许改期待执行任务，newTime 为 null 时抛异常
- ✅ **executeTask 状态机校验**：仅允许执行待执行任务，防止重复执行
- ✅ **createMonthTask 事务保护**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **createMonthTask 多重防空**：入住配置/费用开始时间/护理等级/护理计划/执行频次/执行时间格式均做防空处理
- ✅ **时间计算修正**：使用 `toEpochDay()` 避免跨年负数；修正月最后一天计算；修正日频次任务时间间隔计算

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`nursingElderMapper` 未添加 `@Resource`/`@Autowired` 注解**：字段声明后直接使用，未注入 | `NursingTaskServiceImpl.java:194` | 运行时 NPE | 添加 `@Resource` 或 `@Autowired` |
| 2 | **`userService` 未添加 `@Resource`/`@Autowired` 注解**：同 #1 | `NursingTaskServiceImpl.java:197` | 运行时 NPE | 添加 `@Resource` 或 `@Autowired` |
| 3 | **`nursingTaskMapper` 未添加 `@Resource`/`@Autowired` 注解**：同 #1 | `NursingTaskServiceImpl.java:312` | 运行时 NPE | 添加 `@Resource` 或 `@Autowired` |
| 4 | **依赖注入注解不统一**：部分字段用 `@Resource`，部分用 `@Autowired`，混用 | `NursingTaskServiceImpl.java` | 代码风格不统一 | 统一使用 `@Resource` 或 `@Autowired` |
| 5 | **`createMonthTask` 事务注解缺少 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class` | `NursingTaskServiceImpl.java:223` | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)`（注：代码中有指定，需确认实际编译状态） |
| 6 | **所有方法无 IDOR 防护**：任意用户可操作任意护理任务数据 | `NursingTaskServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |

---

## 二、订单服务模块审计

### 2.1 订单服务概览

**文件**：`OrderServiceImpl.java`（377行）

**核心方法**：
- `createOrder` - 创建订单（含老人状态校验、微信支付预创建、账单创建）
- `cancelOrder` - 取消订单（含 IDOR 防护、账单关闭、微信关闭交易）
- `doOrder(String)` - 根据订单号更新状态
- `doOrder(Long)` - 完成订单（含 IDOR 防护）
- `getOrderById` - 查询订单详情（含 IDOR 防护）
- `getById` - 根据 ID 查询
- `searchOrders` - 搜索订单（分页）
- `listByMemberId` - 根据会员 ID 查询
- `save` - 保存订单
- `selectByStatus` - 根据状态查询
- `payOrder` - 线上支付（含护理任务生成）
- `refundOrder` - 线上退款（含护理任务作废）
- `delete` - 删除订单（含 IDOR 防护）
- `createOrderCheck` - 创建订单前置校验
- `assertOwnedByCurrentMember` - 归属校验

### 2.2 设计亮点
- ✅ **IDOR 防护完整**：createOrder 使用 `elderOwnershipGuard.assertOwns`；cancelOrder/doOrder/getOrderById/delete 使用 `assertOwnedByCurrentMember`
- ✅ **订单状态机清晰**：PENDING_PAY → PENDING_DO → DONE → FINISHED/CLOSE/REFUND
- ✅ **老人状态校验**：退住中（status=3）/已退住（status=5）不可下单
- ✅ **payOrder 幂等保护**：受影响行数为 0 时跳过，防止重复生成护理任务
- ✅ **refundOrder 幂等保护**：受影响行数为 0 时跳过，保证退款处理幂等
- ✅ **payOrder 状态迁移保护**：只允许「待支付」→「待服务」，避免复活已关闭订单
- ✅ **refundOrder 状态迁移保护**：只允许「待服务/服务中/已完成」→「已退款」

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 7 | **`createOrder` 事务注解缺少 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class` | `OrderServiceImpl.java:95` | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 8 | **`createOrder` 调用微信支付非事务方法**：`wechatWapPayHandler.wapTrading` 在事务方法中调用，微信预创建失败会导致订单插入回滚 | `OrderServiceImpl.java:128` | 微信订单已创建但订单未插入 | 将微信预创建移到事务外或使用补偿机制 |
| 9 | **`searchOrders` 分页参数类型不安全**：`Page<List<Order>>` 应为 `Page<Order>` | `OrderServiceImpl.java:251` | 类型不安全/运行时 ClassCastException | 改为 `Page<Order>` |
| 10 | **`cancelOrder` 无事务注解**：订单更新 + 账单关闭 + 微信关闭交易无事务保护 | `OrderServiceImpl.java:160-191` | 数据不一致 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 11 | **`delete` 无关联校验**：未校验是否有账单/交易关联数据 | `OrderServiceImpl.java:344-352` | 数据不一致 | 添加关联校验 |
| 12 | **`doOrder(String orderNo)` 无状态校验**：可直接根据订单号更新状态，无状态机校验 | `OrderServiceImpl.java:193-196` | 状态错乱 | 添加状态校验（仅允许待服务→已完成） |
| 13 | **`getById` 无 IDOR 防护**：与 `getOrderById` 功能重复但无归属校验 | `OrderServiceImpl.java:230-233` | 越权查看 | 确认调用方或添加归属校验 |
| 14 | **魔法数字**：`order.setPaymentStatus(1)` 语义不明 | `OrderServiceImpl.java:117` | 可读性差 | 抽取为 `PaymentStatus` 枚举 |

---

## 三、前端护理任务详情页+列表页审计

### 3.1 护理任务详情页概览

**文件**：`serve/task/details.vue`（79行）+ `BaseInfo.vue` + `ServeProject.vue` + `ExcuteAccord.vue` + `CancelAccord.vue`

### 3.2 设计亮点
- ✅ **组件化拆分**：BaseInfo（基本信息）+ ServeProject（护理项目）+ ExcuteAccord（执行记录）+ CancelAccord（取消记录）
- ✅ **条件渲染**：执行记录仅在 status=2 时渲染，取消记录仅在 cancelReason 存在时渲染
- ✅ **类型收窄注释**：`route.query.id as string` 添加注释说明类型收窄

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`route.query.id as string` 类型断言不安全**：route.query.id 可能为 string[] 或 undefined | `serve/task/details.vue:58` | 页面崩溃 | 添加空值判断与类型收窄 |
| 16 | **`getBaseData` 无错误处理**：getTaskDetail 失败时无提示 | `serve/task/details.vue:63-68` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |

### 3.4 护理任务列表页概览

**文件**：`serve/task/index.vue`（308行）+ `DialogFormExecute.vue`（203行）+ `TableList.vue` + `DialogFormTime.vue` + `DialogFrom.vue`

### 3.5 设计亮点
- ✅ **标准列表页模式**：SearchFormBox + TableList + 多弹窗分离
- ✅ **dataLoading 初始化正确**：`getList` 开头 `dataLoading.value = true` ✓
- ✅ **多弹窗分离**：取消原因/改期/执行记录三个弹窗分离
- ✅ **操作失败提示**：handleSubmitTime/handleSubmit/handleEditForm 失败时展示 `res.msg`
- ✅ **执行弹窗图片上传**：支持图片大小限制（2MB）、上传成功/失败处理
- ✅ **Tab 状态筛选**：SwitchBar 切换任务状态

### 3.6 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 17 | **`handleForbiddenSub` 失败无提示**：levelStatus 失败时无错误提示 | `serve/task/index.vue:203-214` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 18 | **`dialogDeleteVisible` 设置了但无删除弹窗模板**：`handleClickDelete` 设置了 `dialogDeleteVisible.value = true`，但模板中无对应 Delete 组件 | `serve/task/index.vue:270-273` | 点击删除无反应 | 添加删除弹窗模板或删除该逻辑 |
| 19 | **`handleReset` 冗余 delete 操作**：先赋值为空字符串再 delete，冗余操作 | `serve/task/index.vue:226-245` | 代码冗余 | 统一使用 delete 删除字段 |
| 20 | **`estimatedServerTime` 初始化为时间戳但 DatePicker 需要 Date 对象**：`new Date().getTime()` 返回数字，DatePicker 需要 Date | `DialogFormExecute.vue:143` | 时间显示异常 | 使用 `new Date()` 而非 `new Date().getTime()` |

---

## 四、前端用户权限页面审计

### 4.1 用户权限页面概览

**文件**：`permission/user/index.vue`（346行）+ `DialogForm.vue`（467行）+ `TableList.vue`（209行）+ `Tree.vue`

### 4.2 设计亮点
- ✅ **左树右表布局**：左侧部门树 + 右侧用户列表
- ✅ **多弹窗分离**：新增/编辑/删除/禁用/重置密码五个弹窗分离
- ✅ **表单校验完整**：手机号正则、邮箱正则、必填校验
- ✅ **禁用当前用户自动登出**：禁用自己时自动跳转到登录页
- ✅ **编辑当前用户邮箱/禁用自动登出**：修改自己邮箱或禁用时自动登出
- ✅ **部门级联选择器**：Cascader 选择部门
- ✅ **角色多选**：Select multiple 绑定多个角色

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 21 | **`dataLoading` 在 finally 中重复赋值**：`getTableData` 开头 `dataLoading.value = true`，finally 中重复赋值 false | `permission/user/index.vue:145,162` | 无实际影响但代码冗余 | 删除开头赋值，仅保留 finally |
| 22 | **`getTableData` 错误处理为空 catch**：catch 块无提示 | `permission/user/index.vue:172-173` | 用户无法感知失败 | 添加 MessagePlugin.error |
| 23 | **`getTreeData` 无错误处理**：getDeptTree 失败时无提示 | `permission/user/index.vue:177-186` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 24 | **`addUserDeta` 无错误处理**：addUser/editUser 失败时无提示 | `permission/user/index.vue:202-211` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 25 | **`delUserHandle` 无错误处理**：delUser 失败时无提示 | `permission/user/index.vue:316-323` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 26 | **`selectedRowKeys` 初始化为 `[1, 2]`**：默认选中第 2、3 行，无实际意义 | `permission/user/components/TableList.vue:169` | 默认选中异常 | 改为空数组 `[]` |
| 27 | **`rowKey="index"`**：使用 index 作为行 key | `permission/user/components/TableList.vue:133` | 动画/渲染异常 | 使用唯一 id（如 `row.id`） |
| 28 | **`watch(props, ...)` 整个 props 监听**：监听整个 props 对象，任何属性变化都会触发 | `permission/user/components/TableList.vue:115-119` | 性能问题 | 改为监听特定属性 |
| 29 | **`sex` 单选框默认值绑定错误**：`:default-value="formData.dataState"` 应绑定 `formData.sex` | `permission/user/components/DialogForm.vue:98` | 性别默认值异常 | 改为 `:default-value="formData.sex"` |

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 29 项 | 依赖注入缺失（运行时 NPE）、IDOR 防护缺失、事务未指定 rollbackFor、类型不安全、前端 NPE、loading 失效 |

### 5.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`nursingElderMapper`/`userService`/`nursingTaskMapper` 未添加依赖注入注解**（#1、#2、#3）：运行时 NPE，详情接口/月度任务生成功能不可用
2. **`createOrder` 事务注解缺少 rollbackFor**（#7）：订单创建涉及多表操作，受检异常不回滚
3. **`searchOrders` 分页参数类型不安全**（#9）：`Page<List<Order>>` 可能导致 ClassCastException
4. **`sex` 单选框默认值绑定错误**（#29）：性别默认值异常

**中等优先级（1-2 周）**：
- `createOrder` 调用微信支付非事务方法（#8）
- `cancelOrder` 无事务注解（#10）
- `delete` 无关联校验（#11）
- `doOrder(String)` 无状态校验（#12）
- `getById` 无 IDOR 防护（#13）
- 所有护理任务服务方法无 IDOR 防护（#6）
- `route.query.id as string` 类型断言不安全（#15）
- `getBaseData` 无错误处理（#16）
- `handleForbiddenSub` 失败无提示（#17）
- `dialogDeleteVisible` 无对应模板（#18）
- 用户权限页多个方法无错误处理（#22、#23、#24、#25）
- `rowKey="index"`（#27）
- `watch(props, ...)` 整个 props 监听（#28）

**低优先级（1 个月）**：
- 依赖注入注解不统一（#4）
- `createMonthTask` 事务 rollbackFor 确认（#5）
- 魔法数字（#14）
- `dataLoading` 重复赋值（#21）
- `handleReset` 冗余 delete（#19）
- `estimatedServerTime` 初始化类型不匹配（#20）
- `selectedRowKeys` 默认值异常（#26）

### 5.3 护理任务服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **状态常量抽取** | ✅ 通过 | PENDING=1/DONE=2/CANCELLED=3 |
| **selectByPrimaryKey 护理等级降级** | ✅ 通过 | 等级名称缺失时降级不展示 |
| **cancelTask 状态机校验** | ✅ 通过 | 仅允许取消待执行任务 |
| **rescheduleTask 状态机校验** | ✅ 通过 | 仅允许改期待执行任务 |
| **executeTask 状态机校验** | ✅ 通过 | 仅允许执行待执行任务 |
| **createMonthTask 事务保护** | ✅ 通过 | @Transactional |
| **createMonthTask 多重防空** | ✅ 通过 | 配置/等级/计划/频次/时间格式均防空 |
| **时间计算修正** | ✅ 通过 | toEpochDay/月最后一天/日频次间隔修正 |
| **依赖注入** | ❌ 失败 | nursingElderMapper/userService/nursingTaskMapper 未注入 |
| **IDOR 防护** | ❌ 失败 | 所有方法无归属校验 |

### 5.4 订单服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **IDOR 防护完整** | ✅ 通过 | elderOwnershipGuard + assertOwnedByCurrentMember |
| **订单状态机清晰** | ✅ 通过 | PENDING_PAY→PENDING_DO→DONE→FINISHED/CLOSE/REFUND |
| **老人状态校验** | ✅ 通过 | 退住中/已退住不可下单 |
| **payOrder 幂等保护** | ✅ 通过 | 受影响行数为 0 时跳过 |
| **refundOrder 幂等保护** | ✅ 通过 | 受影响行数为 0 时跳过 |
| **payOrder 状态迁移保护** | ✅ 通过 | 只允许待支付→待服务 |
| **refundOrder 状态迁移保护** | ✅ 通过 | 只允许已支付态→已退款 |
| **createOrder 事务 rollbackFor** | ❌ 失败 | 未指定 rollbackFor |
| **searchOrders 分页类型** | ❌ 失败 | Page<List<Order>> 类型不安全 |
| **cancelOrder 事务保护** | ❌ 失败 | 无事务注解 |
| **delete 关联校验** | ❌ 失败 | 无关联校验 |

### 5.5 前端护理任务页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **组件化拆分** | ✅ 通过 | BaseInfo/ServeProject/ExcuteAccord/CancelAccord |
| **条件渲染** | ✅ 通过 | 执行/取消记录按状态渲染 |
| **dataLoading 初始化** | ✅ 通过 | 开头赋值为 true |
| **多弹窗分离** | ✅ 通过 | 取消/改期/执行三个弹窗 |
| **操作失败提示** | ⚠️ 部分 | handleForbiddenSub 失败无提示 |
| **删除弹窗** | ❌ 失败 | dialogDeleteVisible 无对应模板 |
| **类型安全** | ❌ 失败 | route.query.id as string 断言不安全 |
| **错误处理** | ❌ 失败 | getBaseData 无错误处理 |

### 5.6 前端用户权限页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **左树右表布局** | ✅ 通过 | Tree + TableList |
| **多弹窗分离** | ✅ 通过 | 新增/编辑/删除/禁用/重置密码 |
| **表单校验完整** | ✅ 通过 | 手机号/邮箱正则 + 必填校验 |
| **禁用当前用户自动登出** | ✅ 通过 | 检测 userInfo.id 跳转登录 |
| **错误处理** | ❌ 失败 | getTableData/getTreeData/addUserDeta/delUserHandle 无错误提示 |
| **rowKey** | ❌ 失败 | rowKey="index" |
| **watch 性能** | ❌ 失败 | 整个 props 监听 |
| **默认值绑定** | ❌ 失败 | sex 默认值绑定到 dataState |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **补充 `nursingElderMapper`/`userService`/`nursingTaskMapper` 依赖注入注解**：添加 `@Resource` 或 `@Autowired`
- [ ] **补充 `createOrder` 事务 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **修复 `searchOrders` 分页参数类型**：`Page<List<Order>>` → `Page<Order>`
- [ ] **修复 `sex` 单选框默认值绑定**：`:default-value="formData.sex"`
- [ ] **修复 `route.query.id` 类型断言**：添加空值判断与类型收窄

### 6.2 短期（1-2 周）

- [ ] **将 `createOrder` 微信预创建移到事务外**或使用补偿机制
- [ ] **补充 `cancelOrder` 事务注解**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **补充 `delete` 关联校验**
- [ ] **补充 `doOrder(String)` 状态校验**
- [ ] **补充 `getById` IDOR 防护**
- [ ] **补充护理任务服务 IDOR 防护**
- [ ] **添加 `getBaseData` 错误处理**
- [ ] **添加 `handleForbiddenSub` 失败提示**
- [ ] **添加或删除 `dialogDeleteVisible` 对应模板**
- [ ] **补充用户权限页多个方法错误处理**
- [ ] **修复 `rowKey="index"`**
- [ ] **优化 `watch(props, ...)` 为特定属性监听**

### 6.3 中期（1-2 月）

- [ ] **统一依赖注入注解风格**：全部使用 `@Resource` 或 `@Autowired`
- [ ] **抽取 `PaymentStatus` 枚举**：替代魔法数字 1
- [ ] **清理 `handleReset` 冗余 delete 操作**
- [ ] **修复 `estimatedServerTime` 初始化类型**
- [ ] **清理 `selectedRowKeys` 默认值**
- [ ] **清理 `dataLoading` 重复赋值**

### 6.4 长期（2-3 月）

- [ ] **护理任务服务单元测试**：覆盖 cancelTask/rescheduleTask/executeTask/createMonthTask 各分支
- [ ] **订单服务集成测试**：覆盖 createOrder/cancelOrder/payOrder/refundOrder 各分支
- [ ] **前端护理任务页 E2E 测试**：覆盖取消/改期/执行流程
- [ ] **前端用户权限页 E2E 测试**：覆盖新增/编辑/删除/禁用/重置密码流程

---

_本轮审查方式：护理任务服务全量审计（NursingTaskServiceImpl 434 行，含状态机+任务生成算法）、订单服务全量审计（OrderServiceImpl 377 行，含 IDOR 防护+微信支付）、前端护理任务详情页审计（serve/task/details.vue 79 行 + 4 个子组件）、前端护理任务列表页审计（serve/task/index.vue 308 行 + DialogFormExecute.vue 203 行 + 3 个弹窗组件）、前端用户权限页审计（permission/user/index.vue 346 行 + DialogForm.vue 467 行 + TableList.vue 209 行 + Tree.vue）。_
