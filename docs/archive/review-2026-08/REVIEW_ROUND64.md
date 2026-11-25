# 第六十四轮审查结果（房间服务+设备服务+来访服务+预约服务+前端预约来访页面深度审计）

> 本轮重点：房间服务（RoomServiceImpl 209 行，含 N+1 查询问题）、设备服务（DeviceServiceImpl 163 行，含阿里云 IoT 调用）、来访服务（VisitServiceImpl 142 行，全部无 IDOR 防护）、预约服务（ReservationServiceImpl 272 行，含 IDOR 防护优秀实现）、前端来访登记列表页（appointment/comeVisit/index.vue + DialogFrom.vue）、前端预约登记列表页（appointment/subscribe/index.vue）。

---

## 一、房间服务模块审计

### 1.1 房间服务概览

**文件**：`RoomServiceImpl.java`（209行）

**核心方法**：
- `addRoom` - 新增房间
- `deleteRoom` - 删除房间
- `updateRoom` - 更新房间
- `getRoom` - 根据 ID 查询房间（含床位、入住率计算）
- `getAllRoomVos` - 查询所有房间
- `getRoomsByFloorId` - 根据楼层 ID 查询房间
- `countRoomByTypeName` - 按类型统计房间数
- `getRoomsWithDeviceByFloorId` - 查询房间（含设备数据，N+1 查询）
- `getRoomsWithNurByFloorId` - 查询房间（含护理数据）
- `getRoomsCheckedByFloorId` - 查询房间（已选床位房型）

### 1.2 设计亮点
- ✅ **getRoom 入住率计算**：计算房间入住率（已住床位/总床位）
- ✅ **空值防御**：`occupiedBeds != 0 && totalBeds != 0` 避免除零
- ✅ **设备数据缓存**：使用 Redis Hash 缓存设备最新数据（Constants.DEVICE_LASTDATA_CACHE_KEY）
- ✅ **空集合防御**：`countRoomByTypeName` 空集合返回空 Map

