# 第六十五轮审查结果（护理等级服务+护理项目服务+护理计划服务+护理项目计划服务+前端护理等级页面深度审计）

> 本轮重点：护理等级服务（NursingLevelServiceImpl 103 行）、护理项目服务（NursingProjectServiceImpl 104 行）、护理计划服务（NursingPlanServiceImpl 155 行）、护理项目计划服务（NursingProjectPlanServiceImpl 56 行）、前端护理等级列表页（serve/plan/grade/index.vue 251 行 + DialogFrom.vue 253 行 + TableList.vue 135 行 + constants.ts 75 行）。

---

## 一、护理等级服务模块审计

### 1.1 护理等级服务概览

**文件**：`NursingLevelServiceImpl.java`（103行）

**核心方法**：
- `listAll` - 查询所有护理等级
- `insertBatch` - 批量插入护理等级
- `getById` - 根据 ID 查询
- `update` - 更新护理等级
- `delete` - 删除护理等级
- `listByPage` - 分页查询
- `enableOrDisable` - 启用/禁用
- `listAllByPlanIds` - 根据计划 ID 列表查询
- `insert` - 插入单条
- `findByName` - 根据名称查询（评估定级联动）

### 1.2 设计亮点
- ✅ **findByName 空值防御**：`name == null || name.trim().isEmpty()` 时返回 null
- ✅ **findByName 精确匹配**：使用 `name.trim().equals(level.getName())` 避免误判
- ✅ **评估定级联动支持**：`findByName` 方法支持依据评估结论名称匹配护理等级种子数据

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`listByPage` 分页参数类型错误**：`Page<List<NursingLevel>>` 应为 `Page<NursingLevel>` | `NursingLevelServiceImpl.java:61` | 编译警告/类型不安全 | 改为 `Page<NursingLevel>` |
| 2 | **`getById` 无空值判断**：若 ID 不存在返回 null，`BeanUtil.toBean(null, ...)` 可能 NPE | `NursingLevelServiceImpl.java:40` | 服务器内部错误 | 添加空值判断 |
| 3 | **`findByName` 全表扫描**：每次调用都 `nursingLevelMapper.listAll()` 全表加载后流式过滤 | `NursingLevelServiceImpl.java:97` | 性能问题 | 添加 `findByName` SQL 方法，按名称查询 |
| 4 | **所有方法无 IDOR 防护**：任意用户可操作任意护理等级数据 | `NursingLevelServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 5 | **`insertBatch` 无参数校验**：未校验列表是否为空 | `NursingLevelServiceImpl.java:32-35` | 无影响但可优化 | 添加空列表判断 |
| 6 | **`enableOrDisable` 无状态校验**：可重复启用/禁用 | `NursingLevelServiceImpl.java:67-69` | 业务逻辑错误 | 添加状态校验（避免重复操作） |

---

## 二、护理项目服务模块审计

### 2.1 护理项目服务概览

**文件**：`NursingProjectServiceImpl.java`（104行）

**核心方法**：
- `add` - 新增护理项目
- `getById` - 根据 ID 查询
- `getByPage` - 分页查询（含绑定计划数量）
- `update` - 更新护理项目
- `deleteById` - 删除护理项目
- `enableOrDisable` - 启用/禁用
- `listAll` - 查询所有

### 2.2 设计亮点
- ✅ **getByPage 绑定数量**：分页查询时关联查询护理项目计划绑定数量
- ✅ **空集合防御**：`CollUtil.isEmpty(ids)` 时直接返回
- ✅ **Optional 防御**：`Optional.ofNullable(groupBy.get(v.getId())).orElse(new ArrayList<>())`

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 7 | **`getByPage` 使用 `nursingProjects.getResult()`**：Page 对象已废弃 `getResult()`，应使用 `stream().collect(Collectors.toList())` | `NursingProjectServiceImpl.java:62-66` | 兼容性差 | 使用 `nursingProjects.stream().map(...).collect(Collectors.toList())` |
| 8 | **`getById` 无空值判断**：若 ID 不存在返回 null，`BeanUtils.copyProperties(null, ...)` 可能 NPE | `NursingProjectServiceImpl.java:49-53` | 服务器内部错误 | 添加空值判断 |
| 9 | **所有方法无 IDOR 防护**：任意用户可操作任意护理项目数据 | `NursingProjectServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 10 | **`add` 无参数校验**：未校验项目名称是否重复 | `NursingProjectServiceImpl.java:42-46` | 重复数据 | 添加唯一索引或重复校验 |
| 11 | **`deleteById` 无关联校验**：未校验是否有护理计划关联 | `NursingProjectServiceImpl.java:90-92` | 数据不一致 | 添加关联校验 |

---

## 三、护理计划服务模块审计

### 3.1 护理计划服务概览

**文件**：`NursingPlanServiceImpl.java`（155行）

**核心方法**：
- `add` - 添加护理计划（含护理项目计划关联）
- `update` - 更新护理计划（先删后增护理项目计划）
- `deleteById` - 删除护理计划
- `getById` - 根据 ID 查询
- `listAll` - 查询所有
- `listByPage` - 分页查询（含绑定等级数量）
- `enableOrDisable` - 启用/禁用

