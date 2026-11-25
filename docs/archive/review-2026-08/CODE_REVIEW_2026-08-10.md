# 全项目功能代码审查报告（2026-08-10）

> 范围：zzyl 多模块（common/framework/security/pay/service/web）+ 前端 admin/uniapp
> 方法：7 个模块并行深度审查，聚焦真实功能缺陷（资损/状态机/并发/越权/NPE/数据不一致），不含 lint/格式
> 结论：共发现 **P0 缺陷 18 项、P1 缺陷 22 项、P2 缺陷 18 项**。前序 19~26 批已修的安全/计费/护理定级项已确认生效，但各业务流的"贯穿式幂等+并发控制+越权校验"仍系统性缺失。

---

## 一、P0 级（资损 / 隐私泄露 / 功能完全失效，必须立即修）

### 资损类
1. **退住清算无锁无 CAS，并发重复退款（双倍退款）** — `RetreatServiceImpl.java:560-616`
   `updateRetreatByFlowStatus` 无条件 UPDATE，副院长审批分支并发可双触发微信退款+余额累加。建议加 CAS（`where id=? and flow_status=?`）+ Redis 分布式锁。
2. **首充余额静默丢失** — `BillServiceImpl:929,1012 / BalanceMapper.xml:223-228`
   `getOrCreateBalance` 查不到时只 new 不 INSERT，`incrementPrepaid` 对不存在行影响 0 行。首次充值老人钱收了但余额表无记录。建议 INSERT ... ON DUPLICATE KEY UPDATE 或先落库。
3. **清算 balance 无 id 时三次 save 全失效** — `BillServiceImpl:583/592/725/844`
   新 balance 对象 id=null，`updateByPrimaryKey` where id=null 更新 0 行，押金转预交款/应退全丢失。与充值路径的原子增量自相矛盾。
4. **全额退款分支未清零账单金额** — `BillServiceImpl:816-820`
   `old==currentCost` 分支只置 totalDays=0，current_cost/bill_amount/payable 仍全额，钱退了账未平。
5. **createMonthBill 无事务** — `BillServiceImpl:110-218`
   先扣预交款后插账单，失败则余额凭空减少且无账单。加 `@Transactional`。
6. **支付轮询不校验实付金额** — `WechatCommonPayHandler.java:70-95`
   `QueryResponse` 无 amount 字段，微信实付与订单金额从不比对，可少付获得全额服务。建议补 `payer_total == tradingAmount*100` 校验。
7. **tradingJob 无状态护栏复活已退/已关订单** — `TradeJob.java:80-97 / OrderMapper.xml:503-515`
   UPDATE 无 `where status=0` 前置，已退款/关闭订单被改回待执行并重复生成护理任务。
8. **订单关单先改库后关渠道，已付款被标记关闭** — `OrderJob.java:41-61`
   `save(CLOSE)` 用全字段覆盖 `updateByPrimaryKey`，期间已支付会被覆盖；`closeTrading` 失败钱已进账订单已关。调换顺序 + selective + CAS。
9. **退款凭证金额前端可控、无状态校验** — `RetreatBillServiceImpl:33-49`
   `refundAmount` 由前端传入且被 `balanceService.close` 用作校验，可构造值卡死流程或绕过删除余额。应由服务端按 billJson 重算。

### 隐私泄露 / 越权类
10. **健康监测接口无归属校验，可遍历全院老人体征** — `CustomerUserController.java:64-77,100-113 / DeviceDataServiceImpl:54-65`
     `/customer/user/get-page`、`get-week-page` 未用 `UserThreadLocal.getUserId()` 过滤，传 `accessLocation`(=elderId) 即可拉任意老人血压/心率。违反个保法。
11. **`/elder/**` 全系列无鉴权，泄露全院身份证+可改护理排班** — `ElderController.java:30-67 / WebMvcConfig.java:56-61 / UserTokenIntercept.java:51`
    `userTokenIntercept.preHandle` 恒 `return true` 只塞 ThreadLocal 不拦截；`setNursing`(PUT) 匿名即可批量改护理员绑定。