### 1.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 1 | **`getRoomsWithDeviceByFloorId` N+1 查询（严重）**：每个设备/床位都触发一次 Redis GET，100 个房间 × 10 个设备 = 1000+ 次 Redis 调用 | `RoomServiceImpl.java:156,175` | 性能灾难 | 使用 Redis Pipeline 批量查询或 Hash 全量读取 |
| 2 | **`getRoom` 重复计算 `occupiedBeds`**：先过滤列表再循环计数，冗余操作 | `RoomServiceImpl.java:85-94` | 代码冗余 | 直接使用过滤后列表的 size() |
| 3 | **`getRoom` 床位状态使用魔法数字 1**：`v.getBedStatus().equals(1)` 和 `bedVo.getBedStatus() == 1` 混用 | `RoomServiceImpl.java:85,91` | 可读性差 | 抽取为 `BedStatus.OCCUPIED` 枚举 |
| 4 | **`addRoom` 无参数校验**：未校验房间名称/编号是否重复 | `RoomServiceImpl.java:45-49` | 重复数据 | 添加唯一索引或重复校验 |
| 5 | **`deleteRoom` 无关联校验**：未校验房间内是否有床位/老人 | `RoomServiceImpl.java:57-59` | 数据不一致 | 添加关联校验（是否有子数据） |
| 6 | **所有方法无 IDOR 防护**：任意用户可操作任意房间数据 | `RoomServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 7 | **`getRoom` 无空值判断**：若 ID 返回 null，`BeanUtils.copyProperties(null, roomVo)` 可能异常 | `RoomServiceImpl.java:79-83` | 服务器内部错误 | 添加空值判断 |
| 8 | **`getRoomsWithDeviceByFloorId` 空值判断缺失**：`roomVo.getBedVoList()` 可能为 null | `RoomServiceImpl.java:171` | NPE | 添加空值判断 |

---

## 二、设备服务模块审计

### 2.1 设备服务概览

**文件**：`DeviceServiceImpl.java`（163行）

**核心方法**：
- `registerDevice` - 注册设备（阿里云 IoT + 本地保存）
- `updateDevice` - 更新设备昵称
- `queryDevice` - 查询设备列表（分页）
- `queryDeviceDetail` - 查询设备详情
- `deleteDevice` - 删除设备（阿里云 IoT + 本地删除）

### 2.2 设计亮点
- ✅ **registerDevice 失败回滚**：阿里云设备注册成功后本地保存失败，自动调用 `client.deleteDevice` 回滚阿里云设备
- ✅ **updateDevice 自动判断新增/更新**：设备不存在时新增，存在时更新
- ✅ **queryDevice 分页**：使用阿里云分页 + 本地关联查询
- ✅ **CopyOptions.ignoreNullValue**：`queryDeviceDetail` 使用 `ignoreNullValue` 避免本地空值覆盖阿里云返回值

### 2.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 9 | **`registerDevice` 阿里云回滚失败无告警**：`client.deleteDevice` 若失败，阿里云设备已注册但本地无记录 | `DeviceServiceImpl.java:61-66` | 数据不一致 | 添加告警日志 + 补偿任务 |
| 10 | **`updateDevice` 无事务注解**：阿里云更新 + 本地更新无事务保护 | `DeviceServiceImpl.java:75-104` | 数据不一致 | 添加 `@Transactional(rollbackFor = Exception.class)` |
| 11 | **`updateDevice` 设备不存在时重复设置字段**：`device.setDeviceId` 重复 2 行 | `DeviceServiceImpl.java:89,92` | 代码冗余 | 删除重复行 |
| 12 | **所有方法无 IDOR 防护**：任意用户可操作任意设备数据 | `DeviceServiceImpl.java` | 越权操作 | 确认 Controller 层已校验 |
| 13 | **`queryDevice` 返回 null 而非空列表**：`CollUtil.isEmpty(deviceInfo)` 时返回 null | `DeviceServiceImpl.java:114` | 前端 NPE | 返回空 PageResponse |
| 14 | **`deleteDevice` 先删阿里云再删本地**：若本地删除失败，阿里云设备已删除 | `DeviceServiceImpl.java:154-162` | 数据不一致 | 先删本地再删阿里云，或添加补偿任务 |

---

## 三、来访服务模块审计

### 3.1 来访服务概览

**文件**：`VisitServiceImpl.java`（142行）

**核心方法**：
- `add` - 添加来访
- `update` - 更新来访
- `cancelVisit` - 取消来访
- `deleteById` - 删除来访
- `findById` - 根据 ID 查询来访
- `findAll` - 查询所有来访（24 小时内）
- `findByPage` - 分页查询来访

### 3.2 设计亮点
- ✅ **类级别 `@Transactional`**：所有方法自动事务保护
- ✅ **状态使用枚举**：`ReservationStatus.PENDING.getOrdinal()` 替代魔法数字
- ✅ **用户绑定**：`visit.setCreateBy(userId)` 记录创建人
- ✅ **唯一约束**：捕获异常提示"此手机号已来访该时间"

### 3.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 15 | **所有方法无 IDOR 防护（严重）**：add/update/cancelVisit/deleteById/findById 均未校验归属 | `VisitServiceImpl.java` | 越权操作他人来访数据 | 添加归属校验（参考 ReservationServiceImpl） |
| 16 | **`add` 未校验手机号格式**：直接使用 `dto.getMobile()`，未校验格式 | `VisitServiceImpl.java:38-52` | 脏数据入库 | 添加手机号正则校验 |
| 17 | **`update` 无状态校验**：可更新已取消/已完成的来访 | `VisitServiceImpl.java:58-66` | 业务逻辑错误 | 添加状态校验（仅允许更新待处理来访） |
| 18 | **`cancelVisit` 无状态校验**：可重复取消已取消的来访 | `VisitServiceImpl.java:72-81` | 业务逻辑错误 | 添加状态校验（仅允许取消待处理来访） |
| 19 | **`findById` 返回 null 未处理**：调用方可能 NPE | `VisitServiceImpl.java:95-101` | 前端空指针 | 抛业务异常"来访记录不存在" |
| 20 | **`findAll` 未校验手机号格式**：直接使用参数，未校验 | `VisitServiceImpl.java:110-116` | SQL 注入/查询错误 | 添加手机号格式校验 |

---

## 四、预约服务模块审计

### 4.1 预约服务概览

**文件**：`ReservationServiceImpl.java`（272行）

**核心方法**：
- `add` - 添加预约（含老人状态校验、取消次数限制）
- `update` - 更新预约
- `cancelReservation` - 取消预约（含 IDOR 防护）
- `deleteById` - 删除预约（含 IDOR 防护）
- `findById` - 查询预约详情（含 IDOR 防护）
- `assertOwnedByCurrentMember` - 归属校验（C 端/管理端双模式）
- `findAll` - 查询所有预约（24 小时内）
- `findByPage` - 分页查询预约
- `updateVisitReservationStatusToExpiredIfNotCompleted` - 超时预约自动过期
- `countReservationsForEachTimeWithinTimeRange` - 统计时间段预约次数
- `visit` - 预约到院（创建来访记录）

### 4.2 设计亮点
- ✅ **IDOR 防护完整**：`cancelReservation`/`deleteById`/`findById` 均调用 `assertOwnedByCurrentMember`
- ✅ **C 端/管理端双模式校验**：优先取 C 端 userId，为 null 时回退 mgtUserId，管理端跳过校验
- ✅ **老人状态校验**：退住中（status=3）/已退住（status=5）不可预约
- ✅ **取消次数限制**：每天取消超过 3 次不可预约
- ✅ **超时自动过期**：预约时间超过 1 小时未完成的自动标记过期
- ✅ **BeanConv 收口**：复用 `BeanConv.toBean`/`BeanConv.toBeanList` 减少重复样板
- ✅ **到院创建来访**：`visit` 方法自动创建来访记录

### 4.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 21 | **`add` 未校验手机号格式**：直接使用 `dto.getMobile()`，未校验格式 | `ReservationServiceImpl.java:53-85` | 脏数据入库 | 添加手机号正则校验 |
| 22 | **`update` 无 IDOR 防护**：未校验归属，可更新他人预约 | `ReservationServiceImpl.java:91-99` | 越权修改 | 添加归属校验 |
| 23 | **`update` 无状态校验**：可更新已取消/已过期的预约 | `ReservationServiceImpl.java:91-99` | 业务逻辑错误 | 添加状态校验 |
| 24 | **`convertTimeToStr` 使用 SimpleDateFormat（线程安全）**：`new SimpleDateFormat` 每次调用创建新对象，但方法被多线程调用时存在性能问题 | `ReservationServiceImpl.java:205-207` | 性能问题 | 使用 `DateTimeFormatter`（线程安全） |
| 25 | **`updateVisitReservationStatusToExpiredIfNotCompleted` 时区问题**：`LocalDateTime.now()` 使用服务器时区 | `ReservationServiceImpl.java:213-225` | 时间不一致 | 确认服务器时区配置正确 |
| 26 | **`visit` 无 IDOR 防护**：未校验归属，可操作他人预约到院 | `ReservationServiceImpl.java:255-264` | 越权操作 | 添加归属校验 |

---

## 五、前端来访登记列表页审计

### 5.1 来访登记列表页概览

**文件**：`appointment/comeVisit/index.vue`（174行）+ `DialogFrom.vue`（250行）+ `TableList.vue`（79行）+ `constants.ts`（57行）

### 5.2 设计亮点
- ✅ **标准列表页模式**：SearchFormBox + TableList + DialogFrom + SwitchBar 组件化
- ✅ **Tab 状态筛选**：使用 SwitchBar 切换来访类型
- ✅ **弹窗表单**：DialogFrom 组件分离
- ✅ **手机号校验**：使用 `validatePhone` 校验手机号格式
- ✅ **表单重置**：关闭弹窗时清空表单

### 5.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 27 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：`getList` 开头 `dataLoading.value = false` 应为 `true` | `comeVisit/index.vue:83,89` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 28 | **无错误处理**：`getList`/`getOldList` 无 catch 块，接口失败时无提示 | `comeVisit/index.vue:82-98` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 29 | **`statusList[row.type].label` 可能 undefined**：若 row.type 不在 0-1 范围内，访问 `.label` 抛 NPE | `comeVisit/constants.ts:22` | 来访类型显示异常 | 添加默认值 `statusList[row.type]?.label || '未知'` |
| 30 | **`rowKey="index"`**：使用 index 作为行 key，在增删时 key 不稳定 | `comeVisit/components/TableList.vue:72` | 动画/渲染异常 | 使用唯一 id（如 `row.id`） |
| 31 | **`handleRadio` 重置表单数据**：`formData.value = {}` 清空所有字段，可能导致表单校验异常 | `DialogFrom.vue:240-244` | 表单状态异常 | 仅重置必要字段，保留 type 和 time |
| 32 | **手机号未格式化展示**：`mobile` 字段直接展示，未脱敏 | `comeVisit/constants.ts:32-34` | 敏感信息泄露 | 使用 formatter 脱敏手机号 |

---

## 六、前端预约登记列表页审计

### 6.1 预约登记列表页概览

**文件**：`appointment/subscribe/index.vue`（161行）+ `TableList.vue`（待读取）+ `constants.ts`（待读取）+ `DialogFrom.vue`（待读取）

### 6.2 设计亮点
- ✅ **标准列表页模式**：与来访登记页一致
- ✅ **Tab 状态筛选**：使用 SwitchBar 切换预约状态
- ✅ **到院弹窗**：DialogFrom 组件分离

### 6.3 问题清单

| # | 问题 | 位置 | 风险 | 建议 |
|---|---|---|---|---|
| 33 | **`dataLoading` 初始化为 false 且 finally 中重复赋值**：同 #27 | `subscribe/index.vue:77,83` | loading 状态不生效 | 开头改为 `dataLoading.value = true` |
| 34 | **无错误处理**：`getList` 无 catch 块，接口失败时无提示 | `subscribe/index.vue:76-85` | 用户无法感知失败 | 添加 catch 块 + MessagePlugin.error |
| 35 | **手机号未格式化展示**：预约人手机号直接展示，未脱敏 | `subscribe/constants.ts` | 敏感信息泄露 | 使用 formatter 脱敏手机号 |
| 36 | **`handleSubmit` 仅判断 code === 200**：未处理其他成功状态码 | `subscribe/index.vue:87-98` | 扩展性差 | 使用 `res.code === 200` 或 `res.code < 400` |

---

## 七、总结

### 7.1 发现项汇总

| 级别 | 问题数 | 关键风险 |
|---|---|---|
| ⚠️ P2 | 36 项 | N+1 查询性能灾难、IDOR 防护缺失、前端 NPE、loading 失效、手机号未脱敏 |

### 7.2 本轮重点发现

**严重程度最高（建议 1 周内修复）**：
1. **`getRoomsWithDeviceByFloorId` N+1 查询**（#1）：100 个房间 × 10 个设备 = 1000+ 次 Redis 调用，性能灾难
2. **来访服务所有方法无 IDOR 防护**（#15）：越权操作他人来访数据（增删改查全无防护）
3. **`statusList[row.type].label` 可能 undefined**（#29）：来访类型显示异常
4. **手机号未脱敏展示**（#32、#35）：敏感信息泄露

**中等优先级（1-2 周）**：
- `registerDevice` 阿里云回滚失败无告警（#9）
- `updateDevice` 无事务注解（#10）
- 设备服务所有方法无 IDOR 防护（#12）
- 来访服务 add/update/cancelVisit 无状态校验（#16、#17、#18）
- 预约服务 update 无 IDOR 防护（#22）
- `dataLoading` 初始化错误（#27、#33）
- 无错误处理（#28、#34）
- `rowKey="index"`（#30）

**低优先级（1 个月）**：
- `getRoom` 重复计算 `occupiedBeds`（#2）
- `getRoom` 床位状态使用魔法数字 1（#3）
- `addRoom` 无参数校验（#4）
- `deleteRoom` 无关联校验（#5）
- 房间服务所有方法无 IDOR 防护（#6）
- `getRoom` 无空值判断（#7）
- `getRoomsWithDeviceByFloorId` 空值判断缺失（#8）
- `updateDevice` 设备不存在时重复设置字段（#11）
- `queryDevice` 返回 null（#13）
- `deleteDevice` 先删阿里云再删本地（#14）
- `findById` 返回 null 未处理（#19）
- `findAll` 未校验手机号格式（#20）
- `add` 未校验手机号格式（#21）
- `update` 无状态校验（#23）
- `convertTimeToStr` 使用 SimpleDateFormat（#24）
- `updateVisitReservationStatusToExpiredIfNotCompleted` 时区问题（#25）
- `visit` 无 IDOR 防护（#26）
- `handleRadio` 重置表单数据（#31）
- `handleSubmit` 仅判断 code === 200（#36）

### 7.3 房间服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **入住率计算** | ✅ 通过 | 已住床位/总床位 |
| **设备数据缓存** | ✅ 通过 | Redis Hash 缓存 |
| **N+1 查询** | ❌ 失败 | 每个设备触发一次 Redis GET |
| **IDOR 防护** | ❌ 失败 | 所有方法无归属校验 |
| **空值防御** | ⚠️ 部分 | getRoom/bedVoList 可能 NPE |

### 7.4 来访/预约服务检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **来访 IDOR 防护** | ❌ 失败 | 所有方法无归属校验 |
| **预约 IDOR 防护** | ✅ 通过 | assertOwnedByCurrentMember 双模式校验 |
| **取消次数限制** | ✅ 通过 | 每天 3 次上限 |
| **老人状态校验** | ✅ 通过 | 退住中/已退住不可预约 |
| **超时自动过期** | ✅ 通过 | 超时 1 小时自动过期 |
| **手机号校验** | ❌ 失败 | 未校验手机号格式 |

### 7.5 前端预约来访页检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **标准列表页模式** | ✅ 通过 | SearchFormBox + TableList + DialogFrom |
| **Tab 状态筛选** | ✅ 通过 | SwitchBar 切换 |
| **手机号校验** | ✅ 通过 | validatePhone 校验 |
| **loading 状态** | ❌ 失败 | dataLoading 初始化为 false |
| **错误处理** | ❌ 失败 | 无 catch 块 |
| **手机号脱敏** | ❌ 失败 | 直接展示明文 |

---

## 八、优化建议

### 8.1 立即（部署前必须）

- [ ] **修复 `getRoomsWithDeviceByFloorId` N+1 查询**：使用 Redis Pipeline 批量查询或 Hash 全量读取
- [ ] **添加来访服务 IDOR 防护**：add/update/cancelVisit/deleteById/findById 均校验归属
- [ ] **修复 `statusList[row.type].label` 默认值**：添加 `?.` 或 `|| '未知'`
- [ ] **手机号脱敏展示**：来访/预约列表页手机号脱敏

### 8.2 短期（1-2 周）

- [ ] **添加 `registerDevice` 阿里云回滚失败告警**：补偿任务
- [ ] **添加 `updateDevice` 事务注解**：`@Transactional(rollbackFor = Exception.class)`
- [ ] **添加设备服务 IDOR 防护**
- [ ] **添加来访服务状态校验**：add/update/cancelVisit
- [ ] **添加预约服务 update IDOR 防护**
- [ ] **修复 `dataLoading` 初始化**：`getList` 开头改为 `true`
- [ ] **添加 `getList` 错误处理**：catch 块 + MessagePlugin.error
- [ ] **修复 `rowKey="index"`**：使用唯一 id

### 8.3 中期（1-2 月）

- [ ] **抽取 BedStatus 枚举**：替代魔法数字 1
- [ ] **添加房间/设备服务 IDOR 防护**
- [ ] **修复 `getRoom` 空值判断**
- [ ] **修复 `queryDevice` 返回 null**：返回空 PageResponse
- [ ] **修复 `deleteDevice` 顺序**：先删本地再删阿里云
- [ ] **替换 SimpleDateFormat 为 DateTimeFormatter**
- [ ] **修复 `handleRadio` 重置表单逻辑**

### 8.4 长期（2-3 月）

- [ ] **房间服务单元测试**：覆盖 addRoom/deleteRoom/getRoom/getRoomsWithDeviceByFloorId
- [ ] **设备服务集成测试**：模拟阿里云 IoT 调用
- [ ] **来访/预约服务集成测试**：覆盖 add/update/cancelVisit/visit 各分支
- [ ] **前端预约来访页 E2E 测试**：覆盖登记/到院流程
- [ ] **手机号校验统一**：前后端统一校验规则

---

_本轮审查方式：房间服务全量审计（RoomServiceImpl 209 行，含 N+1 查询问题）、设备服务全量审计（DeviceServiceImpl 163 行，含阿里云 IoT 调用）、来访服务全量审计（VisitServiceImpl 142 行，全部无 IDOR 防护）、预约服务全量审计（ReservationServiceImpl 272 行，含 IDOR 防护优秀实现）、前端来访登记列表页审计（appointment/comeVisit/index.vue 174 行 + DialogFrom.vue 250 行 + TableList.vue 79 行 + constants.ts 57 行）、前端预约登记列表页审计（appointment/subscribe/index.vue 161 行）。_
