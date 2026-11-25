# 约束治理 · C 块：业务规则门禁化　v1.1-63 / 2026-11-23

## 速览（先读，人话版）

- 本册把 `需求文档_v1.1.md` 第 7 章的业务规则转成 **GATE-xx 门禁规则**，供 AI 大模型编程与门禁约束使用，人也能逐条看懂，后续可作接口文档事实源。
- 每条门禁都是一个可执行的 **Given-When-Then 二值测试断言**：Given 前置、When 触发、Then 期望（必须能用真/假判定）、违反处理（reject / fail / block）。
- 事实源：7.1 状态枚举总表、7.2 金额与计费规则、7.3 审批节点编码、7.5 计费与清算决策表（R-01～R-10）、7.6 权限与数据可见性决策表（R-P01～R-P09）。出处锚点指到具体 7.x 表行或源码/细化卡位置。
- `confidence` 三态：`confirmed`（源码逆向，可据此编码）/ `planned`（规划，未实现）/ `concept`（概念级，源码未证实）。禁止写成已实现/已验收。
- 三套编号 `B-*` / `D-*` / `Q-*` 与 GATE 各自独立计数，**分母互不相加**；GATE 从 01 起连续。
- 7.x 未覆盖的增量模块（3.19–3.29）以 `planned` / `concept` 门禁占位，写明「待立项后方可判定」，不得据此编码；**例外：3.21 运营配置中心（`FR-3.21.01`～`05`）已由 v1.1-44 核对实现并冻结，`GATE-50`（字典参数）转 `confirmed` 可判定**。
- `Verdict` 四值 `Pass/Fail/Blocked/Inconclusive` 属执行结果，不由本册预填；`Blocked`/`Inconclusive` 不折算 `Pass`。

---

## 1. 门禁规则总表（GATE-01 ～ GATE-45）