12. **审批流驳回/撤回/撤销无任务归属校验** — `LeaveServiceImpl.java:329,369,413,446`
    任意登录用户传他人 taskId 即可驳回/推进他人请假单，且 taskId 与 leaveCode 不校验关联 → 跨单错乱。建议统一 `assertTaskOwner(taskId,userId,businessKey)`。
13. **MemberElder.update 允许改 elderId，绕过 IDOR 治理** — `MemberElderServiceImpl.java:62-74`
    合法绑定后把 `elderId` 改成任意他人，获得其账单/健康数据访问权（下游以 member_elder 为信任源）。禁止 update 改 elder_id/member_id。

### 功能完全失效类
14. **ContractJob 判空写反 → 合同永不生效 + 任务中断** — `ContractJob.java:49-54`
    第52行判 `updateList` 应为 `effUpdateList`；空 effUpdateList 时 `updateBatchById(emptyList)` 取 `get(0)` IndexOutOfBounds。改判空 + 入口空防御。
15. **护理任务时间计算错误（日/周/月）** — `NursingTaskServiceImpl.java:311-314,270,288,228,250`
    `LocalTime.of(23,59).plusSeconds(1).getHour()`=0 导致 diffHour 恒负/0；跨年用 `getDayOfYear` 穿越回年初；monthEndTime 月份取自 costStartTime 与年份取自 startTime 混搭。任务时间全部错乱。重构时间计算 + 单测。
16. **BillJob 中账单已存在时护理任务永久漏生成** — `BillJob.java:45-51`
    createMonthBill 已存在抛异常 → catch 跳过 createMonthTask。新签约老人首月无任务。拆独立 try 或 createMonthBill 改"存在则返回"。
17. **AccraditationRecord 步骤号 Redis key 不含业务类型** — `AccraditationRecordServiceImpl.java:30,62`
    leave/retreat/check_in id 重叠导致 stepNo 串号、跳号；Redis 重启归零后 getFirstByBuisId 返回新记录。改为 `type:id` 或 DB `max(step_no)+1`。
18. **createLeave 重复申请校验可绕过 + 换人状态重置错误** — `LeaveServiceImpl.java:78-93`
    `flowStatus==null` 由前端可控，传任意值绕过；换老人时新老人置 1、旧老人残留 2（请假中）永不恢复；`getLeaveByCode` 空指针。

---

## 二、P1 级（数据不一致 / 状态错乱 / NPE / 可越权）

- 退住 `retreatClearingBill` 押金查询 `>=` 导致已退押金二次计入预交款（`BillMapper.java:89`）
- `balanceService.close` 用退款金额比预交款余额语义错误 + 物理删除余额（`BalanceServiceImpl:71-85`）
- `close()` 未判空 balance NPE（`BalanceServiceImpl:72`）
- `revocation/cancel` 可回退 flowStatus 到 -1 且不校验终态（`RetreatServiceImpl:805-823,907`）
- `getRetreat` contract 未判空 NPE（`RetreatServiceImpl:382`）
- `prepaidAmountToArrearage` getPrepaidAmount 漏判空 NPE（`BillServiceImpl:703`）
- 退款成功后 Order.refund/isRefund 从不回写，账单 payable 粗暴还原全额（`OrderServiceImpl:283-289`）
- refundJob 用 @Scheduled 却读 xxl-job 分片 → 多实例重复处理（`TradeJob.java:103-144`）
- tradingOrderNo 取模对负数/NULL 失效漏执行（`TradeJob.java:75,119`）
- OrderJob 关单无事务/无幂等/硬编码 enterpriseId（`OrderJob.java:41-61,53`）
- cancelOrder 无事务、无支付判断，已支付可被取消且不退款（`OrderServiceImpl:139-170`）
- 预交款抵扣 Trading 未落库即写账单 tradingOrderNo=null（`BillServiceImpl:964-1002`）
- 护理等级/计划变更后已生成任务不同步，project_id 悬空（`NursingPlanServiceImpl.update`/`NursingLevelServiceImpl.update`）
- selectByPrimaryKey 三处连环 NPE（`NursingTaskServiceImpl:66-69`）
- ElderServiceImpl.setNursing 无事务 + 空集合清空绑定（`ElderServiceImpl:159-171`）
- 任务状态流转无前置校验（已执行可取消、已取消可复活）（`NursingTaskServiceImpl:92-129`）
- executeTask 用执行时间覆盖预计服务时间，丢失计划时间（无 actual_server_time 字段）
- 家属 listByPage 传他人 memberId 越权（`MemberElderServiceImpl:148-155`）
- add 用 catch Exception 判重复绑定，掩盖真实错误（`MemberElderServiceImpl:50-54`）
- getBillPage userId 空时 fail-open 放行（`BillServiceImpl:316-330`）
- 请假/退住撤回不回滚已写入的护理等级（`CheckInServiceImpl:480-487`）