### 3.2 设计亮点
- ✅ **事务保护**：`add` 和 `update` 添加 `@Transactional`
- ✅ **update 空值防御**：`existing == null` 抛业务异常"护理计划不存在"
- ✅ **update 字段补全**：以数据库现有对象为基础，仅覆盖 DTO 中非空字段（`ignoreNullValue()`）
- ✅ **update 先删后增**：删除原有护理项目计划关联，新增新关联
- ✅ **listByPage 绑定数量**：分页查询时关联查询护理等级绑定数量
- ✅ **空集合防御**：`CollUtil.isEmpty(ids)` 时直接返回

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 12 | **`add` 事务未指定 rollbackFor**：`@Transactional` 未指定 `rollbackFor = Exception.class` | `NursingPlanServiceImpl.java:48` | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 13 | **`update` 事务未指定 rollbackFor**：同 #12 | `NursingPlanServiceImpl.java:62` | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 14 | **`listByPage` 分页参数类型错误**：`Page<List<NursingPlan>>` 应为 `Page<NursingPlan>` | `NursingPlanServiceImpl.java:132` | 编译警告/类型不安全 | 改为 `Page<NursingPlan>` |
| 15 | **`getById` 返回 null 未处理**：调用方可能 NPE | `NursingPlanServiceImpl.java:102-108` | 前端空指针 | 抛业务异常"护理计划不存在" |
| 16 | **所有方法无 IDOR 防护**：任意用户可操作任意护理计划数据 | `NursingPlanServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 17 | **`deleteById` 无关联校验**：未校验是否有护理等级关联 | `NursingPlanServiceImpl.java:92-94` | 数据不一致 | 添加关联校验 |

---

## 四、护理项目计划服务模块审计

### 4.1 护理项目计划服务概览

**文件**：`NursingProjectPlanServiceImpl.java`（56行）

**核心方法**：
- `add` - 新增护理项目计划
- `update` - 更新护理项目计划
- `deleteByIds` - 根据 ID 列表删除
- `getById` - 根据 ID 查询
- `addList` - 批量新增

### 4.2 设计亮点
- ✅ **批量操作**：`addList` 支持批量插入
- ✅ **批量删除**：`deleteByIds` 支持批量删除

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 18 | **依赖注入字段名拼写错误**：`nursingProjectPlanMapper` 字段名与构造函数参数名相同，但 `@Autowired` 注解在字段上，构造函数也 `@Autowired`，导致重复注入 | `NursingProjectPlanServiceImpl.java:21-24` | 代码冗余 | 删除字段注入或构造函数注入之一 |
| 19 | **`getById` 无空值判断**：若 ID 不存在返回 null，`BeanUtil.toBean(null, ...)` 可能 NPE | `NursingProjectPlanServiceImpl.java:45-48` | 服务器内部错误 | 添加空值判断 |
| 20 | **所有方法无 IDOR 防护**：任意用户可操作任意护理项目计划数据 | `NursingProjectPlanServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 21 | **`addList` 无参数校验**：未校验列表是否为空 | `NursingProjectPlanServiceImpl.java:51-54` | 无影响但可优化 | 添加空列表判断 |

---

## 五、前端护理等级列表页审计

### 5.1 护理等级列表页概览

**文件**：`serve/plan/grade/index.vue`（251行）+ `DialogFrom.vue`（253行）+ `TableList.vue`（135行）+ `constants.ts`（75行）

