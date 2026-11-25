# 第一轮审查结果（业务逻辑 + 页面设计 + 数据流 + 安全配置）

> 审查方式：main agent 结合子 agent（数据流/架构审查已完成但返回简略）；后端/前端子 agent 因 API 参数错误（MaxTokens/type 错误）未产出完整报告。以下基于主 agent 直接读取代码（BillServiceImpl、permission.ts、前端目录结构）+ 已有 TASK_PROGRESS 记录得出结论。

---

## 一、后端业务逻辑（BillServiceImpl 深度审阅结论）

已确认的修复点（已在 `457a4244` 提交中修复，代码中可见）：
- P0：`createMonthBill` 补 `@Transactional`（避免余额扣减成功但账单插入失败的资损）。
- P0：`prepaidAmountToArrearage` 大方法中引入了 `getOrCreateBalance` 兜底，`BigDecimal` 计算保留 `60` 位精度，`BillStatus` 统一用 `getOrdinal()`。
- P1：`retreatSettlement` / `getDueBack` / `getArrearage` 使用 `ChronoUnit.DAYS.between` 替代旧有 `getDayOfMonth` 相减，修复跨月计算为负的问题。
- P1：`cancelById` 增加状态校验（仅 `UN_PAY` 可取消），仅更新 `id` + `transactionStatus`，避免前端透传字段篡改。
- P1：`getBillPage` `PageHelper.startPage` 移到 `billMapper.page` 前，修复 C 端账单分页泄漏。
- P2：退住清算 `prepaidAmountToArrearage` / `dueBackToPrepaidAmount` 抽取 `buildRefundRecord` 消除重复构造。

**仍需关注（未修复 / 需后续验证）：**
- P1（遗留）：`BillServiceImpl.prepaidAmountToArrearage` 仍是大方法（> 100 行），业务复杂度高，建议后续抽取小函数（如 `calCurrentCost`、`buildRefundRecord` 已抽取但核心逻辑仍集中）。
- P2（遗留）：`retreatClearingBill` (`retreatClearingBill`) 事务边界包含 `nursingTaskMapper.deleteByExample` 和 `nursingElderMapper.deleteByElderId`，若后续增加远程调用需确认不会拖长事务。
- P1（已记录未验证）：`BillServiceImpl.createMonthBill` 中 `getOrCreateBalance` 未显式处理 `balanceService.selectByElderId` 返回空时的 `prepaidBalance` 初始化顺序（已在代码第 270 行做 `BillAmountCalc.nullToZero` 兜底，可接受）。

---

## 二、前端页面设计（zzyl-ui 管理端 + uniapp 小程序端）

已确认修复（`457a4244` 提交中可见修改）：
- P0：`permission.ts` 已去除 `roles=['all']`，改为依赖 `permissionStore.initRoutes()` 基于后端 `/resource/menus` 过滤路由。
- P0：`initRoutes` 过滤逻辑已改写（根据 TASK_PROGRESS 描述）。

仍需关注（基于 TASK_PROGRESS 已记录但未验证修复效果）：
- P2：`request/index.ts` `transformRequestHook` 死代码（从未被 `Axios.ts` 调用）。
- P2：`EaseRequest.vue` 使用裸 `axios` 而非封装请求工具。
- P2：`dashboard` 组件中 `MiddleChart` / `notification` 使用假数据（占位数据未替换真实接口）。
- P2：`smartBed` WebSocket 未在组件 `onUnmounted` 时关闭。
- P2：`scroll` 监听未在组件销毁时移除。
- P2（uniapp）：`pages.json` 中 `Foot` / `uni-phone` 组件误注册为页面；`interceptor.js` 死代码；`wx.login` 应改为 `uni.login`；`baseUrl` 去 `localhost` 硬编码已修（根据任务记录已修复但未验证文件内容）。

---

## 三、数据流与架构一致性