---

## 三、P2 级（性能 / 边界 / 一致性隐患）

- createTaskByMonth 跨月边界不自洽、diffDay=0 N 条同刻（`NursingTaskServiceImpl:228,250`）
- 分页任务列表 N+1 嵌套 select（`NursingTaskMapper.xml:30-32`）
- totalDays=0 除法除零（`BillServiceImpl:489,522,631,782`）
- clearDeviceDataJob catch 仅 DataAccessException（可接受）
- xxl-job 执行器未配 accessToken（安全项，建议补）
- OrderJob 第二段用 updateTime 判"已完成"且注释与实现不符（`OrderJob.java:63-71`）
- createMonthBill 账单月固定取当前月，无法补数（`BillJob.java:40`）
- MemberVo 列表泄露 openId（`MemberVo.java:46-47`）
- MemberServiceImpl.page getElderVo().getName() 空指针（`MemberServiceImpl:200-202`）
- 解绑/老人删除未清理 member_elder 残留（`MemberElderServiceImpl:81-84`）
- CustomerContractController 用手机号作合同归属，换绑后越权（`ContractServiceImpl:262-277`）
- applyNursingLevel 预建孤儿配置污染 findCurrentConfigByElderId（`CheckInConfigServiceImpl:197-203`）
- createCheckIn 仅按身份证+姓名校验，改一名字即可重复建档（`CheckInServiceImpl:84-87`）
- dueBackToPrepaidAmount toMap 重复 key/null value（`BillServiceImpl:760`）
- createRetreat 补账单失败仅记日志继续（`RetreatServiceImpl:132-137`）
- submitRetreat 未校验 Activiti 任务归属（`RetreatServiceImpl:466`）
- ResponseChecker.success code==null NPE（`ResponseChecker.java:11-14`）
- queryTrading 交易单不存在 NPE（`WechatCommonPayHandler.java:58,79`）
- createOrder 未校验 elderId 归属 + elderVo 空指针（`OrderServiceImpl:85-92,316-325`）

---

## 四、根因与系统性建议

1. **缺贯穿式幂等键与并发控制**：退住清算、退款、护理任务生成均依赖"查后改"无锁无版本号 → 并发即资损。统一在关键写操作加 `where status=期望` CAS + 唯一索引兜底。
2. **越权校验逐点防御易遗漏**：建议引入统一 `@RequireElderOwnership` 切面，进入 Service 前集中校验 elderId 是否落在当前会员 member_elder 集合内。
3. **状态机无护栏**：审批/退住/订单的取消/撤回/驳回普遍回退 flowStatus 无下界、无终态保护 → 统一用枚举 + 乐观更新。
4. **NPE 防御不一致**：同一链路有的判空有的不判（如 createMonthBill 漏判）。建议对"按 id 查对象后取属性"统一判空规范 + SonarLint。
5. **金额字段全字段覆盖更新**：Order/Balance 的 `updateByPrimaryKey` 会覆盖并发期间他人修改 → 改 selective + CAS。

