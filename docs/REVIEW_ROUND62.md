# 第六十二轮审查结果（余额服务+老人服务资金安全核心+前端余额查询与房间类型管理页面深度审计）

> 本轮重点：余额服务（BalanceServiceImpl 141 行，资金安全核心）、老人服务（ElderServiceImpl 211 行）、前端余额查询页（financing/balance/index.vue + constants.ts）、前端房间类型管理页（liveIn/bed/houseType/index.vue 617 行，含楼层/房间/床位管理）。

---

## 一、余额服务模块审计（资金安全核心）

### 1.1 余额服务概览

**文件**：`BalanceServiceImpl.java`（141行）

**核心方法**：
- `selectByElderId` - 根据老人 ID 查询余额
- `save` - 保存余额（有主键更新，无主键新增）
- `page` - 分页查询（含押金信息）
- `close` - 关闭余额账户
- `incrementPrepaid` - 原子增减预交款余额

### 1.2 设计亮点

- ✅ **`save` 并发安全**：`DuplicateKeyException` 兜底并发插入冲突，回退到查询已有记录再更新
- ✅ **`updateByPrimaryKeySelective`**：仅更新非空字段，避免把未传字段（如 deposit_amount）覆盖成 null 而清掉押金
- ✅ **`incrementPrepaid` 原子增量**：SQL 级别 `prepaid_balance = prepaid_balance + amount`，无需先读出再写回，避免并发丢失更新
- ✅ **`close` 事务保护**：`@Transactional(rollbackFor = Exception.class)` 保证余额删除 + 账单关闭原子性
- ✅ **余额不存在兜底**：`close` 时余额不存在直接关账单，避免 NPE 导致退住清算中断

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`save` 无事务注解**：`save` 包含查-插-改多步操作，无 `@Transactional`，并发场景下可能不一致 | `BalanceServiceImpl.java:55-77` | 并发资损 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **`page` N+1 查询**：分页后每条余额记录触发一次押金账单查询（实际：1 次批量查 bills，非 N+1，但需确认） | `BalanceServiceImpl.java:87-97` | 性能问题 | 当前实现已优化为批量查询（`selectDepositByEldersAndStatus`），但需确认 Mapper SQL 使用 `IN` |
| 3 | **`selectByElderId` 无 IDOR 防护**：任意用户可查询任意老人余额 | `BalanceServiceImpl.java:36-38` | 越权查看财务数据 | 确认 Controller 层已校验 |
| 4 | **`close` 无 IDOR 防护**：任意用户可关闭任意老人余额账户 | `BalanceServiceImpl.java:108-129` | 越权操作资金 | 添加归属校验 |

---

## 二、老人服务模块审计

### 2.1 老人服务概览

**文件**：`ElderServiceImpl.java`（211行）

**核心方法**：
- `insert` - 插入老人信息（含重名处理）
- `selectByPrimaryKey` - 根据 ID 查询
- `updateByPrimaryKeySelective` - 选择性更新
- `updateByPrimaryKey` - 全量更新
- `deleteByPrimaryKey` - 根据 ID 删除
- `selectByIdCardAndName` - 根据身份证号+姓名查询
- `selectListForJob` - 分页游标查询在住老人（月度任务专用）
- `setNursing` - 设置护理老人关联
- `clearBedNum` - 清除老人床位编号

### 2.2 设计亮点

- ✅ **`insert` 事务保护**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **`selectListForJob` 分页游标**：避免一次性全表载入所有在住老人，降低内存峰值
- ✅ **`setNursing` 先删后增**：`deleteByElderIds` + `batchInsert` 保证数据一致性

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 5 | **重名处理逻辑可疑**：同名时修改新记录姓名（`elder.getName() + i`）并更新旧记录 remark，导致老人姓名被修改（如"张三"变成"张三1"） | `ElderServiceImpl.java:57-64` | 数据混乱 | 身份证号应唯一，不应修改姓名；建议改为抛异常"该身份证号+姓名已存在" |
| 6 | **`selectByPrimaryKey` 无 IDOR 防护**：任意用户可查询任意老人信息 | `ElderServiceImpl.java:82-85` | 越权查看 | 确认 Controller 层已校验 |
| 7 | **`updateByPrimaryKey` 无 IDOR 防护**：任意用户可修改任意老人信息 | `ElderServiceImpl.java:113-116` | 越权修改 | 添加归属校验 |
| 8 | **`updateByPrimaryKeySelective` 无 IDOR 防护**：任意用户可修改任意老人信息 | `ElderServiceImpl.java:91-107` | 越权修改 | 添加归属校验 |
| 9 | **`deleteByPrimaryKey` 无 IDOR 防护 + 无关联校验**：任意用户可删除任意老人，且未校验是否有入住/账单关联数据 | `ElderServiceImpl.java:43-45` | 越权删除、数据不一致 | 添加归属校验 + 关联校验 |
| 10 | **`insert` 状态使用魔法数字 4**：`elder.setStatus(4)` 语义不明 | `ElderServiceImpl.java:55` | 可读性差 | 抽取 ElderStatus 枚举（如 `PENDING_REVIEW(4)`） |
| 11 | **`selectListForJob` 未指定 rollbackFor**：方法无事务，但调用方可能需要 | `ElderServiceImpl.java:144-148` | 无实际影响 | 确认调用方事务边界 |

