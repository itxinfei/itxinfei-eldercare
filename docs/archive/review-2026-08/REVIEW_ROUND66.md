# 第六十六轮审查结果（告警规则服务+设备数据服务+前端设备设施与设备管理页面深度审计）

> 本轮重点：告警规则服务（AlertRuleServiceImpl 73 行，含 IDOR 修复）、设备数据服务（DeviceDataServiceImpl 94 行，含 fastjson 使用）、前端设备报警列表页（intelligence/facility/index.vue + DialogFrom.vue + TableList.vue）、前端设备管理列表页（intelligence/equipment/index.vue + DialogFrom.vue + TableList.vue）。

---

## 一、告警规则服务模块审计

### 1.1 告警规则服务概览

**文件**：`AlertRuleServiceImpl.java`（73行）

**核心方法**：
- `getAlertRulePage` - 分页查询告警规则（含规则字符串拼接）
- `deleteAlertRule` - 删除告警规则
- `updateAlertRule` - 更新告警规则（含 IDOR 修复）
- `readAlertRule` - 查询告警规则详情
- `createAlertRule` - 新增告警规则
- `enableOrDisable` - 启用/禁用

### 1.2 设计亮点
- ✅ **updateAlertRule IDOR 修复**：注释清晰说明修复逻辑，以路径参数 id 为准覆盖 body 的 id，保证"URL 即权限边界"
- ✅ **字段映射清晰**：productKey ↔ productId、deviceId ↔ relatedDevice 映射明确
- ✅ **规则字符串拼接**：`StringBuilder` 拼接规则描述，语义清晰（"ThingModelPropertyDeviceValue > 阈值 持续触发 N 个周期时发生报警"）

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`readAlertRule` 无空值判断**：若 id 不存在，`selectByPrimaryKey` 返回 null，`BeanUtil.toBean(null, AlertRuleVo.class)` 可能 NPE | `AlertRuleServiceImpl.java:52-58` | 服务器内部错误 | 添加空值判断，抛业务异常 |
| 2 | **`deleteAlertRule` 无关联校验**：未校验是否有告警记录关联 | `AlertRuleServiceImpl.java:35-37` | 数据不一致 | 添加关联校验或确认无关联影响 |
| 3 | **`createAlertRule` 无参数校验**：未校验规则名称/阈值是否合法 | `AlertRuleServiceImpl.java:62-67` | 脏数据入库 | 添加参数校验（如 duration > 0） |
| 4 | **`enableOrDisable` 无状态校验**：可重复启用/禁用 | `AlertRuleServiceImpl.java:70-72` | 业务逻辑错误 | 添加状态校验（避免重复操作） |
| 5 | **所有方法无 IDOR 防护（除 updateAlertRule）**：deleteAlertRule/readAlertRule 未校验归属 | `AlertRuleServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 6 | **`getAlertRulePage` 中 `v.setProductKey(v.getProductId())` 疑似冗余**：productKey 与 productId 语义重复 | `AlertRuleServiceImpl.java:27` | 代码冗余 | 确认是否可删除或合并 |

---

## 二、设备数据服务模块审计

### 2.1 设备数据服务概览

**文件**：`DeviceDataServiceImpl.java`（94行）

**核心方法**：
- `selectDeviceNamesByElderIds` - 根据老人 ID 列表查询设备名称
- `existByDeviceName` - 判断设备名称是否存在
- `createDeviceData` - 新增设备数据（含 null 防御）
- `readDeviceData` - 查询设备数据详情
- `updateDeviceData` - 更新设备数据（含处理人回填）
- `deleteDeviceData` - 删除设备数据
- `getDeviceDataPage` - 分页查询设备数据
- `getDeviceWeekDataPage` - 分页查询设备周数据

### 2.2 设计亮点
- ✅ **createDeviceData null 防御**：注释清晰，防御 null 入参避免空实体落库
- ✅ **updateDeviceData 处理人回填**：从 UserThreadLocal 获取当前用户，自动填充 processor 字段
- ✅ **updateDeviceData subject 防空处理**：对 JSON.parseObject 做空值判断，避免 NPE
- ✅ **readDeviceData null 判断**：deviceData 为 null 时返回 null（但调用方需处理）

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 7 | **`readDeviceData` 返回 null 未处理**：调用方可能 NPE | `DeviceDataServiceImpl.java:51-57` | 前端空指针 | 抛业务异常"设备数据不存在" |
| 8 | **`updateDeviceData` 使用 fastjson**：`JSON.parseObject(subject, User.class)` 使用 fastjson，存在安全漏洞风险 | `DeviceDataServiceImpl.java:66` | 安全漏洞 | 替换为 hutool-json 或 Jackson |
| 9 | **`updateDeviceData` 使用魔法数字 "3"**：`deviceData.setStatus("3")` 语义不明 | `DeviceDataServiceImpl.java:71` | 可读性差 | 抽取为 `DeviceDataStatus.PROCESSED` 枚举 |
| 10 | **`deleteDeviceData` 无关联校验**：未校验是否有处理记录关联 | `DeviceDataServiceImpl.java:77-79` | 数据不一致 | 添加关联校验或确认无关联影响 |
| 11 | **所有方法无 IDOR 防护**：任意用户可操作任意设备数据 | `DeviceDataServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 12 | **`createDeviceData` 无参数校验**：仅防御 null，未校验字段合法性 | `DeviceDataServiceImpl.java:42-48` | 脏数据入库 | 添加字段校验 |
| 13 | **`getDeviceDataPage`/`getDeviceWeekDataPage` 未使用常量**：分页参数未使用 Constants | `DeviceDataServiceImpl.java:82-93` | 无实际影响 | 确认是否需要统一 |

