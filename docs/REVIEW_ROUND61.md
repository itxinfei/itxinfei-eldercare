# 第六十一轮审查结果（退住结算服务资金安全核心+前端护理计划与护理项目页面深度审计）

> 本轮重点：退住结算服务（RetreatSettlementServiceImpl 514 行，资金安全核心）、前端护理计划列表页（serve/plan/nurse/index.vue 282 行）、前端护理项目列表页（serve/plan/project/index.vue 244 行）、前端房间类型常量（liveIn/bed/houseType/constants.ts）。

---

## 一、退住结算服务模块审计（资金安全核心）

### 1.1 退住结算服务概览

**文件**：`RetreatSettlementServiceImpl.java`（514行）

**核心方法**：
- `retreatSettlement` - 退住清算查询（应退/欠费/余额/未缴订单）
- `retreatClearingBill` - 退住清算账单（押金转预交款/应退转预交款/预交款抵扣欠费/删除护理任务）
- `getOrCreateBalance` - 余额兜底获取
- `getDueBack` - 应退月度账单查询
- `getArrearage` - 欠费月度账单（欠费转应退）
- `prepaidAmountToArrearage` - 预交款抵扣欠费
- `processArrearageBill` - 单张欠费账单抵扣
- `buildRefundRecord` - 退款记录构造
- `dueBackToPrepaidAmount` - 应退转预交款

### 1.2 设计亮点

- ✅ **负数退款保护**：`refundAmount` 为负时截断为 0 并打告警日志，避免多退资损
- ✅ **负净额保护**：退款 - 扣减为负时截断为 0，避免虚增余额
- ✅ **BigDecimal.ZERO 常量**：统一使用 `BigDecimal.ZERO`，避免 `new BigDecimal(0)`
- ✅ **ChronoUnit 天数计算**：使用 `ChronoUnit.DAYS.between` 避免跨月 `getDayOfMonth()` 相减为负
- ✅ **BillAmountCalc 公式固化**：月摊销成本、应退金额等复用固化公式（含防除零）
- ✅ **BillStatus 使用 getOrdinal()**：统一使用 `getOrdinal()` 避免写入错误状态码
- ✅ **欠费转应退联动**：欠费账单多付部分自动转为应退
- ✅ **余额兜底**：`getOrCreateBalance` 在余额不存在时返回全 0 对象
- ✅ **全额退款同步归零**：全额退款时 `currentCost`/`billAmount`/`payableAmount` 同步归零，避免重复扣费
- ✅ **批量插入**：交易单/退款记录使用 `insertBatch` 批量写入

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`retreatClearingBill` 无事务注解**：包含押金转预交款、应退转预交款、预交款抵扣欠费、删除护理任务 4 个关键步骤，但无 `@Transactional` | `RetreatSettlementServiceImpl.java:119-149` | 数据不一致（如预交款抵扣成功但删除任务失败，或反之） | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **`prepaidAmountToArrearage` 无事务**：批量插入交易单 + 退款记录 + 保存余额，无事务保护 | `RetreatSettlementServiceImpl.java:277-289` | 交易单/退款记录已插入但余额未更新（或反之） | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 3 | **`dueBackToPrepaidAmount` 无事务**：批量插入退款记录 + 保存余额，无事务保护 | `RetreatSettlementServiceImpl.java:415-511` | 退款记录已插入但余额未更新 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 4 | **`retreatSettlement` 无 IDOR 防护**：任意登录用户可查询任意老人退住清算信息（含余额/欠费/应退敏感数据） | `RetreatSettlementServiceImpl.java:72-116` | 越权查看他人财务数据 | 添加归属校验或确认 Controller 层已校验 |
| 5 | **`retreatClearingBill` 无 IDOR 防护**：任意用户可操作任意老人退住清算（资金流转） | `RetreatSettlementServiceImpl.java:119-149` | 越权操作他人资金 | 添加归属校验（校验 elderId 属于当前操作人） |
| 6 | **删除护理任务在资金操作之后**：`retreatClearingBill` 先做资金流转再删除护理任务，若删除失败则资金已清算但任务仍在 | `RetreatSettlementServiceImpl.java:142-148` | 资金已清算但护理任务仍生成 | 将删除任务放在清算验证通过后、资金操作之前，或添加补偿机制 |
| 7 | **`balanceService.save` 覆盖式更新**：直接 `save(balance)` 全字段更新，并发清算时可能覆盖他人变更 | `RetreatSettlementServiceImpl.java:288,506` | 并发资损 | 使用原子增量操作或乐观锁 |
| 8 | **`refundRecordMapper.insertBatch` 无幂等校验**：重复调用 `retreatClearingBill` 会重复插入退款记录 | `RetreatSettlementServiceImpl.java:285-287,510` | 重复退款记录 | 添加唯一索引或幂等校验（如 elderId + billNo 唯一） |
| 9 | **`tradingMapper.insertBatch` 无幂等校验**：同上 | `RetreatSettlementServiceImpl.java:283-284` | 重复交易单 | 添加唯一索引或幂等校验 |
| 10 | **`processArrearageBill` 中 `new BigDecimal(0)` 仍存在 2 处** | `RetreatSettlementServiceImpl.java:319,335` | 代码不一致 | 改为 `BigDecimal.ZERO` |

