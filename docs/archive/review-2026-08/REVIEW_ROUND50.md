# 第五十轮审查结果（护理服务模块深度审计 - 护理任务/护理等级/护理项目/护理计划）

> 本轮重点：护理任务状态机与生命周期管理、月度护理任务生成算法（按日/周/月频次）、护理等级管理、护理项目管理、护理计划管理、评估定级联动集成。

---

## 一、护理任务服务模块审计

### 1.1 护理任务服务概览

**文件**：`NursingTaskServiceImpl.java`（434行）

**核心依赖**：
- `NursingTaskMapper` - 护理任务数据访问
- `CheckInConfigService` - 入住配置服务
- `NursingLevelService` - 护理等级服务
- `NursingPlanService` - 护理计划服务
- `NursingElderMapper` - 护理老人关联Mapper
- `UserMapper` - 用户Mapper
- `BillMapper` - 账单Mapper

**护理任务状态机**：

```
待执行(PENDING=1)
    ↓ executeTask
已执行(DONE=2)
    ↓ cancelTask / rescheduleTask
已取消(CANCELLED=3)
```

**状态流转规则**：
- 待执行 → 已执行（executeTask）
- 待执行 → 已取消（cancelTask）
- 待执行 → 改期（rescheduleTask）
- 已执行 → 不可再操作
- 已取消 → 不可再操作

### 1.2 任务取消（cancelTask）

**文件**：`NursingTaskServiceImpl.java:119-138`

**业务逻辑**：

```
取消任务
    ↓
查询任务是否存在
    ↓
状态机校验（仅待执行可取消）
    ↓
更新状态为已取消
```

**关键代码**：

```java
@Override
public void cancelTask(Long taskId, String reason) {
    // 修改点1：补状态机校验。原实现无条件把任务改为「已取消」，
    // 已执行完成（status=2）或已取消（status=3）的任务会被再次取消，
    // 造成已完成服务被抹掉、护理记录与账单对不上。
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许取消, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法取消");
    }
    NursingTask nursingTask = new NursingTask();
    nursingTask.setId(taskId);
    nursingTask.setStatus(NURSING_TASK_STATUS_CANCELLED);
    nursingTask.setCancelReason(reason);
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ **状态机校验**：仅待执行任务可取消，防止已完成服务被抹掉
- ✅ **魔法值抽取常量**：`NURSING_TASK_STATUS_PENDING/DONE/CANCELLED`
- ✅ **取消原因记录**：记录取消原因便于审计

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无操作人记录** | 无法审计谁取消了任务 | 记录操作人ID |

### 1.3 任务改期（rescheduleTask）

**文件**：`NursingTaskServiceImpl.java:146-164`

**关键代码**：

```java
@Override
public void rescheduleTask(Long taskId, LocalDateTime newTime) {
    // 修改点：补状态机与参数校验。原实现可对已完成/已取消的任务改期，
    // 也允许把执行时间改到过去，产生「已过期却待执行」的脏任务。
    if (newTime == null) {
        throw new BaseException("请选择新的执行时间");
    }
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许改期, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法改期");
    }
    NursingTask nursingTask = new NursingTask();
    nursingTask.setId(taskId);
    nursingTask.setEstimatedServerTime(newTime);
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ **状态机校验**：仅待执行任务可改期
- ✅ **参数校验**：newTime 不能为空

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无操作人记录** | 无法审计谁改期了任务 | 记录操作人ID |
| 2 | **允许改到过去时间** | 产生「已过期却待执行」的脏任务 | 校验 newTime > now |

### 1.4 任务执行（executeTask）

**文件**：`NursingTaskServiceImpl.java:170-190`

**关键代码**：