---

## 三、前端设备报警列表页审计

### 3.1 设备报警列表页概览

**文件**：`intelligence/facility/index.vue`（163行）+ `DialogFrom.vue`（125行）+ `TableList.vue`（108行）

### 3.2 设计亮点
- ✅ **标准列表页模式**：SearchFormBox + TableList + DialogFrom + SwitchBar 组件化
- ✅ **Tab 状态筛选**：SwitchBar 切换报警状态（未处理/已处理/全部）
- ✅ **处理弹窗分离**：DialogFrom 组件分离处理结果录入
- ✅ **清空搜索字段**：`handleClear` 使用 delete 删除字段（与标准一致）
- ✅ **表单重置**：关闭弹窗时调用 `formRef.value.handleClear()`

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 14 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true` | `facility/index.vue:77,83` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 15 | **`handleSub` 失败无提示**：`deviceUpdate` 失败时无错误提示 | `facility/index.vue:88-100` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 16 | **`dataLoading` 未绑定到模板**：`dataLoading` 定义了但未传递给 TableList 组件 | `facility/index.vue:21-27` | loading 状态无效 | 绑定到 TableList 的 loading 属性 |
| 17 | **`rowKey="index"`**：使用 index 作为行 key，在增删时 key 不稳定 | `facility/components/TableList.vue:95` | 动画/渲染异常 | 使用唯一 id（如 `row.id`） |
| 18 | **`handleOpen` 按钮状态判断**：模板中 `:class="row.status === 3 ? 'disabled' : ''"` 仅样式禁用，点击仍会触发 | `facility/components/TableList.vue:38` | 重复处理 | 在 `handleOpen` 方法中添加状态判断（已有，但模板样式与逻辑不一致） |

---

## 四、前端设备管理列表页审计

### 4.1 设备管理列表页概览

**文件**：`intelligence/equipment/index.vue`（323行）+ `DialogFrom.vue`（430行）+ `TableList.vue`（172行）

### 4.2 设计亮点
- ✅ **产品筛选**：顶部产品 Select 筛选设备
- ✅ **多弹窗分离**：DialogFrom（新增/编辑）+ Delete（删除）+ OldManSelect（老人选择）
- ✅ **接入类别切换**：locationType 0=老人/1=位置，动态切换表单字段
- ✅ **楼层房间床位级联**：Cascader 三级联动选择
- ✅ **表单校验完整**：设备名称正则校验（validateForbid）、必填校验
- ✅ **防重复提交**：增删改后 1 秒刷新（等待阿里云设备创建完成）
- ✅ **数据回显处理**：编辑时回显楼层/房间/床位路径（f/r/b 前缀处理）

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 19 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true` | `equipment/index.vue:159,170` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 20 | **`setTime` 定时器逻辑错误**：`setTimeout` 后立即 `clearTimeout(timer)`，定时器永远不会执行 | `equipment/index.vue:210-216` | 列表不刷新 | 删除 `clearTimeout(timer)` 或使用 onUnmounted 清理 |
| 21 | **`handleAdd`/`handleEditForm` 失败无提示**：addDevice/editDevice 失败时无错误提示 | `equipment/index.vue:189-207` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 22 | **`handleDelete` 失败无提示**：deleteDevice 失败时无错误提示 | `equipment/index.vue:254-265` | 用户无法感知失败 | 添加 else 分支 + MessagePlugin.error |
| 23 | **`getProduct` 失败无处理**：getProductList 失败时无提示，且 `productData.value[0].productKey` 可能 NPE | `equipment/index.vue:120-127` | 页面崩溃 | 添加空值判断 + catch 块 |
| 24 | **`getDetails` 失败无处理**：getDetail 失败时无提示 | `equipment/index.vue:174-187` | 用户无法感知失败 | 添加 catch 块 + 错误提示 |
| 25 | **`handleRadio` 重置表单数据**：切换接入类别时 `delete formData.value.name`/`delete formData.value.elderId` 可能导致表单校验异常 | `DialogFrom.vue:375-399` | 表单状态异常 | 使用 `form.value.reset()` 或仅重置必要字段 |
| 26 | **`getStrArr` 无空值判断**：`props.data.deviceDescription.split(',')` 在 deviceDescription 为 null/undefined 时抛 NPE | `DialogFrom.vue:368-373` | 页面崩溃 | 添加空值判断 |
| 27 | **`rowKey="index"`**：使用 index 作为行 key | `equipment/components/TableList.vue:136` | 动画/渲染异常 | 使用唯一 id（如 `row.iotId`） |
| 28 | **`handleOpen` 路由跳转未编码 URL 参数**：`query: { iotId: val.iotId, productKey: val.productKey }` 未编码 | `equipment/components/TableList.vue:155-158` | URL 参数异常 | 使用 encodeURIComponent 编码 |
| 29 | **`watch(props, ...)` 整个 props 监听**：监听整个 props 对象，任何属性变化都会触发，性能差 | `equipment/components/TableList.vue:129-131` | 性能问题 | 改为监听特定属性 `watch(() => props.pagination, ...)` |

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 29 项 | IDOR 防护缺失、fastjson 安全漏洞、NPE 风险、loading 失效、定时器逻辑错误、URL 参数未编码 |