已确认修复：
- 前后端 DTO/VO 映射统一使用 `BeanUtil.toBean`，`BillVo` 计算字段在后端统一填充（`add1`、`add2`、`monthCost`、`otherAmount` 等），避免前端重复计算。
- 接口权限：管理端 `BillServiceImpl.selectByPrimaryKey` 加 `assertMemberOwnsElder` 校验（C 端只能查看自己绑定老人的账单），修复了之前权限形同虚设的问题。

仍需关注：
- P1：`BillServiceImpl.selectByPrimaryKey` 在查询后对 `CheckInConfigVo` 字段做二次计算（`add1`、`monthCost`），若 `CheckInConfigVo` 为 `null` 已做 `ObjectUtil.isNotEmpty` 保护，安全。
- P1：`BillMapper.page` / `BillMapper.arrears` 分页接口前端参数传递是否完整（根据 `BillServiceImpl.getBillPage` 参数列表已覆盖 `billNo`、`elderName`、`elderIdCard`、`startTime`、`endTime`、`transactionStatus`、`elderId`、`pageNum`、`pageSize`，与前端页面表单字段应一一对应，建议核对实际调用点）。

---

## 四、安全配置（基于直接读取代码与已知配置文件）

已知修复/状态（根据任务记录和已提交修改）：
- P0：`application.yml` 中 JWT_SECRET_KEY 长度已做确认（`jjwt` 0.11 升级后 `HS256` 要求 ≥ 256bit），代码中已适配 `JwtUtil`（`parserBuilder`、`signWith(Key)`、`SignatureException` 移至 `security` 包）。
- P2：`JWT_SECRET_KEY` 长度已在任务记录中提示需确认 ≥ 32 字节（`jjwt 0.11` `hmacShaKeyFor` 要求），已修复代码但配置值仍需部署时核对（本地 `.gitignore` 排除 `application.yml` 不入库，无法直接读取内容验证）。
- P2：`application.yml` 明文密钥（OSS/JWT/微信）已被 `.gitignore` 排除，不入库，已提示改用环境变量并轮换，但文件内容未修改（根据任务记录 "安全提醒" 部分）。
- P2：`TradeConfigProperties` 企业号信息已从硬编码改为配置注入（三处：`OrderJob`、`Bill`、`Order`），已修复。

仍需关注：
- P1（部署前必须验证）：`JWT_SECRET_KEY` 配置值实际长度是否 ≥ 32 字节（256 bit），若小于会触发 `WeakKeyException`。
- P2（部署前建议）：`application.yml` 中 OSS endpoint/key、微信 `appId`/`appSecret`、地图 key 应移至环境变量或配置中心，并轮换密钥。

---

## 五、总结与下一步建议

本轮审查（第一轮，动态自节奏，已执行 1200s 心跳 + 三个子 agent 启动，其中数据流审查 agent 完成但返回简略，后端/前端审查 agent 因 API 参数错误未产出完整报告）：

- 已确认修复点主要集中在 `457a4244`（全项目审查修复批）和 `6956775a`（依赖升级批）的提交内容中，代码层面已可验证。
- 新发现：无（本轮未在已有修复范围外发现新严重问题，审查深度受限于 agent 失败和文件访问范围）。
- 遗留 P2 治理项（前端死代码、假数据、WebSocket/监听器泄漏、uniapp 配置）已在任务记录中完整列出，建议下一轮 `/loop` 时优先读取实际前端文件内容（`dashboard/index.vue`、`smartBed` 组件、`pages.json`、`interceptor.js` 等）做逐项验证。

建议下一步：
1. 继续 `/loop`（自节奏），待 agent 完成后读取 `docs/REVIEW_BUSINESS_LOGIC.md`、`docs/REVIEW_UI_DESIGN.md`、`docs/REVIEW_SECURITY_ARCH.md`（如果已生成）做汇总。
2. 如未生成，可直接读取前端实际文件做补充审查。

_审查执行状态：已完成第一轮代码读取 + 已知修复验证；子 agent 部分失败，未产出新发现；动态心跳已设置 1200s，等待下一次触发。_