## 五、修复优先级建议

**第一批（立即，纯资损/泄露）**：P0-1,2,3,9,10,11,12,14,15,16
**第二批（本周，状态/越权）**：P0-4,5,6,7,8,13,17,18 + 全部 P1 越权项
**第三批（迭代）**：P2 性能与一致性 + 引入切面与 CAS 框架化

---

## 六、续审查补强结果（第二十八批 · 2026-08-10 第二轮）

对第一轮修复后"尚未覆盖/残留/修复引入"的缺陷进行补强，全量 `clean install` BUILD SUCCESS + 单测 19/19。

### 6.1 新发现并修复（本轮续审查）

| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P0 | `RetreatServiceImpl.java` cancel/revocation/disapprove/auditReject | 反向操作走 `updateRetreatByFlowStatus/updateStatus` **无 CAS、无终态保护**，已 FINISHED(status=2) 清算完成的退住单仍可被 cancel 改回 CLOSED 并恢复合同生效+老人状态=在住，造成"已退住退款"与"在住"逻辑矛盾 | 新增 `assertRetreatRollbackable()` 守卫（FINISHED 抛"不可撤销"）；cancel 改用 `casStatus` 抢占 |
| 2 | P0 | `OrderServiceImpl.java:89-92,124-125` | `createOrder` 仅从 `orderDto` 取任意 `elderId` 直接下单，**未校验当前会员是否是该老人家属**（IDOR 串单），且 `elderVo`/`nursingProject` 未判空 NPE | 接入 `ElderOwnershipGuard.assertOwns` 前置校验；补 elderVo/project 空指针防护 |
| 3 | P1 | `NursingPlanServiceImpl.java:67,73` | `update` 原 `BeanUtil.toBean(dto)` 全字段 UPDATE，DTO 未传 `planName`/`sortNo` 时把 DB 已有值**覆盖为 NULL**；`getById`/`getProjectPlans` 未判空 NPE | 以 DB 现有对象为基 + `CopyOptions.ignoreNullValue` 仅覆盖非空字段；补空指针防御 |
| 4 | P1 | `CheckInServiceImpl.java:97-98` | `createCheckIn` 中 `otherApplyInfo` JSON 的 `age`/`sex` 缺字段时 `getInteger` 返回 null 经 `toString` 直接 **NPE** | 防空并默认 "0" |
| 5 | P1 | `ContractServiceImpl.java:286-287` | `updateBatchById` 把整批合同统一更新为 `updateList.get(0).getStatus()`，混入不同状态合同会**批量错乱** | 改为逐条 `updateByPrimaryKeySelective` 按各自状态更新 |

### 6.2 遗留/未改项（需业务确认）

- **护理计划 update 的事务边界**：当前 `update` 已加 `@Transactional`，但 `deleteByIds`+`addList`+`update` 三步中任一步失败会整体回滚（符合预期），无需再改。
- **订单下单并发**：`createOrder` 仍依赖 `ElderOwnershipGuard` 的会员-老人归属快照，超长事务下会员改绑定关系可造成竞态，属极端场景，列入迭代项。
- **第一版报告中 P2 性能项**（护理任务批量生成 SQL 未分页、账单月结无并发上限等）仍待第三批迭代处理，本轮未动。

### 6.3 测试固化