### 5.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`setTime` 定时器逻辑错误**（#20）：`setTimeout` 后立即 `clearTimeout`，列表永不刷新
2. **`updateDeviceData` 使用 fastjson**（#8）：fastjson 存在安全漏洞风险
3. **`getProduct` 失败无处理 + `productData.value[0].productKey` 可能 NPE**（#23）：页面崩溃
4. **`getStrArr` 无空值判断**（#26）：`deviceDescription.split(',')` 在 null 时崩溃

**中等优先级（1-2 周）**：
- `readAlertRule` 无空值判断（#1）
- `readDeviceData` 返回 null 未处理（#7）
- `updateDeviceData` 使用魔法数字 "3"（#9）
- 所有服务方法无 IDOR 防护（#5、#11）
- `dataLoading` 初始化错误（#14、#19）
- `handleSub`/`handleAdd`/`handleEditForm`/`handleDelete` 失败无提示（#15、#21、#22）
- `getDetails` 失败无处理（#24）
- `rowKey="index"`（#17、#27）
- URL 参数未编码（#28）

**低优先级（1 个月）**：
- `deleteAlertRule` 无关联校验（#2）
- `createAlertRule` 无参数校验（#3）
- `enableOrDisable` 无状态校验（#4）
- `getAlertRulePage` 中 `setProductKey` 疑似冗余（#6）
- `deleteDeviceData` 无关联校验（#10）
- `createDeviceData` 无参数校验（#12）
- `dataLoading` 未绑定到模板（#16）
- `handleOpen` 按钮状态判断（#18）
- `handleRadio` 重置表单数据（#25）
- `watch(props, ...)` 整个 props 监听（#29）

### 5.3 告警规则服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **updateAlertRule IDOR 修复** | ✅ 通过 | 路径参数 id 覆盖 body id |
| **规则字符串拼接** | ✅ 通过 | StringBuilder 拼接清晰 |
| **空值防御** | ❌ 失败 | readAlertRule 无空值判断 |
| **IDOR 防护** | ⚠️ 部分 | updateAlertRule 已修复，delete/read 未防护 |
| **参数校验** | ❌ 失败 | createAlertRule 无参数校验 |
| **状态校验** | ❌ 失败 | enableOrDisable 无状态校验 |

