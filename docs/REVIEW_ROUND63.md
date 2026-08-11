# 第六十三轮审查结果（入住配置服务+床位服务+楼层服务+前端入住申请与退住申请页面深度审计）

> 本轮重点：入住配置服务（CheckInConfigServiceImpl 196 行，含入住配置+评估定级联动）、床位服务（BedServiceImpl 86 行）、楼层服务（FloorServiceImpl 94 行）、前端入住申请列表页+详情页（enterQuit/enter/index.vue 116 行 + details.vue 1218 行）、前端退住申请列表页（enterQuit/quit/index.vue 112 行）。

---

## 一、入住配置服务模块审计

### 1.1 入住配置服务概览

**文件**：`CheckInConfigServiceImpl.java`（196行）

**核心方法**：
- `findCurrentConfigByElderId` - 根据老人ID查询当前入住配置
- `checkIn` - 入住选择配置（含床位状态更新、老人床位数据更新、流程状态推进、操作记录）
- `applyNursingLevel` - 评估定级联动（写入/预建老人护理等级到入住配置）

### 1.2 设计亮点
- ✅ **时间校验严格**：`checkInStartTime/costStartTime` 逻辑校验，确保费用期限在入住期限内
- ✅ **事务保护**：`checkIn` 和 `applyNursingLevel` 均添加 `@Transactional(rollbackFor = Exception.class)`
- ✅ **床位状态联动**：配置入住时自动将床位状态更新为 2（已占用）
- ✅ **流程状态推进**：配置完成后自动将入住流程从 CONFIG（3）推进到 SIGN（4）
- ✅ **合同编号生成**：使用 `CodeUtil.generateCode("HT", redisTemplate, 5)` 生成合同编号
- ✅ **评估定级联动**：护理部组长完成评估后自动写入/预建护理等级，养老顾问无需手动选择
- ✅ **预建最小配置**：尚无入住配置时预建一条最小配置，后续由养老顾问补全

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`checkIn` 未指定 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class`，受检异常不回滚 | `CheckInConfigServiceImpl.java:76` | 数据不一致 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **`checkIn` 床位信息拼接使用 `:` 分隔**：`remark` 字段存储 `floorId:roomId:bedId:floorName:code`，格式脆弱，解析复杂 | `CheckInConfigServiceImpl.java:92-93` | 解析困难、易出错 | 考虑使用 JSON 或独立字段存储 |
| 3 | **`bedById.setBedNumber(bedById.getBedNumber())` 自赋值**：无意义操作 | `CheckInConfigServiceImpl.java:104` | 代码冗余 | 删除此行 |
| 4 | **`checkIn` 无 IDOR 防护**：未校验 elderId 属于当前操作人，任意用户可配置任意老人入住 | `CheckInConfigServiceImpl.java:78-146` | 越权操作资金/床位 | 添加归属校验（校验 elderId 属于当前操作人） |
| 5 | **`applyNursingLevel` 预建最小配置无唯一约束保护**：并发调用可能插入重复配置 | `CheckInConfigServiceImpl.java:187-193` | 重复数据 | 添加唯一索引（elderId）或先查后插 |
| 6 | **`checkIn` 中 `elderMapper.selectByPrimaryKey` 无空值判断**：若 elderId 不存在，`elder.setBedId` 抛 NPE | `CheckInConfigServiceImpl.java:111-114` | 服务器内部错误 | 添加空值判断，抛业务异常 |
| 7 | **`checkIn` 中 `checkInMapper.selectByPrimaryKey` 无空值判断**：若 checkInId 不存在，`checkIn.setFlowStatus` 抛 NPE | `CheckInConfigServiceImpl.java:117-125` | 服务器内部错误 | 添加空值判断 |

---

## 二、床位服务模块审计

### 2.1 床位服务概览

**文件**：`BedServiceImpl.java`（86行）

**核心方法**：
- `addBed` - 新增床位（默认状态 0）
- `updateBed` - 更新床位（先查询再更新）
- `deleteBedById` - 根据 ID 删除床位
- `getBedById` - 根据 ID 查询床位
- `getAllBeds` - 查询所有床位
- `getBedsByRoomId` - 根据房间 ID 查询床位
- `getDevice` - 查询床位关联设备

### 2.2 设计亮点
- ✅ **addBed 默认状态**：新增床位默认状态 0（空闲），避免脏数据
- ✅ **updateBed 选择性更新**：`bedStatus` 为空时不更新，避免误清状态

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 8 | **`addBed` 使用魔法数字 0**：`bed1.setBedStatus(0)` 语义不明 | `BedServiceImpl.java:28` | 可读性差 | 抽取为 `BedStatus.IDLE` 枚举 |
| 9 | **`updateBed` 无 IDOR 防护**：任意用户可修改任意床位信息 | `BedServiceImpl.java:33-42` | 越权修改 | 确认 Controller 层已校验 |
| 10 | **`deleteBedById` 无 IDOR 防护 + 无关联校验**：任意用户可删除任意床位，且未校验是否有老人入住 | `BedServiceImpl.java:45-47` | 越权删除、数据不一致 | 添加归属校验 + 关联校验（是否有在住老人） |
| 11 | **`getBedById` 无 IDOR 防护**：任意用户可查询任意床位信息 | `BedServiceImpl.java:51-53` | 越权查看 | 确认 Controller 层已校验 |
| 12 | **`getDevice` 中设备 ID 列表仅含床位 ID**：`Lists.newArrayList(id.toString())` 仅查询当前床位设备，未查询关联房间/楼层设备 | `BedServiceImpl.java:72` | 设备查询不完整 | 确认是否仅需床位设备 |
| 13 | **`getDevice` 设备状态判断逻辑**：只要任一设备数据 status > 0 就设置 bedVo.status = 2，语义不清 | `BedServiceImpl.java:73-79` | 状态含义不明 | 添加注释说明 status=2 含义 |

---

## 三、楼层服务模块审计

### 3.1 楼层服务概览

**文件**：`FloorServiceImpl.java`（94行）

**核心方法**：
- `addFloor` - 新增楼层
- `deleteFloor` - 根据 ID 删除楼层
- `updateFloor` - 更新楼层（自动设置 updateTime）
- `getFloor` - 根据 ID 查询楼层
- `getAllFloors` - 查询所有楼层
- `getAllWithRoomAndBed` - 查询所有楼层（含房间和床位）
- `selectAllByDevice` - 查询所有楼层（含设备）
- `selectAllByNur` - 查询所有楼层（含护理数据）

### 3.2 设计亮点
- ✅ **updateFloor 自动设置时间**：`floor.setUpdateTime(LocalDateTime.now())` 自动维护更新时间
- ✅ **多场景查询**：提供 4 种查询方法满足不同业务需求

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 14 | **`addFloor` 无参数校验**：未校验楼层名称/编号是否重复 | `FloorServiceImpl.java:35-39` | 重复数据 | 添加唯一索引或重复校验 |
| 15 | **`deleteFloor` 无关联校验**：未校验楼层下是否有房间/床位/老人 | `FloorServiceImpl.java:45-47` | 数据不一致 | 添加关联校验（是否有子数据） |
| 16 | **`getFloor` 无空值判断**：若 ID 不存在返回 null，`BeanUtils.copyProperties(null, floorVo)` 可能异常 | `FloorServiceImpl.java:63-68` | 服务器内部错误 | 添加空值判断 |
| 17 | **所有方法无 IDOR 防护**：任意用户可操作任意楼层数据 | `FloorServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |

---

## 四、前端入住申请列表页审计

### 4.1 入住申请列表页概览

**文件**：`src/pages/enterQuit/enter/index.vue`（116行）+ `constants.ts`（53行）

### 4.2 设计亮点
- ✅ **标准列表页模式**：SearchFormBox + TableList 组件化
- ✅ **分页逻辑正确**：翻页时更新 pagination 并重新查询
- ✅ **清空搜索字段**：`handleClear` 删除对应字段后刷新
- ✅ **发起申请**：点击按钮清空 userStore 后跳转到详情页

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 18 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true` | `enter/index.vue:58,64` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 19 | **无错误处理**：`getList` 无 catch 块，接口失败时无提示 | `enter/index.vue:57-66` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 20 | **`TableList` 组件 `rowKey="index"`**：使用 index 作为行 key，在增删时 key 不稳定 | `TableList.vue:90` | 动画/渲染异常 | 使用唯一 id（如 `row.id`） |

---

## 五、前端入住申请详情页审计

### 5.1 入住申请详情页概览

**文件**：`src/pages/enterQuit/enter/details.vue`（1218行）

**说明**：该页面是系统中最复杂的页面之一，包含 5 个步骤条（申请入住→入住评估→入住审批→入住配置→签约办理），支持新建/编辑/查看/审批/驳回/撤回等多种操作模式。

### 5.2 设计亮点
- ✅ **步骤条驱动**：使用 `t-steps` 展示 5 步流程，根据 flowStatus 切换步骤
- ✅ **组件化拆分**：ApplyForm/ApplyBaseInfo/AssessmentForm/ConfigurationForm/TransactForm/RightApply/ApplyApproval 7 个子组件
- ✅ **本地缓存**：使用 userStore 保存表单数据，支持分步填写
- ✅ **防重复提交**：`isChick` 标志位 + 3 秒定时器
- ✅ **操作弹层**：撤回/驳回/拒绝使用 OperateDialog 确认
- ✅ **数据比较**：通过 updateTime 比较本地缓存与后端数据的新旧
- ✅ **生命周期清理**：`onUnmounted` 中移除 scroll 监听

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 21 | **`route.query.* as string` 类型断言不安全**：`code`/`assigneeId`/`taskId` 可能为 string[] 或 undefined | `enter/details.vue:409-411` | 页面崩溃 | 添加空值判断与类型收窄 |
| 22 | **`apply.value.clientHeight` 可能 NPE**：若 `apply` 引用未绑定，`clientHeight` 抛 NPE | `RightApply.vue:111` | 页面崩溃 | 添加 `apply.value?.clientHeight` 可选链 |
| 23 | **`height()` 函数名与变量名冲突**：`const height = function() {...}` 与 `const height = Number(...)` 冲突 | `enter/details.vue:427-441` | 可读性差、潜在错误 | 重名为 `checkHeight()` |
| 24 | **scroll 监听器使用 `e.target.className` 判断**：依赖 DOM 类名，易受样式变更影响 | `enter/details.vue:512-519` | 滚动判断失效 | 使用 ref 引用具体 DOM 元素 |
| 25 | **`approveData.value.retreat.id = Number(...)` 类型转换**：若 id 为 null/undefined，`Number(null)` = 0 | `enter/details.vue:533` | 数据错误 | 添加空值判断 |
| 26 | **大量 `JSON.parse` 无 try/catch**：`res.data.checkIn.otherApplyInfo` 等格式错误时抛异常 | `enter/details.vue:575,589,603,615` | 页面崩溃 | 添加 try/catch 或后端保证格式 |
| 27 | **`approveData` 初始化 `retreat: {}` 导致模板中大量 `retreat?.` 判断**：模板中 10+ 处使用 `approveData.retreat?.` 防御 | `enter/details.vue` | 代码冗余 | 使用 `v-if` 控制渲染时机或提供默认值 |
| 28 | **`handleIsChick` 定时器逻辑错误**：`setTimeout` 内调用 `clearTimeout(timer)` 无意义 | `enter/details.vue:679-683` | 代码冗余 | 移除内层 `clearTimeout` 或使用 `setInterval` |
| 29 | **步骤条点击逻辑 `if (val > approveData.value.flowStatus)` 判断顺序问题**：应先判断 `>` 再设置值 | `enter/details.vue:950-966` | 逻辑混乱 | 调整判断顺序 |
| 30 | **`localStorageData` 使用 userStore 存储敏感表单数据**：userStore 持久化到 localStorage，身份证号/手机号等明文存储 | `enter/details.vue` | 敏感数据泄露 | 使用内存存储或加密存储 |
| 31 | **`isShowSave`/`isShowTab3` 状态机复杂**：5 个步骤 × 多种状态组合，逻辑复杂 | `enter/details.vue` | 维护困难 | 抽取为状态机 composable |
| 32 | **签约办理 `signDate` 格式拼接**：`dayjs(configVallue.signDate).format('YYYY-MM-DD') + ' 00:00:00'` 依赖前端时区 | `enter/details.vue:822-824` | 时间不一致 | 后端接收时间戳或统一 UTC |

---

## 六、前端退住申请列表页审计

### 6.1 退住申请列表页概览

**文件**：`src/pages/enterQuit/quit/index.vue`（112行）+ `quit/components/TableList.vue`（97行）+ `quit/constants.ts`（47行）

### 6.2 设计亮点
- ✅ **标准列表页模式**：与入住申请页一致
- ✅ **分页逻辑正确**：翻页时更新 pagination 并重新查询
- ✅ **清空搜索字段**：`handleClear` 清空对应字段后刷新

### 6.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 33 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：同 #18 | `quit/index.vue:55,61` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 34 | **无错误处理**：`getList` 无 catch 块，接口失败时无提示 | `quit/index.vue:54-63` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 35 | **`handleClear` 赋值为空字符串而非 delete**：`pagination.value.retreatCode = ''` 应删除字段 | `quit/index.vue:97-105` | 空字符串传递给后端 | 使用 `delete` 删除字段（与入住页一致） |
| 36 | **`TableList` 组件 `rowKey="index"`**：同 #20 | `quit/components/TableList.vue:84` | 动画/渲染异常 | 使用唯一 id |

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 36 项 | 事务缺失、IDOR 防护缺失、NPE 风险、前端类型不安全、敏感数据明文存储、loading 失效 |

### 7.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`checkIn` 未指定 rollbackFor**（#1）：入住配置涉及床位状态、老人数据、流程状态、操作记录 4 步操作，受检异常不回滚
2. **`checkIn` 无 IDOR 防护**（#4）：越权操作任意老人入住配置（资金/床位）
3. **`deleteFloor` 无关联校验**（#15）：删除楼层可能导致子数据（房间/床位/老人）孤立
4. **`route.query.* as string` 类型断言不安全**（#21）：页面崩溃
5. **userStore 存储身份证号/手机号明文**（#30）：敏感数据泄露

**中等优先级（1-2 周）**：
- `applyNursingLevel` 预建最小配置无唯一约束保护（#5）
- `checkIn` 中 `elderMapper.selectByPrimaryKey` 无空值判断（#6、#7）
- `updateBed`/`deleteBedById`/`getBedById` 无 IDOR 防护（#9、#10、#11）
- `addBed` 使用魔法数字 0（#8）
- `dataLoading` 初始化错误（#18、#33）
- 无错误处理（#19、#34）
- `handleClear` 赋值为空字符串（#35）
- `rowKey="index"`（#20、#36）

**低优先级（1 个月）**：
- `checkIn` 床位信息拼接使用 `:` 分隔（#2）
- `bedById.setBedNumber(bedById.getBedNumber())` 自赋值（#3）
- `getDevice` 设备查询范围确认（#12、#13）
- `addFloor` 无参数校验（#14）
- `getFloor` 无空值判断（#16）
- 楼层服务所有方法无 IDOR 防护（#17）
- `apply.value.clientHeight` NPE（#22）
- `height()` 函数名冲突（#23）
- scroll 监听器依赖 className（#24）
- `approveData.value.retreat.id` 类型转换（#25）
- 大量 `JSON.parse` 无 try/catch（#26）
- `approveData` 初始化导致大量 `retreat?.` 判断（#27）
- `handleIsChick` 定时器逻辑错误（#28）
- 步骤条点击逻辑判断顺序（#29）
- 状态机复杂（#31）
- `signDate` 格式拼接依赖前端时区（#32）

### 7.3 入住配置服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **时间校验** | ✅ 通过 | 费用期限在入住期限内 |
| **事务保护** | ⚠️ 部分 | 有 @Transactional 但未指定 rollbackFor |
| **床位状态联动** | ✅ 通过 | 配置入住时自动更新床位状态为 2 |
| **流程状态推进** | ✅ 通过 | 自动推进到 SIGN（4） |
| **合同编号生成** | ✅ 通过 | 使用 CodeUtil 生成 |
| **评估定级联动** | ✅ 通过 | 写入/预建护理等级 |
| **IDOR 防护** | ❌ 失败 | checkIn 无归属校验 |
| **空值防御** | ❌ 失败 | elderMapper/checkInMapper selectByPrimaryKey 无空值判断 |

### 7.4 前端入住/退住申请页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **步骤条驱动** | ✅ 通过 | 5 步流程，支持新建/编辑/查看/审批/撤回 |
| **组件化拆分** | ✅ 通过 | 7 个子组件分离 |
| **本地缓存** | ✅ 通过 | userStore 保存表单数据 |
| **防重复提交** | ✅ 通过 | isChick + 3 秒定时器 |
| **生命周期清理** | ✅ 通过 | onUnmounted 移除 scroll 监听 |
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **错误处理** | ❌ 失败 | 无 catch 块 |
| **类型安全** | ❌ 失败 | route.query.* as string 断言不安全 |
| **敏感数据保护** | ❌ 失败 | userStore 明文存储身份证号/手机号 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **补充 `checkIn` 事务 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **添加 `checkIn` IDOR 防护**：校验 elderId 属于当前操作人
- [ ] **添加 `deleteFloor` 关联校验**：校验是否有子数据
- [ ] **修复 `route.query.*` 类型断言**：添加空值判断与类型收窄
- [ ] **敏感数据加密存储**：userStore 中身份证号/手机号加密

### 8.2 短期（1-2 周）

- [ ] **修复 `applyNursingLevel` 并发预建唯一约束**
- [ ] **添加 `checkIn` 空值判断**：elderMapper/checkInMapper selectByPrimaryKey
- [ ] **添加 `updateBed`/`deleteBedById`/`getBedById` IDOR 防护**
- [ ] **抽取 BedStatus 枚举**：替代魔法数字 0
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `getList` 错误处理**：catch 块 + MessagePlugin.error
- [ ] **统一 `handleClear` 清空逻辑**：使用 delete 删除字段
- [ ] **修复 `rowKey="index"`**：使用唯一 id

### 8.3 中期（1-2 月）

- [ ] **重构 `checkIn` remark 拼接**：使用 JSON 或独立字段
- [ ] **抽取入住流程状态机 composable**：简化 isShowSave/isShowTab3 逻辑
- [ ] **添加楼层服务 IDOR 防护**
- [ ] **修复 `height()` 函数名冲突**
- [ ] **scroll 监听器使用 ref 替代 className 判断**
- [ ] **为 `JSON.parse` 添加 try/catch**
- [ ] **统一 `signDate` 时间格式**：使用时间戳

### 8.4 长期（2-3 月）

- [ ] **入住配置服务单元测试**：覆盖 checkIn/applyNursingLevel 各分支
- [ ] **床位/楼层服务集成测试**：覆盖 CRUD 各分支
- [ ] **前端入住详情页 E2E 测试**：覆盖 5 步流程
- [ ] **敏感数据脱敏规范**：统一前后端敏感数据处理
- [ ] **前端 composable 抽取**：useCheckInFlow / useStepWizard

---

_本轮审查方式：入住配置服务全量审计（CheckInConfigServiceImpl 196 行，含入住配置+评估定级联动）、床位服务全量审计（BedServiceImpl 86 行）、楼层服务全量审计（FloorServiceImpl 94 行）、前端入住申请列表页审计（enterQuit/enter/index.vue 116 行 + constants.ts 53 行）、前端入住申请详情页审计（enterQuit/enter/details.vue 1218 行，含 5 步流程）、前端退住申请列表页审计（enterQuit/quit/index.vue 112 行 + TableList.vue 97 行 + constants.ts 47 行）。_