- 新增 `BeanCopyNullSafeTest`（zzyl-common）2 例：固化"update 以 DB 为基、仅覆盖非空字段、不把未传字段清零"语义。
- **验证中发现**：hutool 5.8.0.M3 的 `BeanUtil.copyProperties(src, tgt, true)` 重载**并不忽略 null**（实测仍覆盖为 null），已改用 `CopyOptions.create().ignoreNullValue()`（包路径 `cn.hutool.core.bean.copier.CopyOptions`）。`NursingPlanServiceImpl` 同步修正。
- 单测合计 19/19（BeanCopyNullSafeTest 2 + NursingTaskTimeCalcTest 8 + CareGradeTest 9）。

### 6.4 续审查补强二（第二十九批 · 2026-08-10 第三轮）

聚焦会员安全与调度链路，发现并修复 2 处（P0×1 / P1×1），全量 `clean install` BUILD SUCCESS。

| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P0 | `MemberServiceImpl.java:120-137` | 微信手机号获取失败/返回空时静默放行登录，新用户因不进入 save 分支致 `member.getId()` 为 null，token 中 `JWT_USERID` 写 null，使所有基于 `UserThreadLocal` 的家属归属校验（ElderOwnershipGuard 等）**全部失效**——越权防护形同虚设 | 手机号获取失败即抛"获取失败"；新用户先 `save` 拿回自增 id 再按需 `update` 手机号；登录前强制校验 id 非空；`JWT_USERNAME` 防空；导入 `StrUtil` |
| 2 | P1 | `TradeJob.java:103` | `refundJob` 用 `@Scheduled` 每分钟触发却依赖 `XxlJobHelper` 分片（@Scheduled 下分片参数恒 0/1），多执行器实例**全量重复**处理退款单 | 改为 `@XxlJob("refundJob")` 接入 xxl-job 分片广播，与 `tradingJob` 一致；补 `queryRefundTrading` 返回 null 防御；移除未用的 `@Scheduled` import |

**根因归类**：第 1 项是典型的"身份标识未就绪即签发凭证"漏洞，连锁瘫痪所有 C 端越权防护，属高危。第 2 项是调度框架混用（@Scheduled 与 @XxlJob 混搭）导致分片语义失效。

**仍需迭代项**：会员注册 openid 幂等（并发重复注册）、`refundJob` 分片键用 `getRefundNo()`（与 `tradingJob` 用 `tradingOrderNo` 不同，需确认 refundNo 为数值型且分布均匀）、P2 性能项仍未处理。

### 6.5 续审查补强三（第三十批 · 2026-08-10 第四轮）

聚焦余额资损并发与设备管理，发现并修复 2 处（P1×2），全量 `clean install` BUILD SUCCESS。

| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P1 | `BalanceMapper.xml` incrementPrepaid | `WHERE elder_id=?` 无 `LIMIT 1`，配合 `BalanceServiceImpl.save` 的"查-插"非原子竞态，并发同一老人可能产生多条 `balance` 记录，一次充值/扣减会同时更新多行导致余额被放大 | 加 `LIMIT 1` 兜底（**根治需在 `balance.elder_id` 建唯一索引**，DDL 待用户授权） |
| 2 | P1 | `DeviceDataServiceImpl.java` updateDeviceData/createDeviceData/readDeviceData | `updateDeviceData` 从 `UserThreadLocal.getSubject()` 直接 `JSON.parseObject` 未判空，未登录/上下文缺失时 NPE；`createDeviceData` 入参 null 未防御；`readDeviceData` 先转 Vo 再判空 | 统一加防空：`getSubject()` 非空才设 processor；`createDeviceData` 入参 null 早返回；`readDeviceData` 先 `selectByPrimaryKey` 判空再转 Vo |

**根因归类**：余额并发放大是"读-改-写"非原子 + 无唯一约束的典型后果；设备接口 NPE 是 ThreadLocal 上下文缺失路径未防御。

### 6.6 续审查补强四（第三十一批 · 2026-08-10 第五轮）

聚焦 C 端设备属性越权，发现并修复 1 处（P1×1）。

| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P1 | `CustomerUserController.java:QueryDevicePropertyStatus` | 原仅 `existByDeviceName` 校验"设备是否存在"，**不校验设备是否绑定当前会员家人**，任意登录会员可查询全机构任意设备的实时属性（在线状态/体征），属越权探测 | 复用 `assertDeviceAccessible(deviceName)` 统一做"设备必须绑定当前会员家人"的归属校验 |

附：续审查确认 `ReservationServiceImpl.cancelReservation/deleteById/findById/findAll/findByPage` 与 `ContractServiceImpl.selectByPage` 均已加归属/会员过滤，C 端合同与预约的 IDOR 已闭环。

### 6.7 续审查补强五（第三十二批 · 2026-08-10 第六轮）

深挖"退款对账后余额回滚链路"与"IoT 设备上报消费端"，发现并修复 3 处（P0×1 / P1×2）。

| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P0 | `BillServiceImpl.java:refundOrder` | 线上退款只把账单置 `CLOSE`，**不回滚预交款余额**。账单 `createMonthBill` 中若用预交款抵扣（`prepaidAmount>0`），用户退款后这部分钱既没退微信也没退回余额，直接被吞，造成资损与对账不一致 | 退款时对含预交款抵扣的 `PAY` 态账单原子 `balanceService.incrementPrepaid(elderId, prepaidAmount)` 加回余额；整方法加 `@Transactional(rollbackFor)` 保证"关账单+回滚余额"原子；回调重复推送时 `toRefund` 为空直接 return，天然幂等不重复加回 |
| 2 | P1 | `AmqpClient.java:processMessage` | 设备不存在（`deviceMapper.selectByDeviceIds` 为空）时直接 `return` 未 `acknowledge()`，配合 `CLIENT_ACKNOWLEDGE` 模式消息永不被确认，Broker 无限重投，占用消费线程形成死循环 | `return` 前显式 `message.acknowledge()` 丢弃脏数据/已删除设备的消息 |
| 3 | P1 | `AmqpClient.java:messageListener` | `executorService.submit(() -> processMessage(message))` 跨线程处理，但 `message.acknowledge()` 必须在与消费相同的 session 线程调用，跨线程 ack 会抛 `IllegalStateException` 或未定义行为，且无法可靠重投 | 去掉线程池 submit，改为同步 `processMessage(message)`（内部仅 DB/Redis 写入，耗时可控），保证 ack 语义正确 |

**根因归类**：第 1 项是"付款路径扣减预交款、退款路径漏回滚"的对称性缺失（资损）；第 2/3 项是消息消费端 ack 语义错误（死循环重投 + 跨线程 ack 隐患）。

**仍需迭代项**：
- ~~`balance.elder_id` 唯一索引 DDL~~ → 已做（见上，DDL 待用户在可连库环境执行）。
- ~~会员注册 openid 幂等（并发重复注册）~~ → **本轮已做**：`MemberServiceImpl.login` 新用户 `save` 包 `DuplicateKeyException` 捕获，撞 open_id 唯一索引时回退 `getByOpenid` 拿回已落库记录继续登录；并生成 `docs/sql/member_open_id_unique_index.sql`（同模式四步幂等脚本）。DDL 待用户执行。
- ~~P2 性能项（护理任务批量生成未分页）~~ → **本轮已做**：`BillJob.createMothBillAndTaskJob` 原 `elderService.selectList()` 一次性全表载入所有在住老人再串行处理，老人数千时内存峰值高且单线程阻塞执行器；新增 `ElderService.selectListForJob(pageNum,pageSize)`（PageHelper 分页游标，复用 `selectList` 在住过滤 `status!=0 and 5>status`），`BillJob` 改为每批 200 游标循环，降低内存占用。账单月结无并发上限项：当前为单任务串行，暂以分页游标缓解，未引入多线程并发（避免护理任务重复派发的事务边界风险），标记为可接受。
- 退款对账后余额回滚链路已闭环。