---

## 三、前端余额查询页审计

### 3.1 余额查询页概览

**文件**：`src/pages/financing/balance/index.vue`（89行）+ `constants.ts`（36行）

### 3.2 设计亮点

- ✅ **标准列表页模式**：SearchFormBox + TableList 组件化
- ✅ **分页逻辑正确**：翻页时更新 pagination 并重新查询
- ✅ **清空搜索字段**：`handleClear` 删除对应字段后刷新

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 12 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true`，finally 中重复赋值 false 导致 loading 状态失效 | `financing/balance/index.vue:47,54` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 13 | **无错误处理**：`getList` 无 catch 块，接口失败时无提示 | `financing/balance/index.vue:46-55` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 14 | **`constants.ts` 金额字段未格式化**：`prepaidBalance`/`depositAmount` 直接展示数字，未格式化（如千分位/保留两位小数） | `financing/balance/constants.ts:22-28` | 金额显示不友好 | 使用 formatter 格式化金额 |

---

## 四、前端房间类型管理页审计

### 4.1 房间类型管理页概览

**文件**：`src/pages/liveIn/bed/houseType/index.vue`（617行）

**说明**：该页面包含楼层/房间/床位三级管理，是系统中最大的页面之一，复杂度较高。

### 4.2 设计亮点

- ✅ **三级管理架构**：楼层 Tab + 房间列表 + 床位列表
- ✅ **多弹窗分离**：AddFloor/AddRoom/AddBed/CheckRoom/Delete 五个弹窗分离
- ✅ **路由参数类型安全**：`route.query.obj as string` 类型断言 + `decodeURIComponent` 安全取值
- ✅ **错误处理完善**：各操作均有成功/失败提示
- ✅ **userStore 楼层信息缓存**：使用 `userStore.floorInfo` 保存楼层操作状态
- ✅ **删除类型区分**：`delectType` 区分楼层/房间/床位删除

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **`getFloorId` 中调用 `getAllFloorList` 导致无限循环风险**：Tab 切换时 `getFloorId` 调用 `getAllFloorList`，而 `getAllFloorList` 内又可能触发 Tab 切换 | `houseType/index.vue:469-483` | 潜在无限循环 | 将 `getAllFloorList` 调用移到 `getFloorId` 外部，或添加标志位防止重入 |
| 16 | **`tabData.value[0].id]` 无空判断**：`getAllFloorList` 中 `floorId.value = tabData.value[0].id` 在 `tabData` 为空时抛 NPE | `houseType/index.vue:256` | 页面崩溃 | 添加 `tabData.value.length > 0` 判断 |
| 17 | **删除房间/床位失败无提示**：`handleRoomDeleteSubmit`/`handleBedDeleteSubmit` 失败时无错误提示 | `houseType/index.vue:371-377,420-426` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 18 | **楼层删除逻辑复杂**：`handleFloorDeleteSubmit` 中 `isOperateSuccess` + `floorIndex` + `getAllFloorList` 组合逻辑复杂 | `houseType/index.vue:321-332` | 维护困难 | 抽取为独立方法 + 单元测试 |
| 19 | **`dataLoading` 未在模板中使用**：`dataLoading` 定义了但未绑定到任何 loading 组件 | `houseType/index.vue:173` | loading 状态无效 | 绑定到列表组件或删除未使用变量 |

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 19 项 | 资金安全（事务/IDOR）、越权操作、前端 NPE、loading 失效 |

### 5.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`save` 无事务注解**（#1）：查-插-改多步操作无事务保护，并发资损风险
2. **`close` 无 IDOR 防护**（#4）：越权关闭他人余额账户
3. **`deleteByPrimaryKey` 无 IDOR 防护 + 无关联校验**（#9）：越权删除老人
4. **重名处理逻辑可疑**（#5）：同名时修改新记录姓名，数据混乱

**中等优先级（1-2 周）**：
- `selectByPrimaryKey`/`updateByPrimaryKey`/`updateByPrimaryKeySelective` 无 IDOR 防护（#6、#7、#8）
- `selectByElderId` 无 IDOR 防护（#3）
- `insert` 状态使用魔法数字 4（#10）
- `dataLoading` 初始化错误（#12）
- 无错误处理（#13）
- `tabData.value[0].id]` 无空判断（#16）

**低优先级（1 个月）**：
- `page` N+1 查询确认（#2）
- 金额字段未格式化（#14）
- `getFloorId` 调用 `getAllFloorList` 潜在无限循环（#15）
- 删除房间/床位失败无提示（#17）
- 楼层删除逻辑复杂（#18）
- `dataLoading` 未在模板中使用（#19）
- `selectListForJob` 事务边界确认（#11）

### 5.3 余额服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **并发安全（save）** | ✅ 通过 | DuplicateKeyException 兜底 |
| **原子增量（incrementPrepaid）** | ✅ 通过 | SQL 级别 prepaid_balance = prepaid_balance + amount |
| **updateByPrimaryKeySelective** | ✅ 通过 | 避免覆盖未传字段 |
| **close 事务保护** | ✅ 通过 | @Transactional |
| **close 余额不存在兜底** | ✅ 通过 | 直接关账单 |
| **save 事务保护** | ❌ 失败 | 无事务注解 |
| **IDOR 防护** | ❌ 失败 | selectByElderId/close 无归属校验 |

### 5.4 老人服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **insert 事务保护** | ✅ 通过 | @Transactional |
| **selectListForJob 分页游标** | ✅ 通过 | 避免全表载入 |
| **setNursing 先删后增** | ✅ 通过 | deleteByElderIds + batchInsert |
| **重名处理** | ❌ 失败 | 修改姓名逻辑可疑 |
| **IDOR 防护** | ❌ 失败 | select/update/delete 均无归属校验 |
| **关联校验** | ❌ 失败 | deleteByPrimaryKey 无关联校验 |
| **魔法数字** | ❌ 失败 | setStatus(4) 语义不明 |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **添加 `save` 事务注解**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **添加 `close` IDOR 防护**：校验 elderId 归属
- [ ] **添加 `deleteByPrimaryKey` IDOR 防护 + 关联校验**
- [ ] **修复重名处理逻辑**：改为抛异常"该身份证号+姓名已存在"

### 6.2 短期（1-2 周）

- [ ] **添加 `selectByElderId`/`selectByPrimaryKey`/`updateByPrimaryKey`/`updateByPrimaryKeySelective` IDOR 防护**
- [ ] **抽取 ElderStatus 枚举**：替代魔法数字 4
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `getList` 错误处理**：catch 块 + MessagePlugin.error
- [ ] **添加 `tabData.value[0].id]` 空判断**

### 6.3 中期（1-2 月）

- [ ] **确认 `page` Mapper SQL 使用 `IN` 批量查询**
- [ ] **金额字段格式化**：千分位 + 保留两位小数
- [ ] **重构楼层删除逻辑**：抽取为独立方法
- [ ] **修复 `getFloorId` 调用 `getAllFloorList` 潜在无限循环**
- [ ] **添加删除房间/床位失败提示**

### 6.4 长期（2-3 月）

- [ ] **余额服务并发测试**：模拟并发充值/扣减/清算
- [ ] **老人服务集成测试**：覆盖 insert/update/delete 各分支
- [ ] **前端房间类型管理页单元测试**：覆盖楼层/房间/床位 CRUD
- [ ] **ElderStatus 枚举统一**：替代所有魔法数字

---

_本轮审查方式：余额服务全量审计（BalanceServiceImpl 141 行，资金安全核心）、老人服务全量审计（ElderServiceImpl 211 行）、前端余额查询页审计（financing/balance/index.vue 89 行 + constants.ts 36 行）、前端房间类型管理页审计（liveIn/bed/houseType/index.vue 617 行）。_