```java
@Override
public void executeTask(Long taskId, LocalDateTime newTime, String image, String mark) {
    // 修改点1：补状态机校验，防止已完成任务被重复执行（重复护理记录、重复计件）
    //         以及已取消任务被"复活"为已完成。
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法重复执行");
    }
    NursingTask nursingTask = new NursingTask();
    nursingTask.setId(taskId);
    nursingTask.setStatus(NURSING_TASK_STATUS_DONE);
    nursingTask.setEstimatedServerTime(newTime);
    nursingTask.setTaskImage(image);
    nursingTask.setMark(mark);
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

**设计亮点**：
- ✅ **状态机校验**：仅待执行任务可执行，防止重复执行
- ✅ **执行记录**：记录执行图片和备注

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无操作人记录** | 无法审计谁执行了任务 | 记录操作人ID |

### 1.5 月度护理任务生成（createMonthTask）

**文件**：`NursingTaskServiceImpl.java:221-315`

**业务逻辑**：

```
生成月度护理任务
    ↓
查询入住配置
    ↓ 缺失 → 告警退出
查询护理等级
    ↓ 缺失 → 告警退出
查询护理计划
    ↓ 缺失 → 告警退出
查询当月账单
    ↓ 缺失 → 告警退出
遍历护理项目
    ↓
校验执行频次/时间/周期
    ↓
按周期类型生成任务
    ├─ 日周期：createTaskByDay
    ├─ 周周期：createTaskByWeek
    └─ 月周期：createTaskByMonth
    ↓