### 5.4 设备数据服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **createDeviceData null 防御** | ✅ 通过 | 防御 null 入参 |
| **updateDeviceData 处理人回填** | ✅ 通过 | 自动填充 processor |
| **updateDeviceData subject 防空** | ✅ 通过 | 避免 JSON.parseObject NPE |
| **readDeviceData null 判断** | ⚠️ 部分 | 返回 null，调用方需处理 |
| **fastjson 使用** | ❌ 失败 | 存在安全漏洞风险 |
| **魔法数字** | ❌ 失败 | setStatus("3") 语义不明 |
| **IDOR 防护** | ❌ 失败 | 所有方法无归属校验 |

### 5.5 前端设备设施与设备管理页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **标准列表页模式** | ✅ 通过 | SearchFormBox + TableList + DialogFrom |
| **Tab 状态筛选** | ✅ 通过 | SwitchBar 切换报警状态 |
| **产品筛选** | ✅ 通过 | 顶部产品 Select 筛选 |
| **接入类别切换** | ✅ 通过 | locationType 动态切换表单字段 |
| **楼层房间床位级联** | ✅ 通过 | Cascader 三级联动 |
| **表单校验** | ✅ 通过 | 设备名称正则 + 必填校验 |
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **定时器逻辑** | ❌ 失败 | setTime 中 clearTimeout 立即执行 |
| **错误处理** | ❌ 失败 | handleSub/handleAdd/handleEditForm/handleDelete 失败无提示 |
| **空值防御** | ❌ 失败 | getStrArr/productData[0] 可能 NPE |
| **rowKey** | ❌ 失败 | rowKey="index" |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **修复 `setTime` 定时器逻辑**：删除 `clearTimeout(timer)` 或改为 onUnmounted 清理
- [ ] **替换 fastjson**：`DeviceDataServiceImpl.java:66` 的 fastjson 替换为 hutool-json 或 Jackson
- [ ] **添加 `getProduct` 空值判断**：`productData.value[0]?.productKey`
- [ ] **添加 `getStrArr` 空值判断**：`props.data.deviceDescription?.split(',')`
- [ ] **添加 `readAlertRule` 空值判断**：抛业务异常

### 6.2 短期（1-2 周）

- [ ] **添加 `readDeviceData` 空值处理**：抛业务异常
- [ ] **抽取 `DeviceDataStatus` 枚举**：替代魔法数字 "3"
- [ ] **添加服务 IDOR 防护**：确认 Controller 层已校验或添加归属校验
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `handleSub`/`handleAdd`/`handleEditForm`/`handleDelete` 失败提示**
- [ ] **添加 `getDetails` 错误处理**
- [ ] **修复 `rowKey="index"`**：使用唯一 id
- [ ] **URL 参数编码**：`iotId`/`productKey` 使用 encodeURIComponent

### 6.3 中期（1-2 月）

- [ ] **添加 `deleteAlertRule`/`deleteDeviceData` 关联校验**
- [ ] **添加 `createAlertRule`/`createDeviceData` 参数校验**
- [ ] **添加 `enableOrDisable` 状态校验**
- [ ] **绑定 `dataLoading` 到模板**
- [ ] **修复 `handleRadio` 重置表单逻辑**
- [ ] **优化 `watch(props, ...)` 为特定属性监听**

### 6.4 长期（2-3 月）

- [ ] **告警规则服务单元测试**：覆盖 getAlertRulePage/updateAlertRule/enableOrDisable
- [ ] **设备数据服务集成测试**：覆盖 createDeviceData/updateDeviceData/readDeviceData
- [ ] **前端设备管理页 E2E 测试**：覆盖新增/编辑/删除/查看流程
- [ ] **fastjson 全量替换**：全项目排查 fastjson 使用情况

---

_本轮审查方式：告警规则服务全量审计（AlertRuleServiceImpl 73 行，含 IDOR 修复）、设备数据服务全量审计（DeviceDataServiceImpl 94 行，含 fastjson 使用）、前端设备报警列表页审计（intelligence/facility/index.vue 163 行 + DialogFrom.vue 125 行 + TableList.vue 108 行）、前端设备管理列表页审计（intelligence/equipment/index.vue 323 行 + DialogFrom.vue 430 行 + TableList.vue 172 行）。_
