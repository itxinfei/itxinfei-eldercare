# 第四十三轮审查结果（护理等级与房间床位管理系统深度审计）

> 本轮重点：护理等级评估体系、护理计划与项目管理、护理任务生成机制、楼层-房间-床位三级管理体系、床位状态同步机制、设备数据缓存查询。

---

## 一、护理等级评估体系审计

### 1.1 护理等级枚举

**文件**：`CareGrade.java`

**评估体系**：

| 等级 | 名称 | 评估总分范围 | 说明 |
|---|---|---|---|
| ABLE | 能力完好 | 0-10 | 无需护理 |
| MILD | 轻度失能 | 11-20 | 轻度护理 |
| MODERATE | 中度失能 | 21-30 | 中度护理 |
| MODERATE_SEVERE | 中重度失能 | 31-40 | 中重度护理 |
| SEVERE | 重度失能 | 41-50 | 重度护理 |

**关键代码**：

```java
// 根据评估总分解析护理等级（边界截断）
public static CareGrade ofTotal(int totalScore) {
    int score = Math.max(0, Math.min(50, totalScore));
    return Arrays.stream(values())
            .filter(g -> score >= g.minScore && score <= g.maxScore)
            .findFirst()
            .orElse(SEVERE);
}

// 根据等级名称解析护理等级
public static CareGrade ofName(String gradeName) {
    if (gradeName == null || gradeName.trim().isEmpty()) {
        return null;
    }
    return Arrays.stream(values())
            .filter(g -> g.name.equals(gradeName.trim()))
            .findFirst()
            .orElse(null);
}
```

**设计亮点**：
- ✅ 评估分数边界截断（0-50），防止越界
- ✅ 支持总分反算和名称解析两种方式
- ✅ 与前端评估量表（50分制，10个维度）保持一致

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **评估分数范围硬编码** | 评估规则变更需修改代码 | 改为配置化 |
| 2 | **等级名称与数据库种子数据耦合** | 名称不一致导致匹配失败 | 统一命名规范 |

### 1.2 护理等级实体

**文件**：`NursingLevel.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| name | String | 等级名称（能力完好/轻度失能/中度失能/中重度失能/重度失能） |
| planName | String | 护理计划名称 |
| planId | Long | 护理计划ID |
| fee | BigDecimal | 护理费用 |
| status | Integer | 状态（0禁用/1启用） |
| description | String | 等级说明 |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **护理费用存储在等级表** | 费用变更需修改等级记录 | 改为关联费用表 |
| 2 | **护理计划ID外键无约束** | 计划删除后等级记录悬空 | 添加外键约束或逻辑删除 |

---

## 二、护理计划与项目管理审计

### 2.1 护理计划实体

**文件**：`NursingPlan.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| sortNo | Integer | 排序号 |
| planName | String | 计划名称 |
| status | Integer | 状态（0禁用/1启用） |
| projectPlans | List<NursingProjectPlanVo> | 护理项目计划列表 |
| lid | Long | 护理等级ID |

### 2.2 护理项目实体

**文件**：`NursingProject.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| name | String | 项目名称（如：测量血压、协助进食） |
| orderNo | Integer | 排序号 |
| unit | String | 单位（次/日/周） |
| price | BigDecimal | 价格 |
| image | String | 图片 |
| nursingRequirement | String | 护理要求 |
| status | Integer | 状态（0禁用/1启用） |

### 2.3 护理项目计划实体

**文件**：`NursingProjectPlan.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| planId | Long | 计划ID |
| projectId | Long | 项目ID |
| executeTime | String | 计划执行时间（格式：HH:mm） |
| executeCycle | Integer | 执行周期（0日/1周/2月） |
| executeFrequency | Integer | 执行频次（每天几次/每周几次） |

### 2.4 护理任务实体

**文件**：`NursingTask.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| nursingId | Long | 护理员ID |
| projectId | Long | 项目ID |
| elderId | Long | 老人ID |
| bedNumber | String | 床位编号 |
| taskType | Byte | 任务类型（1订单任务/2月度任务） |
| estimatedServerTime | LocalDateTime | 预计服务时间 |
| mark | String | 执行记录 |
| cancelReason | String | 取消原因 |
| status | Integer | 状态（1待执行/2已执行/3已关闭） |
| relNo | String | 关联单据编号 |
| taskImage | String | 执行图片 |
| projectName | String | 护理项目名称 |
| elderName | String | 老人姓名 |
| age | String | 年龄 |
| image | String | 头像 |
| sex | String | 性别 |
| nursingName | List<String> | 护理员姓名列表 |
| lName | String | 护理等级名称 |

### 2.5 护理任务生成机制

**文件**：`NursingTaskServiceImpl.java:221-300`

**业务逻辑**：

```
护理任务生成
    ↓