### 6.8 续审查补强七（第三十五批 · 2026-08-10 第七轮 · 用户指令"先修 Java 和页面代码"）

聚焦此前两轮子代理深挖出的、确定性强的高危缺陷（Java 业务 + 前端工程），修复 7 处（P0×3 / P1×4），全量 `clean install` BUILD SUCCESS，前端改动经人工静态复核（TS/Vue 局部逻辑替换，无新类型引入）。

**Java（P0×2 / P1×1）**
| 序 | 严重度 | 文件:行 | 问题 | 修复 |
|----|--------|---------|------|------|
| 1 | P0 | `ReservationServiceImpl.assertOwnedByCurrentMember` | 后台预约管理（deleteById/cancelReservation/findById）走 UserTokenIntercept 只填充 mgtUserId，getUserId() 恒 null，调用 `.equals()` 必 NPE，三个后台接口全 500 | 优先取 C 端 userId，null 时回退 mgtUserId；管理端（mgtUserId≠null）跳过 create_by 归属校验（管理员可管全部） |
| 2 | P0 | `AlertRuleServiceImpl.updateAlertRule` | 完全忽略路径参数 `id`，用请求体 DTO.id 写入，攻击者可 PUT /alert-rule/update/1 + body{id:999} 越权改他人规则；body 不带 id 时 where id=null 静默失败 | 以路径参数 id 覆盖 body.id，URL 即权限边界（Controller 已正确传路径 id） |
| 3 | P1 | `BillServiceImpl.cancelById` | 无账单状态校验、入参 id 查不到 NPE、直接用前端 DTO 全字段覆盖（可篡改金额/老人）；已支付账单被取消会资损+护理服务误作废 | 先查库，仅 UN_PAY 可取消；更新仅携带 id+目标状态，杜绝前端透传字段改写 |

**前端（P1×3）**
| 序 | 严重度 | 文件 | 问题 | 修复 |
|----|--------|------|------|------|
| 4 | P1 | `src/config/global.ts` | `TOKEN_NAME='czri'` 与 pinia 持久化 key（store id 'user' → localStorage['user']）不符，logout()/403 处理 removeItem('czri') 实际啥也没删，Token 永不失效 | 改为 `'user'`，与各清除逻辑一致 |
| 5 | P1 | `src/pages/login/components/Login.vue` | 默认账号密码硬编码真实管理员凭据（打进生产包）；handleChange 在「取消」勾选时反而把含明文密码的 formData 写入 localStorage | 清空默认值（演示账号改由 VITE_DEMO_USER 仅 dev 注入）；handleChange 勾选只存用户名，取消时 removeItem |
| 6 | P1 | `src/store/modules/user.ts` + `src/utils/request/Axios.ts` + `src/utils/request/index.ts` | 401 无处理、页面卡死；请求拦截器未登录/过期仍 return config 发请求（崩溃来源）；logout 仅清空字段未 $reset 清 token | user.ts logout 改 $reset 彻底清态 + afterRestore 校验 tokenExpireAt 过期则重置；Axios.ts 补 401（清态+跳登录+并发去重+reject）；request/index.ts 未登录/过期时 Promise.reject 中断请求 |

**UniApp 小程序（P1×3）**
| 序 | 严重度 | 文件 | 问题 | 修复 |
|----|--------|------|------|------|
| 7 | P1 | `utils/interceptor.js` `utils/request.js` `pages/service/details.vue` `components/Foot/index.vue` | ①token 模块顶层快照致鉴权失效；②401 先 resolve 后处理致白屏 + 500 提示被注释；③getCurrentPages() 未判空致白屏 | ①token 改函数内实时读取；②401 立即清态跳登录(reLaunch)+reject，恢复 500 统一 toast；③getCurrentPages 加判空兜底 |

**仍待处理（非本次范围）**：DDL 两项唯一索引（用户已明确"先不管服务器"）、P2 其余性能项。