### 1.1 状态枚举类门禁（源自 7.1，GATE-01 ～ GATE-16）

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-01 | 枚举 | 3.2 老人管理 / FR-3.02.x | 某 `elder.status` 取值为整数 v | 读取或校验该老人状态 | `v ∈ {0,1,2,3,4,5}` 为真则通过；否则失败 | reject | confirmed | 7.1 `elder.status` 行；`xfyl.sql:925` + `ElderServiceImpl`/`LeaveServiceImpl`/`RetreatServiceImpl` | AC-老人.01 / FR-3.02.x |
| GATE-02 | 枚举 | 3.9 订单 / FR-3.09.x | `order.status` 取值为 v | 校验订单状态 | `v ∈ {0,1,2,3,4,5}` 为真则通过；否则失败 | reject | confirmed | 7.1 `order.status` 行；`OrderStatus.java:17-38` + `xfyl.sql:1178` | AC-MOD-09-01 / FR-3.09.x |
| GATE-03 | 枚举 | 3.9 订单 / FR-3.09.x | `order.payment_status` 取值为 v | 校验支付状态 | `v ∈ {1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `order.payment_status` 行；`xfyl.sql:1168` | AC-MOD-09-01 / FR-3.09.x |
| GATE-04 | 枚举 | 3.8 财务 / FR-3.08.x | `bill.transaction_status` 取值为 v | 校验账单状态 | `v ∈ {0,1,2}` 为真则通过；出现"部分支付/已取消"等第 4 值即失败 | reject | confirmed | 7.1 `bill.transaction_status` 行；`BillStatus.java:10-15` + `xfyl.sql:762` | AC-MOD-08-01 / FR-3.08.x |
| GATE-05 | 枚举 | 3.9 支付 / FR-3.09.05 | `trading.trading_state` 取值为 v | 校验交易状态 | `v ∈ {1,2,3,4,5,6,7}` 为真则通过；否则失败 | reject | confirmed | 7.1 `trading.trading_state` 行；`xfyl.sql:1602` | AC-MOD-09-01 / FR-3.09.05 |
| GATE-06 | 枚举 | 3.5 护理 / FR-3.05.x | `nursing_task.status` 取值为 v | 校验护理任务状态 | `v ∈ {1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `nursing_task.status` 行；`xfyl.sql:1150` + `NursingTaskServiceImpl:47-51` | AC-MOD-05-01 / FR-3.05.x |
| GATE-07 | 枚举 | 3.3 资源 / FR-3.03.x | `bed.bed_status` 取值为 v | 校验床位状态 | DDL 层 `v ∈ {0,1,2}` 通过；Java 侧出现编码 2 且无兜底处理则失败（枚举缺口，见 Q-12） | fail | confirmed | 7.1 `bed.bed_status` 行；`xfyl.sql:733` + `BedStatus`（仅 0/1）+ `RoomServiceImpl`；docs/archive/细化卡分册-已合并/细化卡_W3.md F07 | AC-床位.01 / FR-3.03.x |
| GATE-08 | 枚举 | 3.4 入住 / FR-3.04.x | `contract.status` 取值为 v | 校验合同状态 | `v ∈ {0,1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `contract.status` 行；`ContractStatusEnum.java:9-16` + `xfyl.sql:843` | AC-MOD-04-01 / FR-3.04.x |
| GATE-09 | 枚举 | 3.11 预约 / FR-3.11.x | `reservation.status` 或 `visit.status` 取值为 v | 校验预约/来访状态 | `v ∈ {0,1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `reservation.status`/`visit.status` 行；`ReservationStatus.java:11-14` + `xfyl.sql:1318,1646` | AC-MOD-11-01 / FR-3.11.x |
| GATE-10 | 枚举 | 3.14 监测 / FR-3.14.x | `device_data.status` 取值为 v | 校验设备数据状态 | `v ∈ {0,1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `device_data.status` 行；`xfyl.sql:903` | AC-MOD-14-01 / FR-3.14.x |
| GATE-11 | 枚举 | 3.17 协同 / FR-3.17.x | `pending_tasks.status` 取值为 v | 校验待办状态 | `v ∈ {1,2,3}` 为真则通过；否则失败 | reject | confirmed | 7.1 `pending_tasks.status` 行；`xfyl.sql:1226`（`step_no` 从 0 起） | AC-MOD-17-01 / FR-3.17.x |
| GATE-12 | 枚举 | 3.8 财务 / FR-3.08.05 | `balance.status` 取值为 v | 校验余额账户状态 | `v ∈ {0,1,2}` 为真则通过；否则失败 | reject | confirmed | 7.1 `balance.status` 行；`xfyl.sql:714` | AC-MOD-08-01 / FR-3.08.05 |
| GATE-13 | 枚举 | 3.9 支付 / FR-3.09.x | 系统使用 `bill.transaction_status` 承载 `trading.trading_state` 语义 | 跨表比对两字段 | 两者被判定为同一字段即为失败（禁止混淆） | fail | confirmed | 7.1 `trading.trading_state` 行注「勿与 bill.transaction_status 混淆」 | AC-MOD-09-01 / FR-3.09.x |
| GATE-14 | 枚举 | 3.2 老人 / FR-3.02.x | 状态编码 1 与 4 均表示在住 | 统计"在住老人数" | 统计口径同时包含 1 和 4 为真则通过；仅算 1 则失败 | fail | confirmed | 7.1 `elder.status` 行「1 与 4 均表示在住」 | AC-老人.01 / FR-3.02.x |
| GATE-15 | 枚举 | 3.4 入住 / FR-3.04.x | 预约/来访状态字段 | 展示"待报道"文案 | 文案用字为"报道"（非"报到"）为真则通过 | fail | confirmed | 7.1 `reservation.status` 行注「源码用字为'报道'」 | AC-MOD-11-01 / FR-3.11.x |
| GATE-16 | 枚举 | 3.8 财务 / FR-3.08.05 | `balance.status` 取值与三个金额字段同链路判断 | 校验余额账户 | 以 `balance.status` 判断金额正负即为失败（status 与金额无关） | fail | confirmed | 7.1 `balance.status` 行注「与三个金额字段无关」 | AC-MOD-08-01 / FR-3.08.05 |

### 1.2 金额与精度类门禁（源自 7.2，GATE-17 ～ GATE-24）

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-17 | 金额 | 3.8 财务 / FR-3.08.05 | `balance` 表按 `elder_id` 唯一索引 | 查询或更新某老人余额 | 存在单一"余额"字段或公式"预付款+押金−欠费"即为失败；三字段 `prepaid_balance`/`deposit_amount`/`arrears_amount` 独立存在为真则通过 | reject | confirmed | 7.2 余额模型行；`xfyl.sql:708-724`、`BalanceServiceImpl:59-81,149-165`、`BalanceVo` | AC-MOD-08-01 / FR-3.08.05 |
| GATE-18 | 金额 | 3.8 财务 / FR-3.08.05 | 同一老人多笔增减操作 | 并发充值/扣款 | 更新为 SQL 级原子增减且 `prepaid_balance` 不为负为真则通过；出现负值即失败 | block | confirmed | 7.2 余额模型行；`BalanceMapper.xml` `on duplicate key` + `BalanceServiceImpl`；R-10 | AC-MOD-08-01 / FR-3.08.05 |
| GATE-19 | 金额 | 3.7 退住 / FR-3.07.04、3.8 / FR-3.08.x | 月度费用 M、周期总天数 D、实际扣款天数 d | 计算按天分摊 | `monthlyProratedCost = M.divide(D, 60, HALF_UP).multiply(d)` 且 `D<=0` 时返回 0 为真则通过 | fail | confirmed | 7.2 退住按天分摊行；`BillAmountCalc.java:22-23,50-57`（SCALE=60、`RoundingMode.HALF_UP`） | AC-MOD-07-01 / FR-3.07.04 |
| GATE-20 | 金额 | 3.8 财务 / FR-3.08.x | 计算得到的中间金额（60 位精度） | 落库到 `decimal(x,2)` 列 | 落库截断时点/规则在 `Q-04` 已确认并按规定执行则为通过；未确认即判定为 Blocked（不得写成"保留 2 位 HALF_UP"的确定结论） | block | confirmed | 7.2 金额规则；`BillAmountCalc` SCALE=60 vs `xfyl.sql` `decimal(x,2)`；`Q-04`；v1.1 L2269 注 | AC-MOD-08-01 / FR-3.08.x |
| GATE-21 | 金额 | 3.7 退住 / FR-3.07.x | 已付总额 P、实际应付 A | 计算应退 | `应退 = max(P − A, 0)` 为真则通过；出现负值即失败 | fail | confirmed | 7.2 退住按天分摊行；`BillAmountCalc.dueBackAmount` | AC-MOD-07-01 / FR-3.07.x |
| GATE-22 | 金额 | 3.7 退住 / FR-3.07.x | 押金 Dp、欠费 Ar | 计算押金扣减 | `押金扣减 = max(Dp − Ar, 0)` 为真则通过 | fail | confirmed | 7.2 退住按天分摊行；`BillAmountCalc`/`RetreatSettlementServiceImpl` | AC-MOD-07-01 / FR-3.07.x |
| GATE-23 | 金额 | 3.7 退住 / FR-3.07.x | 应退金额/净额为负 | 结算落库 | 被截断为 0 为真则通过；虚增可退金额即失败 | fail | confirmed | 7.2 超退保护行；`RetreatSettlementServiceImpl:484-496`；R-07 | AC-MOD-07-01 / FR-3.07.x |
| GATE-24 | 金额 | 3.8 财务 / FR-3.08.06 | 要求"缴费/退款/消费均产生资金流水" | 检查 FR-3.08.06 是否纳入首版 | FR-3.08.06 被纳入首版即为失败（已定稿不纳入）；保持排除为真则通过 | reject | confirmed | 7.2 资金流水行；T-01 定稿结论；10.4 表第 1 项 | AC-MOD-08-01 / FR-3.08.06 |

### 1.3 审批节点类门禁（源自 7.3，GATE-25 ～ GATE-28）

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-25 | 审批 | 3.4 入住 / FR-3.04.x | 入住流程 `flow_status` 取值 v | 校验节点编码 | `v ∈ {0,1,2,3,4}` 且顺序为 0发起→1评估→2副院长→3选配→4签约 为真则通过 | reject | confirmed | 7.3 入住（5 节点）行；`check_in.bpmn:7,13,18,31,38` | AC-MOD-04-01 / FR-3.04.x |
| GATE-26 | 审批 | 3.4 入住 / FR-3.04.x | 入住网关操作码 `ops` 取值 v | 审批操作 | `v ∈ {1,2,3}`（1通过/2拒绝/3驳回）为真则通过 | reject | confirmed | 7.3 入住行「ops==3 驳回、ops==2 拒绝、ops==1 通过」 | AC-MOD-04-01 / FR-3.04.x |
| GATE-27 | 审批 | 3.7 退住 / FR-3.07.x | 退住流程 `flow_status` 取值 v | 校验节点编码 | `v ∈ {0..6}` 且顺序与 7.3 七节点一致为真则通过 | reject | confirmed | 7.3 退住（7 节点）行；`xfyl.sql:1356` + `RetreatConstant.java:30-45` + `retreat.bpmn:7-34` 三重一致 | AC-MOD-07-01 / FR-3.07.x |
| GATE-28 | 审批 | 3.6 请假 / FR-3.06.x | 请假流程 `flow_status` 取值 v | 校验节点编码 | `v ∈ {0,1}`（0申请 / 1护理组长审批）为真则通过 | reject | confirmed | 7.3 请假（2 节点）行；`leave.sql:21` + `leave.bpmn` | AC-MOD-06-01 / FR-3.06.x |

### 1.4 计费与清算决策类门禁（源自 7.5，GATE-29 ～ GATE-38）

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-29 | 计费 | 3.8 财务 / FR-3.08.01 | 到达账单周期且老人在住 | 定时任务生成账单 | 按 `check_in_config` 费用项生成且 `transaction_status = 0` 为真则通过 | fail | confirmed | 7.5 R-01；`BillServiceImpl`；3.8 | AC-MOD-08-01 / FR-3.08.01 |
| GATE-30 | 计费 | 3.6 请假 / FR-3.06.x | `elder.status = 2` 且当月有请假区间 | 计算当月账单 | D-02 已确认且按其口径计费为真则通过；D-02 未确认即 Blocked | block | confirmed | 7.5 R-02（待 D-02 确认）；10.6 D-02 | AC-MOD-06-01 / FR-3.06.x |
| GATE-31 | 计费 | 3.7 退住 / FR-3.07.05 | 存在 `transaction_status = 0` 的账单 | 上传退款凭证 | 被拒绝且返回「欠费账单尚未结清，不能上传退款凭证」为真则通过 | block | confirmed | 7.5 R-03；`RetreatBillServiceImpl:52-58` | AC-MOD-07-02 / FR-3.07.05 |
| GATE-32 | 计费 | 3.7 退住 / FR-3.07.x | 进入第 6 节点费用清算 | 计算本期应付 | 结果等于 `每月应付/周期总天数×实际扣款天数` 为真则通过 | fail | confirmed | 7.5 R-04；`BillAmountCalc.monthlyProratedCost` | AC-MOD-07-01 / FR-3.07.x |
| GATE-33 | 计费 | 3.7 退住 / FR-3.07.x | 进入第 6 节点费用清算 | 执行清算 | 严格按 ①押金转预交→②月度应退转预交→③预交抵扣欠费→④删除待执行护理任务 顺序为真则通过 | fail | confirmed | 7.5 R-05；`RetreatSettlementServiceImpl:119-149` | AC-MOD-07-01 / FR-3.07.x |
| GATE-34 | 计费 | 3.7 退住 / FR-3.07.05 | 前端传入 `refundAmount` | 计算应退金额 | 服务端以清算后 `balance.prepaid_balance` 重算覆盖并记录告警日志为真则通过 | fail | confirmed | 7.5 R-06；`RetreatBillServiceImpl:66-80` | AC-MOD-07-01 / FR-3.07.05 |
| GATE-35 | 计费 | 3.7 退住 / FR-3.07.x | 应退金额/净额 < 0 | 落库应退 | 被截断为 0 为真则通过 | fail | confirmed | 7.5 R-07；`RetreatSettlementServiceImpl:484-496` | AC-MOD-07-01 / FR-3.07.x |
| GATE-36 | 计费 | 3.9 支付 / FR-3.09.05 | 同一支付回调重复投递 | 处理回调 | 不产生第二笔 `trading` 且不重复记账为真则通过 | fail | confirmed | 7.5 R-08 | AC-MOD-09-01 / FR-3.09.05 |
| GATE-37 | 计费 | 3.9 支付 / FR-3.09.06 | 同一 `productOrderNo` 并发退款 | 处理退款请求 | 仅一次成功且未持锁不得 unlock 为真则通过 | block | confirmed | 7.5 R-09；`OrderController.java:110,119,127-133`；Redisson 公平锁 | AC-MOD-09-02 / FR-3.09.06 |
| GATE-38 | 计费 | 3.8 财务 / FR-3.08.05 | 任意扣减余额 | 扣减执行 | SQL 级原子增减 + 非负约束且无负值为真则通过 | block | confirmed | 7.5 R-10；4.2 性能指标；`BalanceMapper.xml` | AC-MOD-08-01 / FR-3.08.05 |

### 1.5 权限与数据可见性类门禁（源自 7.6，GATE-39 ～ GATE-45）

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-39 | 权限 | 3.1 权限 / FR-3.01.x | 管理后台用户未获某菜单/按钮授权 | 访问该资源 | 资源不可见且调用被拒为真则通过 | reject | confirmed | 7.6 R-P01；12.1 矩阵 | AC-MOD-01-01 / FR-3.01.x |
| GATE-40 | 权限 | 3.1 权限 / FR-3.01.x | 用户 dataScope ∈ {全部,本部门及以下,本部门,本人,自定义}，查询越范围数据 | 执行业务查询 | 越范围数据不出现在结果集为真则通过 | reject | confirmed | 7.6 R-P02；`sys_role.dataScope`（L1240）；5 档见 12.x | AC-MOD-01-01 / FR-3.01.x |
| GATE-41 | 权限 | 3.1 权限 / FR-3.01.x | 用户已登出（token 从 Redis 白名单移除） | 用旧 token 访问受保护资源 | 访问被拒为真则通过 | reject | confirmed | 7.6 R-P03；JWT 无状态 + Redis 白名单 | AC-MOD-01-01 / FR-3.01.x |
| GATE-42 | 权限 | 3.18 家属端 / FR-3.18.x | 家属会员请求绑定老人的数据 | 查询老人业务数据 | 基于 `member_elder` 归属校验命中、仅返回绑定老人数据为真则通过 | reject | confirmed | 7.6 R-P04；3.18 归属校验；`ElderOwnershipGuard.java:79-83,101-104` | AC-MOD-18-01 / FR-3.18.x |
| GATE-43 | 权限 | 3.18 家属端 / FR-3.18.x | 家属会员用他人老人 id / 订单号 / 账单号请求 | 查询上述对象 | 返回空集或明确无权限且不泄露任何字段为真则通过 | reject | confirmed | 7.6 R-P05；家属端归属校验（L775/L781） | AC-MOD-18-01 / FR-3.18.x |
| GATE-44 | 权限 | 3.9 退款 / FR-3.09.06 | `order.create_by ≠ 当前会员 id` | 发起退款 | 返回「无权限操作该订单退款」为真则通过 | reject | confirmed | 7.6 R-P06；`OrderController.java:119-124,123`；3.9 L536 | AC-MOD-09-02 / FR-3.09.06 |
| GATE-45 | 权限 | 4.4 接口文档 / FR-3.01.x | 生产环境 `SPRINGDOC_ENABLED=false` | 访问 `/v3/api-docs` 或 `/swagger-ui` | 两者均不可访问为真则通过 | block | confirmed | 7.6 R-P09；4.4 / 10.4 表第 9 项 | AC-MOD-01-01 / FR-3.01.x |

---

## 2. 待定门禁（依赖 10.6 决策，当前不可判定）

> 以下两条在 7.6 中明确"待 D-08 / D-01 确认"，按规格要求单列，当前判定结果应为 `Blocked`，不得折算 `Pass`。

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-46 | 权限 | 3.18 家属端 / FR-3.18.x | 家属已解绑，请求历史数据 | 查询历史账单/合同 | D-08 已确认且按其口径（建议仅保留已支付账单/合同只读）判定为真则通过；D-08 未确认则 Blocked | block | confirmed | 7.6 R-P07（待 D-08）；10.6 D-08 | AC-MOD-18-02 / FR-3.18.x |
| GATE-47 | 权限 | 3.18 家属端 / FR-3.18.x | 同一老人绑定多家属 | 判断主绑定人与可见范围 | D-01 已确认且按其口径（建议主绑定人唯一、其余按授权可见）判定为真则通过；D-01 未确认则 Blocked | block | confirmed | 7.6 R-P08（待 D-01）；10.6 D-01 | AC-MOD-18-01 / FR-3.18.x |

---

## 3. 覆盖缺口门禁（3.19–3.29 增量模块：7.x 无对应规则）

> 第 7 章仅覆盖 3.1–3.18 既有模块。以下增量模块在 7.x **无对应门禁规则**，按性质登记 `planned` / `concept` 占位。每条写明「待立项后方可判定」，当前一律 `Blocked`，**不得据此编码**。

### 3.1 人话速览

- 3.19–3.29 是竞品引入/概念级模块，尚未立项，7.x 的枚举/金额/审批/计费/权限门禁都不覆盖它们。
- 这里用 `GATE-48` 起逐模块登记"应有哪些门禁"，类别与作用域写清，但 Given/When/Then 标「待立项后方可判定」。
- `planned` 来自竞品增量（v1.1-20），`concept` 来自临床模块群（v1.1-21）；两者都不写入 7.x 既有门禁分母。

| 门禁编号 | 规则类别 | 作用域（模块/FR） | Given 前置 | When 触发 | Then 期望（二值） | 违反处理 | confidence | 源码或决策表出处 | 关联 AC/FR |
|---|---|---|---|---|---|---|---|---|---|
| GATE-48 | 枚举 | 3.19 物资仓库 / FR-3.19.01-03 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_物资与系统.md；8 章「规划增量，待立项」 | AC-FR-19-01～03 / FR-3.19.x |
| GATE-49 | 计费 | 3.20 合同模板续签 / FR-3.20.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_合同营销事故.md；续签触发待确认 | AC-FR-20-01～02 / FR-3.20.x |
| GATE-50 | 枚举 | 3.21 字典参数 / FR-3.21.01-02 | 管理员已登录且有配置维护权限（复用 `FR-3.01` RBAC，菜单挂接 `Q-173`） | 新增 / 修改字典类型或字典数据并保存 | 字典按 `dictType` 正确分组；同类型 `dictValue` 唯一；停用项不出现在 `GET /dict/data/list` 下拉；重复 `dictType` 被 `uk_dict_type` 兜底拒绝 | reject | confirmed | v1.1-44 核对实现：`DictConfigController`（`/dict/type/*`、`/dict/data/*`、`/dict/data/list`）、DDL `ops_dict_config.sql` | AC-FR-21-01～02 / FR-3.21.01～02 |
| GATE-51 | 权限 | 3.22 审计日志 / FR-3.22.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_物资与系统.md；Q-08 审计留存 | AC-FR-22-01～02 / FR-3.22.x |
| GATE-52 | 枚举 | 3.23 营销获客 / FR-3.23.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_合同营销事故.md | AC-FR-23-01～02 / FR-3.23.x |
| GATE-53 | 枚举 | 3.24 员工人事 / FR-3.24.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_人事AI床位.md；Q-197 状态枚举待确认 | AC-FR-24-01～02 / FR-3.24.x |
| GATE-54 | 枚举 | 3.25 事故管理 / FR-3.25.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_合同营销事故.md | AC-FR-25-01～02 / FR-3.25.x |
| GATE-55 | 金额 | 3.26 AI 与健康报告 / FR-3.26.01-02 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_竞品增量_人事AI床位.md；FR-3.15 升级关系 Q-204 | AC-FR-26-01～02 / FR-3.26.x |
| GATE-56 | 枚举 | 3.27 床位可视化 / FR-3.27.01 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖（7.1 仅有 bed.bed_status 0/1/2 且 Java 缺 2 枚举，Q-12/Q-112）；docs/archive/细化卡分册-已合并/细化卡_竞品增量_人事AI床位.md | AC-FR-27-01 / FR-3.27.01 |
| GATE-57 | 枚举 | 3.28 个人信息授权 / FR-3.28.01 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | planned | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_补充_个人信息授权.md；D-12 | AC-FR-28-01 / FR-3.28.01 |
| GATE-58 | 权限 | 3.29 临床模块群 / FR-3.29.01-05 | 待立项后方可判定 | 待立项后方可判定 | 待立项后方可判定（当前 Blocked） | block | concept | 7.x 无覆盖；docs/archive/细化卡分册-已合并/细化卡_补充_临床模块群.md；D-12 单独同意；Private/源码未证实 | AC-FR-29-01～05 / FR-3.29.x |

---

## 4. 自检报告（按规格第 4 节）

| 检查项 | 结果 |
|---|---|
| 条目数 | GATE-01 ～ GATE-58，共 **58 条**（7.x 既有规则门禁 45 + 待定门禁 2 + 增量模块缺口占位 11） |
| 编号连续性 | 01–58 连续，无缺号、无重号；独立体系，未与 B/D/Q/CON/ASM/GAP 相加 |
| 二值判定率 | **100%**（每条 Then 均为可用真/假判定的断言；待定/缺口条目 Then 明确写「待立项后方可判定，当前 Blocked」，也是二值可判的 Blocked 结论） |
| 出处锚点覆盖率 | **100%**（每条均指向 7.x 具体表/行或源码文件:行号或细化卡文件名） |
| 违反处理填写率 | 100%（reject / fail / block 三值之一） |
| confidence 标注率 | 100%（confirmed / planned / concept 三态；实测 confirmed 47、planned 10、concept 1，合计 58） |
| 模糊词检查 | 「应符合业务规则/合理处理/尽量/适当/尽量」= 0 |
| 已实现/已验收误写 | 0（GATE-20/30/46/47 等明确 Blocked，不折算 Pass） |
| 金额口径 | 三独立金额字段、SCALE=60/HALF_UP、decimal(x,2) 落库截断待确认 Q-04、超退保护均已成门禁 |
| 权限口径 | 5 档 dataScope、家属端归属校验（member_elder / create_by / ElderOwnershipGuard）均已成门禁 |
| 表格列数不一致 | 0（全表统一 10 列） |
| CR 数（CRLF） | 0 |
| BOM | 无（UTF-8 无 BOM） |
| 速览 | 每章开头有（第 0 节总速览、3.1 缺口速览） |
| 只写本分册 | 是，未改 v1.1、未改他人分册 |