查询老人入住配置
    ↓
入住配置不存在？→ 告警并跳过
    ↓ 存在
查询护理等级
    ↓
护理等级不存在？→ 告警并跳过
    ↓ 存在
护理等级关联的 planId 为空？→ 告警并跳过
    ↓ 不为空
查询护理计划
    ↓
护理计划为空或项目计划为空？→ 告警并跳过
    ↓ 不为空
查询当月账单
    ↓
账单不存在？→ 告警并跳过
    ↓ 存在
遍历护理项目，生成护理任务
    ↓
批量插入护理任务
```

**关键代码**：

```java
// 护理项目执行频次非法时跳过
if (executeFrequency == null || executeFrequency <= 0) {
    log.warn("护理项目执行频次非法，已跳过, projectId={}, executeFrequency={}", v.getProjectId(), executeFrequency);
    continue;
}

// 护理项目执行时间格式非法时跳过
if (StringUtils.isEmpty(executeTime) || executeTime.length() < 5) {
    log.warn("护理项目执行时间格式非法，已跳过, projectId={}, executeTime={}", v.getProjectId(), executeTime);
    continue;
}

// 护理项目执行周期为空时跳过
if (v.getExecuteCycle() == null) {
    log.warn("护理项目执行周期为空，已跳过, projectId={}", v.getProjectId());
    continue;
}

// 修正当月最后一天的计算（避免跨月混用年份/月份/天数）
LocalDate startDate = startTime.toLocalDate();
LocalDateTime monthEndTime = LocalDateTime.of(
        startDate.withDayOfMonth(startDate.lengthOfMonth()), LocalTime.of(23, 59));
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **护理任务生成依赖多个前置条件** | 任一条件不满足则整月任务缺失 | 前置条件缺失时告警并人工跟进 |
| 2 | **护理任务无幂等性保障** | 重复执行生成重复任务 | 添加唯一索引或幂等校验 |
| 3 | **执行时间格式解析无校验** | 格式错误导致任务时间错误 | 添加正则校验 |
| 4 | **护理任务批量生成无事务** | 部分成功部分失败导致数据不一致 | 添加事务注解 |

---

## 三、楼层-房间-床位管理审计

### 3.1 楼层实体

**文件**：`Floor.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| name | String | 楼层名称（如：1层、2层） |
| code | Integer | 楼层编号 |

### 3.2 房间实体

**文件**：`Room.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| code | String | 房间编号（如：101、102） |
| sort | Integer | 排序号 |
| typeName | String | 房间类型名称（如：单人间、双人间） |
| floorId | Long | 楼层ID |

### 3.3 床位实体

**文件**：`Bed.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| bedNumber | String | 床位编号（如：101-1、101-2） |
| bedStatus | Integer | 床位状态（0空闲/1已入住/2待入住） |
| roomId | Long | 房间ID |
| sort | Integer | 排序号 |

### 3.4 三级管理体系

```
Floor（楼层）
  └── 1:N Room（房间）
          └── 1:N Bed（床位）
                  └── 1:1 Elder（老人）
```

### 3.5 床位状态同步机制

**床位状态定义**：

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 0 | 空闲 | 可分配 |
| 1 | 已入住 | 已入住老人 |
| 2 | 待入住 | 已分配待入住 |

**床位状态流转**：

```
入住申请 → 入住配置（床位状态 0→2） → 合同签约（床位状态 2→1）
退住清算 → 释放床位（床位状态 1→0）
关闭入住申请 → 释放床位（床位状态 2→0）
```

**床位状态同步点**：

| 操作 | 入住配置床位 | 老人床位 | 床位表状态 | 一致性 |
|---|---|---|---|---|
| 入住配置 | bedNo=A | bedNo=A | 2（待入住） | ✅ 一致 |
| 合同签约 | bedNo=A | bedNo=A | 1（已入住） | ✅ 一致 |
| 退住清算 | bedNo=A | bedNo=null | 0（空闲） | ✅ 一致 |
| 撤回入住配置 | bedNo=A | bedNo=null | 0（空闲） | ✅ 一致 |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **床位状态更新无事务保护** | 床位状态与入住配置不一致 | 添加事务注解 |
| 2 | **床位释放无状态校验** | 已占用床位可被重复释放 | 添加状态校验 |
| 3 | **床位编号无唯一索引** | 重复编号导致数据混乱 | 添加唯一索引 |

### 3.6 房间服务

**文件**：`RoomServiceImpl.java`

**核心方法**：

```java
// 获取房间信息（包含床位列表和入住率）
@Override
public RoomVo getRoom(Long id) {
    Room room = roomMapper.selectById(id);
    RoomVo roomVo = new RoomVo();
    BeanUtils.copyProperties(room, roomVo);
    
    // 查询床位列表
    List<BedVo> bedsByRoomId = bedService.getBedsByRoomId(id);
    List<BedVo> bedVos = bedsByRoomId.stream()
            .filter(v -> v.getBedStatus().equals(1))
            .collect(Collectors.toList());
    roomVo.setBedVoList(bedVos);
    
    // 计算入住率
    int totalBeds = bedsByRoomId.size();
    int occupiedBeds = 0;
    for (BedVo bedVo : bedsByRoomId) {
        if (ObjectUtil.isNotEmpty(bedVo) && bedVo.getBedStatus() == 1) {
            occupiedBeds++;
        }
    }
    if (occupiedBeds != 0 && totalBeds != 0) {
        double occupancyRate = (double) occupiedBeds / totalBeds;
        roomVo.setOccupancyRate(occupancyRate);
    } else {
        roomVo.setOccupancyRate(0d);
    }
    
    roomVo.setTotalBeds(totalBeds);
    roomVo.setOccupiedBeds(occupiedBeds);
    return roomVo;
}