### 5.2 设计亮点
- ✅ **标准列表页模式**：SearchFormBox + TableList + DialogFrom + Delete + Forbidden 组件化
- ✅ **多弹窗分离**：新增/编辑/查看/删除/禁用弹窗分离
- ✅ **操作失败提示**：`handleAdd`/`handleEditForm` 失败时展示 `res.msg`
- ✅ **清空搜索字段**：`handleClear` 删除对应字段后刷新
- ✅ **状态筛选**：`status` 字段筛选
- ✅ **禁用/启用逻辑**：`handleForbidden` 根据状态弹出确认或直接操作

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 22 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true` | `grade/index.vue:107,113` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 23 | **无错误处理**：`getList`/`getPlanList` 无 catch 块，接口失败时无提示 | `grade/index.vue:106-122` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 24 | **`statusList[row.status].label` 可能 undefined**：若 row.status 不在 0-1 范围内，访问 `.label` 抛 NPE | `grade/constants.ts:62` | 状态显示异常 | 添加默认值 `statusList[row.status]?.label || '未知'` |
| 25 | **`rowKey="index"`**：使用 index 作为行 key，在增删时 key 不稳定 | `grade/components/TableList.vue:109` | 动画/渲染异常 | 使用唯一 id（如 `row.id`） |
| 26 | **`handleForbiddenSub` 失败无提示**：`levelStatus` 失败时无错误提示 | `grade/index.vue:155-166` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 27 | **`getPlanList` 仅判断 `res.code === 200`**：失败时无提示 | `grade/index.vue:117-122` | 用户看不到计划列表加载失败 | 添加 else 分支提示 |
| 28 | **护理费用格式化问题**：`isDecimals(row.fee) ? row.fee : row.fee + '.00'` 逻辑简单，未处理小数位数 | `grade/components/TableList.vue:23` | 金额显示不统一 | 使用 `decimalsReplenish` 统一格式化 |
| 29 | **`fee` 字段初始化为字符串 `'0.00'`**：`minNum` 中赋值字符串，可能导致类型不一致 | `DialogFrom.vue:245` | 类型不一致 | 使用数字 0 或 0.00 |

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 29 项 | IDOR 防护缺失、事务未指定 rollbackFor、前端 NPE、loading 失效、手机号未脱敏 |

### 6.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`add`/`update` 事务未指定 rollbackFor**（#12、#13）：护理计划添加/更新涉及多表操作，受检异常不回滚
2. **`statusList[row.status].label` 可能 undefined**（#24）：状态显示异常
3. **所有服务方法无 IDOR 防护**（#4、#9、#16、#20）：越权操作他人数据

**中等优先级（1-2 周）**：
- `listByPage` 分页参数类型错误（#1、#14）
- `getById` 无空值判断（#2、#8、#19）
- `findByName` 全表扫描（#3）
- `dataLoading` 初始化错误（#22）
- 无错误处理（#23）
- `handleForbiddenSub` 失败无提示（#26）
- `rowKey="index"`（#25）

**低优先级（1 个月）**：
- `insertBatch` 无参数校验（#5）
- `enableOrDisable` 无状态校验（#6）
- `getByPage` 使用 `getResult()`（#7）
- `add` 无参数校验（#10）
- `deleteById` 无关联校验（#11、#17）
- `getById` 返回 null 未处理（#15）
- 依赖注入字段名拼写错误（#18）
- `addList` 无参数校验（#21）
- `getPlanList` 仅判断 code === 200（#27）
- 护理费用格式化问题（#28）
- `fee` 字段初始化为字符串（#29）

### 6.3 护理等级服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **findByName 空值防御** | ✅ 通过 | null/空字符串返回 null |
| **findByName 精确匹配** | ✅ 通过 | trim + equals |
| **评估定级联动** | ✅ 通过 | 支持按名称匹配 |
| **事务保护** | ⚠️ 部分 | 有 @Transactional 但未指定 rollbackFor |
| **IDOR 防护** | ❌ 失败 | 所有方法无归属校验 |
| **空值防御** | ⚠️ 部分 | getById/findById 无空值判断 |

### 6.4 前端护理等级页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **标准列表页模式** | ✅ 通过 | SearchFormBox + TableList + 多弹窗 |
| **禁用/启用逻辑** | ✅ 通过 | 根据状态弹出确认或直接操作 |
| **操作失败提示** | ⚠️ 部分 | 新增/编辑有提示，删除/禁用无提示 |
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **错误处理** | ❌ 失败 | 无 catch 块 |
| **状态显示** | ⚠️ 部分 | statusList 可能 undefined |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **补充 `add`/`update` 事务 rollbackFor**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **修复 `statusList[row.status].label` 默认值**：添加 `?.` 或 `|| '未知'`
- [ ] **添加 IDOR 防护**：确认 Controller 层已校验或添加归属校验

### 7.2 短期（1-2 周）

- [ ] **修复 `listByPage` 分页参数类型**：`Page<List<NursingLevel>>` → `Page<NursingLevel>`
- [ ] **添加 `getById` 空值判断**：抛业务异常
- [ ] **优化 `findByName` 全表扫描**：添加 `findByName` SQL 方法
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `getList`/`getPlanList` 错误处理**：catch 块 + MessagePlugin.error
- [ ] **添加 `handleForbiddenSub` 失败提示**
- [ ] **修复 `rowKey="index"`**：使用唯一 id

### 7.3 中期（1-2 月）

- [ ] **修复 `getByPage` 使用 `getResult()`**：使用 stream().collect()
- [ ] **添加 `insertBatch`/`addList` 参数校验**
- [ ] **添加 `enableOrDisable` 状态校验**
- [ ] **添加 `deleteById` 关联校验**
- [ ] **修复依赖注入重复注入**
- [ ] **统一护理费用格式化**：使用 `decimalsReplenish`

### 7.4 长期（2-3 月）

- [ ] **护理等级服务单元测试**：覆盖 listAll/findByName/enableOrDisable
- [ ] **护理计划服务集成测试**：覆盖 add/update/deleteById
- [ ] **前端护理等级页 E2E 测试**：覆盖新增/编辑/删除/禁用流程
- [ ] **护理等级-计划-项目关联测试**：覆盖关联关系完整性

---

_本轮审查方式：护理等级服务全量审计（NursingLevelServiceImpl 103 行）、护理项目服务全量审计（NursingProjectServiceImpl 104 行）、护理计划服务全量审计（NursingPlanServiceImpl 155 行）、护理项目计划服务全量审计（NursingProjectPlanServiceImpl 56 行）、前端护理等级列表页审计（serve/plan/grade/index.vue 251 行 + DialogFrom.vue 253 行 + TableList.vue 135 行 + constants.ts 75 行）。_
