# 第五十九轮审查结果（订单服务+护理任务服务+前端订单与护理任务页面深度审计）

> 本轮重点：订单服务（OrderServiceImpl 376 行）、护理任务服务（NursingTaskServiceImpl 434 行）、前端订单列表与详情页面（order/order/）、前端护理任务列表与详情页面（serve/task/）。

---

## 一、订单服务模块审计

### 1.1 订单服务概览

**文件**：`OrderServiceImpl.java`（376行）

**核心方法**：
- `createOrder` - 创建订单（含 IDOR 校验、老人状态校验、微信预支付、账单生成）
- `cancelOrder` - 取消订单（含 IDOR 校验、账单关闭、微信关闭交易）
- `doOrder` - 完成订单（含 IDOR 校验）
- `getOrderById` - 获取订单详情（含 IDOR 校验）
- `payOrder` - 线上支付回调（状态机幂等、护理任务批量生成）
- `refundOrder` - 线上退款回调（状态机幂等、护理任务作废）
- `delete` - 删除订单（含 IDOR 校验）

### 1.2 设计亮点

- ✅ **ElderOwnershipGuard IDOR 防护**：创建订单时调用 `elderOwnershipGuard.assertOwns` 校验老人归属
- ✅ **assertOwnedByCurrentMember 归属校验**：cancelOrder/doOrder/getOrderById/delete 均校验订单属于当前会员
- ✅ **老人状态校验**：退住中（status=3）/已退住（status=5）不可下单
- ✅ **支付回调幂等**：`batchUpdateByTradingOrderNoSelective` 受影响行数为 0 时直接返回，避免重复生成护理任务
- ✅ **退款回调幂等**：同支付回调，受影响行数为 0 时跳过护理任务作废
- ✅ **状态机保护**：支付仅允许「待支付」→「待服务」；退款仅允许「待服务/服务中/已完成」→「已退款」
- ✅ **护理任务批量生成**：支付成功后批量插入护理任务

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`createOrder` 未指定 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class` | `OrderServiceImpl.java:95` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **`cancelOrder` 无事务注解**：方法内包含订单更新、账单更新、微信关闭交易，但无 `@Transactional` | `OrderServiceImpl.java:160-191` | 数据不一致 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 3 | **`cancelOrder` 微信关闭交易失败后无补偿**：`wechatWapPayHandler.closeTrading` 若抛异常，订单已关闭但微信交易未关闭 | `OrderServiceImpl.java:189` | 订单与微信交易状态不一致 | 添加重试或补偿机制 |
| 4 | **`createOrderCheck` 返回 null**：方法返回 `OrderVo` 但实际返回 null，前端可能 NPE | `OrderServiceImpl.java:366-375` | 前端空指针 | 返回校验结果对象或改为 void |
| 5 | **`searchOrders` 使用 `userId` 但未校验权限**：直接使用 `UserThreadLocal.getUserId()`，未校验是否为管理员 | `OrderServiceImpl.java:250` | 潜在越权 | 确认 Controller 层已校验 |

---

## 二、护理任务服务模块审计

### 2.1 护理任务服务概览

**文件**：`NursingTaskServiceImpl.java`（434行）

**核心方法**：
- `selectByPrimaryKey` - 查询任务详情（含护理等级名称、护理员姓名）
- `cancelTask` - 取消任务（状态机校验）
- `rescheduleTask` - 任务改期（状态机校验、参数校验）
- `executeTask` - 任务执行（状态机校验）
- `createMonthTask` - 生成月度护理任务（含入住配置、护理等级、护理计划校验）
- `getTasksByPage` - 分页查询任务

### 2.2 设计亮点

- ✅ **状态机常量抽取**：`NURSING_TASK_STATUS_PENDING/DONE/CANCELLED` 替代魔法数字
- ✅ **状态机校验**：cancelTask/rescheduleTask/executeTask 均校验任务状态必须为「待执行」
- ✅ **空值防御**：selectByPrimaryKey 中护理等级/入住配置为空时降级为不展示
- ✅ **createMonthTask 全面防御**：入住配置、费用开始时间、护理等级、护理计划、执行频次、执行时间、执行周期均做空值/合法性校验
- ✅ **事务保护**：`createMonthTask` 添加 `@Transactional(rollbackFor = Exception.class)`
- ✅ **跨年日期计算修正**：使用 `toEpochDay()` 避免 `getDayOfYear()` 跨年负数问题
- ✅ **日频次时间间隔修正**：使用 `Duration.between` 计算剩余小时数均分

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 6 | **`selectByPrimaryKey` 护理等级为空时仅日志**：若入住配置缺失导致护理等级不展示，前端可能显示空白 | `NursingTaskServiceImpl.java:86-97` | 用户体验问题 | 前端添加默认值展示 |
| 7 | **`createMonthTask` 执行时间格式校验不完整**：`executeTime.length() < 5` 仅校验长度，未校验格式是否为 `HH:mm` | `NursingTaskServiceImpl.java:278-281` | 格式错误时解析失败 | 添加正则校验 `^\d{2}:\d{2}$` |
| 8 | **`createMonthTask` 执行时间解析可能越界**：`executeTime.substring(0, 2)` 和 `executeTime.substring(3, 5)` 若格式不符可能解析错误 | `NursingTaskServiceImpl.java:287` | 时间解析错误 | 先校验格式再解析 |
| 9 | **`createTaskByMonth` span 计算逻辑复杂**：`monthEndTime.plusSeconds(1).getDayOfMonth() - executionTime.getDayOfMonth()` 语义不清 | `NursingTaskServiceImpl.java:322-323` | 可读性差、潜在逻辑错误 | 添加注释说明计算逻辑 |
| 10 | **`getTasksByPage` 未使用 status 参数**：方法签名包含 status 参数，但 `selectByParams` 未明确是否使用 | `NursingTaskServiceImpl.java:206-211` | 可能查询结果不准确 | 确认 Mapper SQL 是否使用 status |

---

## 三、前端订单列表页面审计

### 3.1 订单列表页概览

**文件**：`src/pages/order/order/index.vue`（208行）+ `constants.ts`（118行）

### 3.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList + SwitchBar 组件化
- ✅ **Tab 状态筛选**：使用 SwitchBar 切换订单状态
- ✅ **取消/退款弹窗**：Confirm + Refund 弹窗分离
- ✅ **防重复提交**：`isChick` 标志位 + 3 秒定时器

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 11 | **`dataLoading` 初始化为 false**：`getList` 方法开头 `dataLoading.value = false` 应为 `true` | `order/index.vue:90,96` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 12 | **`handleRefundSubmit` 成功后调用 `handleCancelClose`**：应调用 `handleRefundClose` 关闭退款弹窗 | `order/index.vue:176` | 退款弹窗不关闭 | 改为 `handleRefundClose()` |
| 13 | **`statusList[row.status].label` 可能 undefined**：若 row.status 不在 0-5 范围内，访问 `.label` 抛 NPE | `order/constants.ts:80` | 订单状态显示异常 | 添加默认值 `statusList[row.status]?.label || '未知'` |
| 14 | **`statusList[row.paymentStatus].label` 可能 undefined**：同 #13 | `order/constants.ts:106` | 交易状态显示异常 | 添加默认值 |

---

## 四、前端订单详情页面审计

### 4.1 订单详情页概览

**文件**：`src/pages/order/order/details.vue`（176行）

### 4.2 设计亮点

- ✅ **步骤条展示**：使用 `t-steps` 展示订单流程（已下单 → 已支付 → 已执行 → 已完成）
- ✅ **条件渲染**：根据订单状态动态展示不同记录（执行/取消/退款）
- ✅ **返回路径**：`/order/olist`

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`baseData.refundRecordVo.refundStatus` 可能 NPE**：`refundRecordVo` 初始化为 `{}`，但 `refundStatus` 可能为 undefined | `details.vue:65,78,104` | 条件判断异常 | 使用 `baseData.refundRecordVo?.refundStatus` 或确认后端始终返回 |
| 16 | **`baseData.tradingVo.updateTime` 可能 NPE**：`tradingVo` 初始化为 `{}`，但模板中直接访问 | `details.vue:13` | 时间显示异常 | 添加空值判断 |
| 17 | **`route.query.id as string` 类型断言不安全**：若 query.id 为 undefined 或 string[]，运行时报错 | `details.vue:158` | 页面崩溃 | 添加空值判断与类型校验 |
| 18 | **步骤条 `current` 直接等于 `status`**：若 status 为 5（已退款），`defaultCurrent=5` 但步骤条只有 5 项（0-4），导致步骤条异常 | `details.vue:167` | 步骤条显示异常 | 映射 status 到步骤条索引 |

---

## 五、前端护理任务列表页面审计

### 5.1 护理任务列表页概览

**文件**：`src/pages/serve/task/index.vue`（307行）+ `constants.ts`（188行）

### 5.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList + SwitchBar 组件化
- ✅ **多 Tab 状态筛选**：待执行/已执行/已取消
- ✅ **多弹窗分离**：取消/改期/执行弹窗分离
- ✅ **护理项目筛选**：`getProjectList` 获取护理项目列表

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 19 | **`dataLoading` 初始化为 true 但 finally 中重复赋值**：`getList` 开头 `dataLoading.value = true` 正确，但 finally 中重复赋值 false | `serve/task/index.vue:126,132` | 无实际影响但代码冗余 | 保留 finally 中的 false 即可 |
| 20 | **`handleReset` 中先赋值为空字符串再 delete**：`pagination.value.startTime = ''` 后再 `delete pagination.value.startTime` 冗余 | `serve/task/index.vue:234-241` | 代码冗余 | 仅保留 delete |
| 21 | **`handleSearch` 时间戳转换**：`new Date(params[0]).getTime()` 返回 number，但后端可能期望 LocalDateTime 格式 | `serve/task/index.vue:219-220` | 时间格式不匹配 | 确认后端接口期望格式 |
| 22 | **三套 COLUMNS 定义**：EXECUTE_COLUMNS/CANCEL_COLUMNS/COLUMNS 三套列定义重复度高 | `serve/task/constants.ts` | 代码重复 | 抽取公共列 + 差异化覆盖 |

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 22 项 | NPE、状态不一致、代码冗余、前端异常 |

### 6.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`cancelOrder` 无事务注解**（#2）：订单更新、账单更新、微信关闭事务不一致
2. **`handleRefundSubmit` 成功后调用 `handleCancelClose`**（#13）：退款弹窗不关闭
3. **`statusList[row.status].label` 可能 undefined**（#13、#14）：订单/交易状态显示异常
4. **步骤条 `current` 直接等于 `status`**（#18）：status=5 时步骤条异常

**中等优先级（1-2 周）**：
- `createOrder`/`createOrderCheck` 事务/返回值问题（#1、#4）
- `cancelOrder` 微信关闭交易失败无补偿（#3）
- `createMonthTask` 执行时间格式校验不完整（#7、#8）
- `dataLoading` 初始化错误（#11）
- `baseData.refundRecordVo` NPE 风险（#15、#16）
- `route.query.id` 类型断言不安全（#17）

**低优先级（1 个月）**：
- `selectByPrimaryKey` 护理等级为空时前端展示（#6）
- `createTaskByMonth` span 计算逻辑复杂（#9）
- `getTasksByPage` status 参数确认（#10）
- `handleReset` 代码冗余（#20）
- 三套 COLUMNS 定义重复（#22）

### 6.3 订单服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **IDOR 防护** | ✅ 通过 | ElderOwnershipGuard + assertOwnedByCurrentMember |
| **老人状态校验** | ✅ 通过 | 退住中/已退住不可下单 |
| **支付回调幂等** | ✅ 通过 | 受影响行数为 0 时跳过 |
| **退款回调幂等** | ✅ 通过 | 同支付回调 |
| **状态机保护** | ✅ 通过 | 支付/退款仅允许特定状态迁移 |
| **事务保护** | ❌ 失败 | cancelOrder 无事务 |

### 6.4 护理任务状态机检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **状态机常量** | ✅ 通过 | PENDING/DONE/CANCELLED |
| **cancelTask 状态校验** | ✅ 通过 | 仅允许「待执行」取消 |
| **rescheduleTask 状态校验** | ✅ 通过 | 仅允许「待执行」改期 |
| **executeTask 状态校验** | ✅ 通过 | 仅允许「待执行」执行 |
| **createMonthTask 空值防御** | ✅ 通过 | 全面防御 |
| **跨年日期计算** | ✅ 通过 | 使用 toEpochDay() |
| **日频次时间间隔** | ✅ 通过 | 使用 Duration.between |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **修复 `cancelOrder` 事务注解**：添加 `@Transactional(rollbackFor = Exception.class)`
- [ ] **修复 `handleRefundSubmit` 关闭弹窗**：改为 `handleRefundClose()`
- [ ] **修复 `statusList` 默认值**：添加 `|| '未知'`
- [ ] **修复步骤条 current 映射**：映射 status 到步骤条索引

### 7.2 短期（1-2 周）

- [ ] **补充 `createOrder` 事务 rollbackFor**
- [ ] **修复 `createOrderCheck` 返回值**：返回校验结果对象
- [ ] **添加 `cancelOrder` 微信关闭交易失败补偿**
- [ ] **补充 `createMonthTask` 执行时间格式正则校验**
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `baseData.refundRecordVo` 空值判断**
- [ ] **添加 `route.query.id` 空值判断**

### 7.3 中期（1-2 月）

- [ ] **简化 `createTaskByMonth` span 计算逻辑**
- [ ] **确认 `getTasksByPage` status 参数使用**
- [ ] **抽取公共 COLUMNS 定义**
- [ ] **清理 `handleReset` 冗余代码**

### 7.4 长期（2-3 月）

- [ ] **订单服务单元测试**：覆盖 createOrder/cancelOrder/payOrder/refundOrder
- [ ] **护理任务状态机集成测试**：覆盖 cancelTask/rescheduleTask/executeTask
- **前端订单/护理任务 E2E 测试**：覆盖下单/支付/取消/退款流程

---

_本轮审查方式：订单服务全量审计（OrderServiceImpl 376 行）、护理任务服务全量审计（NursingTaskServiceImpl 434 行）、前端订单列表页面审计（order/order/index.vue + constants.ts）、前端订单详情页面审计（order/order/details.vue）、前端护理任务列表页面审计（serve/task/index.vue + constants.ts）。_