// 获取房间及设备数据（Redis 缓存）
@Override
public List<RoomVo> getRoomsWithDeviceByFloorId(Long floorId) {
    List<RoomVo> roomVos = roomMapper.selectByFloorIdWithDevice(floorId);
    return roomVos.stream().map(roomVo -> {
        // 获取房间设备数据
        List<DeviceVo> devices = roomVo.getDeviceVos();
        if (CollUtil.isNotEmpty(devices)) {
            devices.forEach(deviceVo -> {
                // 根据设备ID查询缓存（使用常量避免硬编码）
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                        .get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
                if (StringUtils.isEmpty(deviceLastDataJson)) {
                    return;
                }
                List<DeviceDataVo> list = JSONUtil.toList(deviceLastDataJson, DeviceDataVo.class);
                deviceVo.setDeviceDataVos(list);
                deviceVo.getDeviceDataVos().forEach(deviceDataVo -> {
                    if (deviceDataVo.getStatus() > 0) {
                        roomVo.setStatus(2);
                    }
                });
            });
        }
        
        // 获取床位设备数据
        roomVo.getBedVoList().forEach(bedVo -> {
            List<DeviceVo> deviceVos = bedVo.getDeviceVos();
            deviceVos.forEach(deviceVo -> {
                String deviceLastDataJson = (String) redisTemplate.opsForHash()
                        .get(Constants.DEVICE_LASTDATA_CACHE_KEY, deviceVo.getDeviceId());
                if (StringUtils.isEmpty(deviceLastDataJson)) {
                    return;
                }
                List<DeviceDataVo> list = JSONUtil.toList(deviceLastDataJson, DeviceDataVo.class);
                deviceVo.setDeviceDataVos(list);
                deviceVo.getDeviceDataVos().forEach(deviceDataVo -> {
                    if (deviceDataVo.getStatus() > 0) {
                        bedVo.setStatus(2);
                        roomVo.setStatus(2);
                    }
                });
            });
        });
        return roomVo;
    }).collect(Collectors.toList());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **房间删除无关联校验** | 删除有床位的房间导致数据悬空 | 添加关联校验 |
| 2 | **房间更新无关联校验** | 更新楼层ID导致数据不一致 | 添加关联校验 |
| 3 | **设备数据缓存查询无降级** | 缓存失效导致查询失败 | 添加数据库降级查询 |

---

## 四、护理任务状态机审计

### 4.1 状态定义

| 状态码 | 状态名 | 说明 |
|---|---|---|
| 1 | PENDING | 待执行 |
| 2 | DONE | 已执行 |
| 3 | CANCELLED | 已取消 |

### 4.2 状态流转

```
待执行 → 已执行（执行任务）
待执行 → 已取消（取消任务）
```

### 4.3 状态机校验（已修复）

**文件**：`NursingTaskServiceImpl.java:119-190`

```java
// 取消任务：仅待执行状态可取消
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许取消, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法取消");
}

// 改期任务：仅待执行状态可改期
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许改期, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法改期");
}

// 执行任务：仅待执行状态可执行
if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
    log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
    throw new BaseException("该任务已执行或已取消，无法重复执行");
}
```

**设计亮点**：
- ✅ 状态机校验完善，防止重复执行、取消已完成任务
- ✅ 魔法值抽取为常量，便于维护

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 护理任务生成依赖多个前置条件，任一缺失则整月任务缺失 | `NursingTaskServiceImpl.java:221` | 护理任务缺失 |
| ⚠️ P2 | 护理任务无幂等性保障，重复执行生成重复任务 | `NursingTaskServiceImpl.java` | 任务重复 |
| ⚠️ P2 | 护理项目执行时间格式解析无校验 | `NursingTaskServiceImpl.java:287` | 任务时间错误 |
| ⚠️ P2 | 护理任务批量生成无事务 | `NursingTaskServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 床位状态更新无事务保护 | `BedServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 床位释放无状态校验 | `BedServiceImpl.java` | 重复释放 |
| ⚠️ P2 | 床位编号无唯一索引 | `Bed.java` | 数据混乱 |
| ⚠️ P2 | 房间删除无关联校验 | `RoomServiceImpl.java:57` | 数据悬空 |
| ⚠️ P2 | 设备数据缓存查询无降级 | `RoomServiceImpl.java:156` | 查询失败 |
| ⚠️ P2 | 护理费用存储在等级表 | `NursingLevel.java` | 费用变更困难 |
| — | 护理等级评估分数边界截断 | `CareGrade.java:73` | ✅ 安全 |
| ✅ 通过 | 护理任务状态机校验完善 | `NursingTaskServiceImpl.java:119-190` | ✅ 状态机安全 |
| ✅ 通过 | 当月最后一天计算修正（避免跨月混用） | `NursingTaskServiceImpl.java:295-297` | ✅ 计算正确 |
| ✅ 通过 | 设备缓存 key 使用常量 | `RoomServiceImpl.java:156` | ✅ 维护性提升 |

### 5.2 护理等级与房间床位检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **护理等级评估** | ✅ 通过 | 50分制，边界截断，支持总分反算和名称解析 |
| **护理计划管理** | ✅ 通过 | 表结构完整，关联护理等级和项目 |
| **护理任务生成** | ⚠️ 部分 | 前置条件缺失时整月任务缺失 |
| **护理任务状态机** | ✅ 通过 | 状态机校验完善 |
| **楼层管理** | ✅ 通过 | 表结构完整 |
| **房间管理** | ⚠️ 部分 | 删除无关联校验 |
| **床位管理** | ⚠️ 部分 | 状态更新无事务保护 |
| **设备数据查询** | ⚠️ 部分 | 缓存查询无降级 |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **护理任务批量生成添加事务**：确保数据一致性
- [ ] **床位状态更新添加事务保护**：确保床位状态与入住配置一致
- [ ] **床位释放添加状态校验**：防止重复释放

### 6.2 短期（1-2 周）

- [ ] **护理任务生成添加幂等性保障**：添加唯一索引或幂等校验
- [ ] **护理项目执行时间格式添加正则校验**：防止格式错误
- [ ] **床位编号添加唯一索引**：防止重复编号
- [ ] **房间删除添加关联校验**：防止数据悬空

### 6.3 中期（1-2 月）

- [ ] **护理任务前置条件缺失告警**：护理等级未配置计划时告警
- [ ] **设备数据缓存查询添加数据库降级**：缓存失效时查询数据库
- [ ] **护理费用改为关联费用表**：便于费用变更管理
- [ ] **评估规则改为配置化**：评估分数范围可配置

### 6.4 长期（2-3 月）

- [ ] **引入护理任务智能排班**：根据护理员工作量和老人需求自动排班
- [ ] **引入房间平面图管理**：可视化房间和床位布局
- [ ] **引入设备数据实时监控**：实时监控设备状态和老人健康数据

---

## 七、附录：核心业务实体关系

### 7.1 护理等级-计划-项目-任务关系

```
NursingLevel（护理等级）
  └── 1:1 NursingPlan（护理计划）
          └── 1:N NursingProjectPlan（护理项目计划）
                  └── 1:1 NursingProject（护理项目）
                          └── 1:N NursingTask（护理任务）
                                  └── 1:1 Elder（老人）
```

### 7.2 楼层-房间-床位-老人关系

```
Floor（楼层）
  └── 1:N Room（房间）
          └── 1:N Bed（床位）
                  └── 1:1 Elder（老人）
                          └── 1:1 CheckInConfig（入住配置）
```

### 7.3 护理任务生成流程

```
入住配置（CheckInConfig）
    ↓ nursingLevelId
护理等级（NursingLevel）
    ↓ planId
护理计划（NursingPlan）
    ↓ projectPlans
护理项目计划（NursingProjectPlan）
    ↓ projectId
护理项目（NursingProject）
    ↓ 生成
护理任务（NursingTask）
```

---

_本轮审查方式：护理等级评估体系审计（50分制、边界截断、名称解析）+ 护理计划与项目管理审计（计划-项目-任务三级结构）+ 护理任务生成机制审计（前置条件校验、幂等性、事务保护）+ 楼层-房间-床位管理审计（三级管理体系、状态同步机制）+ 护理任务状态机审计（状态流转、状态校验）+ 设备数据缓存查询审计（Redis缓存、常量管理、降级策略）。_