批量插入任务
```

**关键代码**：

```java
@Override
@Transactional(rollbackFor = Exception.class)
public void createMonthTask(ElderVo elderVo, LocalDateTime signDate, LocalDateTime startTime) {
    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(elderVo.getId());
    if (ObjectUtil.isEmpty(checkInConfig)) {
        log.warn("未找到入住配置，跳过护理任务生成, elderId={}", elderVo.getId());
        return;
    }
    if (ObjectUtil.isEmpty(startTime)) {
        startTime = checkInConfig.getCostStartTime();
    }
    if (ObjectUtil.isEmpty(startTime)) {
        log.warn("入住配置缺少费用开始时间，跳过护理任务生成, elderId={}", elderVo.getId());
        return;
    }
    NursingLevelVo nursingLevelVo = nursingLevelService.getById(checkInConfig.getNursingLevelId());
    if (ObjectUtil.isEmpty(nursingLevelVo)) {
        log.warn("护理等级不存在，跳过护理任务生成, elderId={}, nursingLevelId={}",
                elderVo.getId(), checkInConfig.getNursingLevelId());
        return;
    }
    if (ObjectUtil.isEmpty(nursingLevelVo.getPlanId())) {
        log.warn("护理等级未关联护理计划(planId为空)，跳过护理任务生成, elderId={}, nursingLevelId={}",
                elderVo.getId(), checkInConfig.getNursingLevelId());
        return;
    }
    NursingPlanVo nursingPlanVo = nursingPlanService.getById(nursingLevelVo.getPlanId());
    if (ObjectUtil.isEmpty(nursingPlanVo) || CollUtil.isEmpty(nursingPlanVo.getProjectPlans())) {
        log.warn("护理计划为空，跳过护理任务生成, elderId={}, planId={}",
                elderVo.getId(), nursingLevelVo.getPlanId());
        return;
    }
    // ...
    Bill bill = billMapper.selectByElderAndMonth(elderVo.getId(), format);
    if (ObjectUtil.isEmpty(bill)) {
        log.warn("未找到当月账单，跳过护理任务生成, elderId={}, billMonth={}", elderVo.getId(), format);
        return;
    }
    // ...
    if (CollUtil.isEmpty(nursingTasks)) {
        return;
    }
    nursingTaskMapper.batchInsert(nursingTasks);
}
```

**日周期任务生成**：

```java
private void createTaskByDay(LocalDateTime firstExecutionTime, long diffDays, List<NursingTask> nursingTasks, Integer executeFrequency, Bill bill, ElderVo elderVo, LocalDateTime signDate, NursingProjectPlanVo v) {
    for (int i = 0; i < diffDays; i++) {
        LocalDateTime executionTime = firstExecutionTime.plusDays(i);
        LocalDateTime dayEndTime = LocalDateTime.of(executionTime.toLocalDate(), LocalTime.of(23, 59));
        // 修改点：修正「日频次」任务的时间间隔计算。
        // 原式 (dayEndTime.plusSeconds(1).getHour() - executionTime.getHour()) / executeFrequency
        // 中 23:59 + 1 秒 = 次日 00:00，getHour() 恒为 0，
        // 于是 diffHour = (0 - 执行小时)/频次 恒为「负数」，
        // 导致同一天内的多次护理任务被排到执行时间之前（越排越早，甚至排到前一天），
        // 日频次护理任务时间全部错乱。
        // 现改为用「当天剩余小时数」均分：从首次执行时间到当日 24:00 之间平均分布。
        long remainHours = Duration.between(executionTime, dayEndTime.plusMinutes(1)).toHours();
        long diffHour = remainHours <= 0 ? 0 : remainHours / executeFrequency;
        for (int x = 0; x < executeFrequency; x++) {
            LocalDateTime seconds = executionTime.plusHours(diffHour * x);
            // ...
        }
    }
}
```

**周周期任务生成**：

```java
private long weekSpanDays(LocalDateTime executionTime, LocalDateTime dayEndTime, Integer executeFrequency) {
    long span = dayEndTime.toLocalDate().toEpochDay() - executionTime.toLocalDate().toEpochDay();
    if (span <= 0 || executeFrequency == null || executeFrequency <= 0) {
        return 0;
    }
    return span / executeFrequency;
}
```

**月周期任务生成**：

```java
private void createTaskByMonth(LocalDateTime firstExecutionTime, LocalDateTime monthEndTime, List<NursingTask> nursingTasks, Integer executeFrequency, Bill bill, ElderVo elderVo, LocalDateTime signDate, NursingProjectPlanVo v) {
    LocalDateTime executionTime = firstExecutionTime;
    int span = monthEndTime.plusSeconds(1).getDayOfMonth() - executionTime.getDayOfMonth();
    Integer diffDay = span <= 0 ? 0 : span / executeFrequency;
    for (int x = 0; x < executeFrequency; x++) {
        LocalDateTime seconds = executionTime.plusDays(diffDay * x);
        // ...
    }
}
```

**设计亮点**：
- ✅ **事务保护**：`@Transactional(rollbackFor = Exception.class)`
- ✅ **前置条件缺失告警**：入住配置/护理等级/护理计划/账单缺失时告警退出，不阻断主流程
- ✅ **执行频次/时间/周期校验**：防止除零和数组越界
- ✅ **跨年计算修复**：使用 `toEpochDay()` 避免跨年负数
- ✅ **日频次任务时间修正**：用「当天剩余小时数」均分，避免时间错乱
- ✅ **当月最后一天计算修正**：统一以 startTime 所在自然月的最后一天为准
- ✅ **批量插入**：`batchInsert` 提升性能

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无幂等性保障** | 重复执行生成重复任务 | 添加唯一索引或幂等校验 |
| 2 | **批量插入无事务保护** | 部分成功部分失败时数据不一致 | 确认 batchInsert 在事务内 |

---

## 二、护理等级服务模块审计

### 2.1 护理等级服务概览

**文件**：`NursingLevelServiceImpl.java`（102行）

**核心方法**：
- `listAll` - 获取所有护理等级
- `insertBatch` - 批量插入
- `getById` - 根据id获取
- `update` - 更新
- `delete` - 删除
- `listByPage` - 分页查询
- `enableOrDisable` - 启用/禁用
- `findByName` - 根据名称查询（用于评估定级联动）

### 2.2 根据名称查询（findByName）

**文件**：`NursingLevelServiceImpl.java:92-101`

**关键代码**：

```java
@Override
public NursingLevel findByName(String name) {
    if (name == null || name.trim().isEmpty()) {
        return null;
    }
    return nursingLevelMapper.listAll().stream()
            .filter(level -> name.trim().equals(level.getName()))
            .findFirst()
            .orElse(null);
}
```

**设计亮点**：
- ✅ **空值保护**：name 为空时返回 null

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **全量加载到内存** | 数据量大时性能问题 | 添加 `findByName` SQL 方法 |

---

## 三、护理项目服务模块审计

### 3.1 护理项目服务概览

**文件**：`NursingProjectServiceImpl.java`（103行）

**核心方法**：
- `add` - 新增
- `getById` - 根据id获取
- `getByPage` - 分页查询（带绑定数量）
- `update` - 更新
- `deleteById` - 删除
- `enableOrDisable` - 启用/禁用
- `listAll` - 查询所有

### 3.2 分页查询（getByPage）

**文件**：`NursingProjectServiceImpl.java:57-80`

**关键代码**：

```java
@Override
public PageResponse<NursingProjectVo> getByPage(String name, Integer status, Integer pageNum, Integer pageSize) {
    PageHelper.startPage(pageNum, pageSize);
    Page<NursingProject> nursingProjects = nursingProjectMapper.selectByPage(name, status, pageNum, pageSize);
    PageResponse<NursingProjectVo> projectVoPageResponse = PageResponse.of(nursingProjects, NursingProjectVo.class);
    // 增加护理项目和计划的绑定关系
    List<Long> ids = nursingProjects.getResult()
            .stream()
            .map(NursingProject::getId)
            .distinct()
            .collect(Collectors.toList());
    if (CollUtil.isEmpty(ids)) {
        return projectVoPageResponse;
    }
    List<NursingProjectPlan> projectPlanList = nursingProjectPlanMapper.listAllByProjectIds(ids);
    Map<Long, List<NursingProjectPlan>> groupBy = projectPlanList
            .stream()
            .collect(Collectors.groupingBy(NursingProjectPlan::getProjectId));
    projectVoPageResponse.getRecords().forEach(v -> v.setCount(Optional.ofNullable(groupBy.get(v.getId())).orElse(new ArrayList<>()).size()));
    return projectVoPageResponse;
}
```

**设计亮点**：
- ✅ **绑定数量展示**：展示每个护理项目关联的计划数量

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **删除无关联校验** | 删除已关联护理计划的项目导致数据不一致 | 添加关联校验或逻辑删除 |
| 2 | **更新无IDOR防护** | 越权修改他人项目 | 添加归属校验 |

---

## 四、护理计划服务模块审计

### 4.1 护理计划服务概览

**文件**：`NursingPlanServiceImpl.java`（154行）

**核心方法**：
- `add` - 添加（同时添加关联项目）
- `update` - 更新（先删后加关联项目）
- `deleteById` - 删除
- `getById` - 根据id获取
- `listAll` - 查询所有
- `listByPage` - 分页查询（带绑定数量）
- `enableOrDisable` - 启用/禁用

### 4.2 添加护理计划（add）

**文件**：`NursingPlanServiceImpl.java:48-56`

**关键代码**：

```java
@Transactional
@Override
public void add(NursingPlanDto nursingPlan) {
    NursingPlan plan = BeanUtil.toBean(nursingPlan, NursingPlan.class);
    plan.setStatus(1);
    nursingPlanMapper.insert(plan);
    nursingPlan.getProjectPlans().forEach(v -> v.setPlanId(plan.getId()));
    nursingProjectPlanService.addList(nursingPlan.getProjectPlans());
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |

### 4.3 更新护理计划（update）

**文件**：`NursingPlanServiceImpl.java:62-85`

**关键代码**：

```java
@Transactional
@Override
public void update(NursingPlanDto nursingPlan) {
    // 修改点：查询已存在的护理计划，用于补全字段与防御空指针
    NursingPlan existing = nursingPlanMapper.getById(nursingPlan.getId());
    if (existing == null) {
        throw new BaseException("护理计划不存在");
    }
    // 修改点：以数据库现有对象为基础，仅覆盖 DTO 中非空字段，避免全字段 UPDATE 把未传字段置为 NULL
    NursingPlan plan = BeanUtil.toBean(existing, NursingPlan.class);
    BeanUtil.copyProperties(nursingPlan, plan, cn.hutool.core.bean.copier.CopyOptions.create().ignoreNullValue());

    // 删除原来的所有护理计划和项目关联表中的Ids
    List<NursingProjectPlanVo> existingProjects = existing.getProjectPlans();
    List<Long> ids = (existingProjects == null ? java.util.Collections.<NursingProjectPlanVo>emptyList() : existingProjects)
            .stream().map(NursingProjectPlanVo::getId).collect(Collectors.toList());
    nursingProjectPlanService.deleteByIds(ids);
    if (CollUtil.isNotEmpty(nursingPlan.getProjectPlans())) {
        nursingPlan.getProjectPlans().forEach(v -> v.setPlanId(nursingPlan.getId()));
        nursingProjectPlanService.addList(nursingPlan.getProjectPlans());
    }
    nursingPlanMapper.update(plan);
}
```

**设计亮点**：
- ✅ **空值保护**：查询已存在的护理计划，防御空指针
- ✅ **非空字段更新**：使用 `CopyOptions.create().ignoreNullValue()` 避免全字段 UPDATE 把未传字段置为 NULL
- ✅ **先删后加关联项目**：更新时先删除原有关联，再添加新关联

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **事务未指定 rollbackFor** | 受检异常不回滚 | 改为 `@Transactional(rollbackFor = Exception.class)` |
| 2 | **删除无关联校验** | 删除已关联护理等级的计划导致数据不一致 | 添加关联校验或逻辑删除 |

---

## 五、护理项目计划关联服务模块审计

### 5.1 护理项目计划关联服务概览

**文件**：`NursingProjectPlanServiceImpl.java`（55行）

**核心方法**：
- `add` - 新增
- `update` - 更新
- `deleteByIds` - 根据ids删除
- `getById` - 根据id获取
- `addList` - 批量添加

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无IDOR防护** | 越权操作 | 添加归属校验 |

---

## 六、总结

### 6.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 护理任务取消/改期/执行无操作人记录 | `NursingTaskServiceImpl.java` | 无法审计 |
| ⚠️ P2 | 护理任务改期允许改到过去时间 | `NursingTaskServiceImpl.java:146-164` | 脏任务 |
| ⚠️ P2 | 月度护理任务生成无幂等性保障 | `NursingTaskServiceImpl.java:221-315` | 重复任务 |
| ⚠️ P2 | 护理等级 findByName 全量加载到内存 | `NursingLevelServiceImpl.java:92-101` | 性能问题 |
| ⚠️ P2 | 护理项目删除无关联校验 | `NursingProjectServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 护理项目更新无IDOR防护 | `NursingProjectServiceImpl.java` | 越权修改 |
| ⚠️ P2 | 护理计划添加/更新事务未指定 rollbackFor | `NursingPlanServiceImpl.java` | 受检异常不回滚 |
| ⚠️ P2 | 护理计划删除无关联校验 | `NursingPlanServiceImpl.java` | 数据不一致 |
| — | 护理任务状态机完整（待执行/已执行/已取消） | `NursingTaskServiceImpl.java` | ✅ 状态机安全 |
| — | 魔法值抽取常量（NURSING_TASK_STATUS_*） | `NursingTaskServiceImpl.java` | ✅ 可维护性 |
| ✅ 通过 | 护理任务取消/改期/执行状态机校验 | `NursingTaskServiceImpl.java` | ✅ 状态机安全 |
| ✅ 通过 | 月度护理任务生成前置条件缺失告警 | `NursingTaskServiceImpl.java` | ✅ 容错性 |
| ✅ 通过 | 执行频次/时间/周期校验 | `NursingTaskServiceImpl.java` | ✅ 数据完整性 |
| ✅ 通过 | 跨年计算修复（toEpochDay） | `NursingTaskServiceImpl.java` | ✅ 正确性 |
| ✅ 通过 | 日频次任务时间修正（当天剩余小时数均分） | `NursingTaskServiceImpl.java` | ✅ 正确性 |
| ✅ 通过 | 当月最后一天计算修正 | `NursingTaskServiceImpl.java` | ✅ 正确性 |
| ✅ 通过 | 护理计划更新使用 ignoreNullValue | `NursingPlanServiceImpl.java` | ✅ 数据完整性 |
| ✅ 通过 | 护理项目分页展示绑定数量 | `NursingProjectServiceImpl.java` | ✅ 用户体验 |

### 6.2 护理任务/等级/项目/计划检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **护理任务取消** | ✅ 通过 | 状态机校验完善 |
| **护理任务改期** | ⚠️ 部分 | 状态机校验完善，但允许改到过去时间 |
| **护理任务执行** | ✅ 通过 | 状态机校验完善 |
| **月度护理任务生成** | ⚠️ 部分 | 算法完善，但无幂等性保障 |
| **护理等级查询** | ⚠️ 部分 | findByName 全量加载到内存 |
| **护理项目管理** | ⚠️ 部分 | 删除无关联校验、更新无IDOR防护 |
| **护理计划管理** | ⚠️ 部分 | 事务未指定 rollbackFor、删除无关联校验 |
| **状态机校验** | ✅ 通过 | 魔法值抽取常量、状态流转正确 |

---

## 七、优化建议

### 7.1 立即（部署前必须）

- [ ] **护理计划添加/更新事务指定 rollbackFor**：改为 `@Transactional(rollbackFor = Exception.class)`
- [ ] **护理任务生成添加幂等性保障**：添加唯一索引或幂等校验

### 7.2 短期（1-2 周）

- [ ] **护理任务操作记录操作人**：cancelTask/rescheduleTask/executeTask 记录操作人ID
- [ ] **护理任务改期校验时间**：校验 newTime > now，防止改到过去
- [ ] **护理等级 findByName 添加 SQL 方法**：避免全量加载到内存
- [ ] **护理项目/计划删除添加关联校验**：防止数据不一致

### 7.3 中期（1-2 月）

- [ ] **护理项目/计划更新添加IDOR防护**：防止越权操作
- [ ] **护理任务生成失败告警**：生成失败时通知运维
- [ ] **护理任务执行记录执行时间**：记录实际执行时间便于统计

### 7.4 长期（2-3 月）

- [ ] **引入护理任务统计报表**：统计各护理项目执行率、取消率
- [ ] **引入护理质量评估**：基于任务执行情况进行护理质量评估
- [ ] **引入护理任务智能推荐**：基于老人健康状况推荐护理项目

---

## 八、附录：护理任务状态机与生成算法

### 8.1 护理任务状态机

```
待执行(PENDING=1)
    ↓ executeTask（状态机校验：仅待执行可执行）
已执行(DONE=2）
    ↓ 终态，不可再操作

待执行(PENDING=1)
    ↓ cancelTask（状态机校验：仅待执行可取消）
已取消(CANCELLED=3)
    ↓ 终态，不可再操作

待执行(PENDING=1)
    ↓ rescheduleTask（状态机校验：仅待执行可改期）
待执行(PENDING=1)（时间更新）
```

### 8.2 月度护理任务生成算法

```
输入：老人ID、签约时间、开始时间
    ↓
查询入住配置 → 缺失则告警退出
    ↓
查询护理等级 → 缺失则告警退出
    ↓
查询护理计划 → 缺失则告警退出
    ↓
查询当月账单 → 缺失则告警退出
    ↓
遍历护理项目
    ├─ 日周期：每天生成 N 次任务（N=频次）
    │   时间计算：当天剩余小时数 / 频次
    ├─ 周周期：每周生成 N 次任务（N=频次）
    │   时间计算：使用 toEpochDay() 避免跨年负数
    └─ 月周期：每月生成 N 次任务（N=频次）
        时间计算：当月天数 / 频次
    ↓
批量插入任务
```

### 8.3 评估定级联动流程

```
入住评估完成（review）
    ↓
applyAssessmentGrade
    ↓
解析评估报告（reviewInfo2.lastGrade）
    ↓
交叉校验（assessmentTotal 反算等级 vs 前端等级）
    ↓
以总分反算为准
    ↓
匹配护理等级（findByName）
    ↓
applyNursingLevel（写入入住配置）
    ↓
养老顾问在入住配置步骤带出护理等级
    ↓
签约时生成护理任务
```

---

_本轮审查方式：护理任务服务模块审计（状态机校验、取消/改期/执行生命周期、月度护理任务生成算法按日/周/月频次、跨年计算修复、当月最后一天计算修复）、护理等级服务模块审计（findByName 全量加载问题）、护理项目服务模块审计（删除无关联校验、更新无IDOR防护）、护理计划服务模块审计（事务未指定 rollbackFor、删除无关联校验、ignoreNullValue 更新）、护理项目计划关联服务模块审计（IDOR 防护）。_