---

## 二、前端护理计划列表页审计

### 2.1 护理计划列表页概览

**文件**：`src/pages/serve/plan/nurse/index.vue`（282行）

### 2.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList + DialogFrom + Delete + Forbidden 组件化
- ✅ **多弹窗分离**：新增/编辑/查看/删除/禁用弹窗分离
- ✅ **操作失败提示**：`handleAdd`/`handleEditForm` 失败时展示 `res.msg`
- ✅ **清空搜索字段**：`handleClear` 删除对应字段后刷新

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 11 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true`，finally 中重复赋值 false 导致 loading 状态失效 | `serve/plan/nurse/index.vue:119,125` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 12 | **`getAllProject` 未处理失败**：`res.code === 200` 仅处理成功，失败时无提示 | `serve/plan/nurse/index.vue:130-134` | 用户看不到项目列表加载失败 | 添加 else 分支提示 |
| 13 | **`handleClose` 重复刷新**：关闭弹窗时调用 `getAllProject()` + `getList()` 两次请求 | `serve/plan/nurse/index.vue:195-198` | 性能浪费 | 仅保留 `getList()`，项目列表变化时再刷新 |
| 14 | **`handleForbiddenSub` 失败无提示**：`planStatus` 失败时无错误提示 | `serve/plan/nurse/index.vue:167-178` | 用户无法感知操作失败 | 添加 else 分支 + MessagePlugin.error |

---

## 三、前端护理项目列表页审计

### 3.1 护理项目列表页概览

**文件**：`src/pages/serve/plan/project/index.vue`（244行）

### 3.2 设计亮点

- ✅ **标准列表页模式**：与护理计划页一致
- ✅ **操作失败提示**：`handleAdd`/`handleEditForm` 失败时展示 `res.msg`
- ✅ **清空搜索字段**：`handleClear` 删除对应字段后刷新

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：同 #11 | `serve/plan/project/index.vue:103,110` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 16 | **`handleClose` 不刷新列表**：关闭弹窗时不调用 `getList()`，新增/编辑后需手动刷新 | `serve/plan/project/index.vue:171-174` | 数据不刷新 | 添加 `getList()` 调用（与护理计划页保持一致） |
| 17 | **`handleForbiddenSub` 失败无提示**：同 #14 | `serve/plan/project/index.vue:144-155` | 用户无法感知操作失败 | 添加 else 分支 + MessagePlugin.error |

---

## 四、总结

### 4.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 17 项 | 资金安全（事务缺失、IDOR）、前端 loading 失效、错误处理缺失 |

### 4.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`retreatClearingBill` 无事务注解**（#1）：押金转预交款/应退转预交款/预交款抵扣欠费/删除护理任务 4 步无事务保护，资金不一致风险
2. **`prepaidAmountToArrearage` 无事务**（#2）：批量插入交易单+退款记录+保存余额无事务保护
3. **`dueBackToPrepaidAmount` 无事务**（#3）：批量插入退款记录+保存余额无事务保护
4. **`retreatClearingBill` 无 IDOR 防护**（#5）：越权操作他人退住清算（资金流转）
5. **`retreatSettlement` 无 IDOR 防护**（#4）：越权查看他人余额/欠费/应退敏感数据

**中等优先级（1-2 周）**：
- `balanceService.save` 覆盖式更新（#7）
- 删除护理任务在资金操作之后（#6）
- 退款记录/交易单无幂等校验（#8、#9）
- `dataLoading` 初始化错误（#11、#15）
- `handleForbiddenSub` 失败无提示（#14、#17）

**低优先级（1 个月）**：
- `getAllProject` 未处理失败（#12）
- `handleClose` 重复刷新/不刷新（#13、#16）
- `new BigDecimal(0)` 仍存在（#10）

### 4.3 退住结算服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **负数退款保护** | ✅ 通过 | 负数截断为 0 + 告警日志 |
| **负净额保护** | ✅ 通过 | 退款-扣减为负截断为 0 |
| **月摊销公式** | ✅ 通过 | BillAmountCalc.monthlyProratedCost |
| **天数计算** | ✅ 通过 | ChronoUnit.DAYS.between |
| **欠费转应退联动** | ✅ 通过 | 多付自动转应退 |
| **全额退款同步归零** | ✅ 通过 | currentCost/billAmount/payableAmount 归零 |
| **事务保护** | ❌ 失败 | 3 个核心方法无事务 |
| **IDOR 防护** | ❌ 失败 | 查询+操作均无归属校验 |
| **幂等性** | ❌ 失败 | 退款记录/交易单无幂等校验 |
| **并发安全** | ⚠️ 部分 | balanceService.save 覆盖式更新 |

### 4.4 前端护理模块检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **错误提示** | ⚠️ 部分 | 新增/编辑有提示，删除/禁用无提示 |
| **关闭弹窗刷新** | ⚠️ 部分 | 护理计划重复刷新，护理项目不刷新 |
| **标准列表页模式** | ✅ 通过 | SearchFormBox + TableList + 多弹窗 |

---

## 五、优化建议

### 5.1 立即（部署前必须）

- [ ] **添加 `retreatClearingBill` 事务注解**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **添加 `prepaidAmountToArrearage` 事务注解**
- [ ] **添加 `dueBackToPrepaidAmount` 事务注解**
- [ ] **添加 `retreatSettlement`/`retreatClearingBill` IDOR 防护**：校验 elderId 归属
- [ ] **添加退款记录/交易单幂等校验**：唯一索引或幂等拦截

### 5.2 短期（1-2 周）

- [ ] **修复 `balanceService.save` 并发覆盖**：改用原子增量或乐观锁
- [ ] **调整删除护理任务时机**：移到清算验证通过后、资金操作之前
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `handleForbiddenSub` 失败提示**
- [ ] **统一 `handleClose` 刷新逻辑**

### 5.3 中期（1-2 月）

- [ ] **抽取 `new BigDecimal(0)` 为 `BigDecimal.ZERO`**
- [ ] **退住清算集成测试**：覆盖押金转预交款/应退转预交款/预交款抵扣/欠费转应退
- [ ] **前端护理模块 composable 抽取**：useNursingPlan / useNursingProject

### 5.4 长期（2-3 月）

- [ ] **退住结算服务并发测试**：模拟并发清算场景
- [退住结算服务对账机制**：定期核对退款记录与余额变动

---

_本轮审查方式：退住结算服务全量审计（RetreatSettlementServiceImpl 514 行，资金安全核心）、前端护理计划列表页审计（serve/plan/nurse/index.vue 282 行）、前端护理项目列表页审计（serve/plan/project/index.vue 244 行）、前端房间类型常量审计（liveIn/bed/houseType/constants.ts）。_
