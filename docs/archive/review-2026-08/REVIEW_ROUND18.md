# 第十八轮审查结果（Activiti 工作流引擎 + 护理任务模块 + 设备数据消费 + IoT 集成）

> 本轮重点：Activiti 工作流引擎完整实现、护理任务状态机与月度生成逻辑、AMQP 设备数据消费与告警过滤、阿里云 IoT 集成、WebSocket 实时推送。

---

## 一、Activiti 工作流引擎（✅ 优秀，安全机制完善）

### 1.1 核心服务概览

**文件**：`ActFlowCommServiceImpl.java`

| 功能 | 方法 | 评分 |
|---|---|---|
| 部署流程定义 | `saveNewDeploy()` | ⭐⭐⭐⭐⭐ |
| 启动流程实例 | `startProcess()` | ⭐⭐⭐⭐⭐ |
| 查询个人任务 | `myTaskList()` | ⭐⭐⭐⭐ |
| 查询任务详情 | `myTaskInfoList()` | ⭐⭐⭐⭐ |
| 完成任务 | `completeProcess()` | ⭐⭐⭐⭐⭐ |
| 关闭流程 | `closeProcess()` | ⭐⭐⭐⭐ |
| 越权校验 | `assertTaskAssignable()` | ⭐⭐⭐⭐⭐ |

### 1.2 越权审批防护（✅ 优秀）

**文件**：`ActFlowCommServiceImpl.java:278-304`

```java
private void assertTaskAssignable(Task task, String userId) {
    if (StrUtil.isBlank(userId)) {
        throw new BaseException("未获取到当前操作人，无法处理审批任务");
    }
    String assignee = task.getAssignee();
    if (StrUtil.isNotBlank(assignee)) {
        // 任务已签收：办理人必须匹配
        if (!assignee.equals(userId)) {
            log.warn("拦截越权审批：taskId={}, assignee={}, 操作人={}", task.getId(), assignee, userId);
            throw new BaseException("该任务不属于您，无法处理");
        }
        return;
    }
    // 未签收任务：校验候选人列表
    List<IdentityLink> links = taskService.getIdentityLinksForTask(task.getId());
    if (CollUtil.isEmpty(links)) {
        log.warn("流程任务未配置办理人与候选人，放行但需关注。taskId={}, 操作人={}", task.getId(), userId);
        return;
    }
    boolean candidate = links.stream().anyMatch(link -> userId.equals(link.getUserId()));
    if (!candidate) {
        log.warn("拦截越权审批：taskId={} 候选人中不含操作人={}", task.getId(), userId);
        throw new BaseException("该任务不属于您，无法处理");
    }
}
```

**防护机制**：
- ✅ 任务存在性校验
- ✅ 签收任务：办理人匹配校验
- ✅ 未签收任务：候选人列表校验
- ✅ 空值防御（userId/assignee/links）
- ✅ 老数据兼容（无候选人时放行但告警）
- ✅ 日志记录越权尝试

### 1.3 任务完成逻辑（✅ 优秀）

**文件**：`ActFlowCommServiceImpl.java:310-364`

```java
@Override
public void completeProcess(String title, String taskId, String userId, Integer code, Integer status) {
    Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
    
    // 任务不存在时抛异常（触发事务回滚）
    if (task == null) {
        log.error("完成流程任务失败，任务不存在, taskId={}", taskId);
        throw new BaseException("流程任务不存在或已被处理，taskId=" + taskId);
    }
    
    // 越权校验
    assertTaskAssignable(task, userId);
    
    // 清理历史任务（驳回/拒绝场景）
    String currentFormKey = task.getFormKey();
    String nextFormKey = null;
    if (StrUtil.isNotBlank(currentFormKey) && NumberUtil.isInteger(currentFormKey)) {
        nextFormKey = (Integer.parseInt(currentFormKey) + 1) + "";
    }
    // ... 清理逻辑
    
    // 完成任务
    Map<String, Object> variables = new HashMap<>();
    variables.put("processStatus", status);
    variables.put("ops", code);
    taskService.complete(taskId, variables);
}
```

**设计亮点**：
- ✅ 任务不存在时抛异常（避免业务数据修改但流程未推进）
- ✅ 越权校验
- ✅ 历史任务清理（驳回场景）
- ✅ 流程变量更新

### 1.4 流程类型与状态

| 类型 | 说明 | 流程 Key |
|---|---|---|
| 1 | 退住 | retreat |
| 2 | 请假 | leave |
| 3 | 入住 | checkIn |

| 状态 | 说明 |
|---|---|
| 1 | 申请中 |
| 2 | 已完成 |
| 3 | 已关闭 |

### 1.5 已知问题

**问题**：`myTaskInfoList` 方法较长（>80 行）

**建议**：拆分为查询构建、结果映射、分页三个子方法

---

## 二、护理任务模块（✅ 优秀，状态机完整）

### 2.1 状态机设计

**文件**：`NursingTaskServiceImpl.java`

```
┌─────────────┐
│  PENDING(1) │ ← 初始状态
└──────┬──────┘
       │
   ┌───┴───┐
   │       │
   ▼       ▼
┌─────┐  ┌──────────┐
│ DONE│  │CANCELLED │
│ (2) │  │   (3)    │
└─────┘  └──────────┘
```

| 操作 | 起始状态 | 目标状态 | 校验 |
|---|---|---|---|
| 取消 | PENDING(1) | CANCELLED(3) | ✅ |
| 改期 | PENDING(1) | PENDING(1) | ✅ |
| 执行 | PENDING(1) | DONE(2) | ✅ |

### 2.2 取消任务（✅ 优秀）

```java
@Override
public void cancelTask(Long taskId, String reason) {
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    // 状态机校验：仅 PENDING 可取消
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
- ✅ 状态机校验（仅 PENDING 可取消）
- ✅ 使用 Selective 更新（避免覆盖其他字段）
- ✅ 记录取消原因

### 2.3 月度任务生成（⚠️ 复杂但完善）

**文件**：`NursingTaskServiceImpl.java:224-315`

```java
@Transactional(rollbackFor = Exception.class)
public void createMonthTask(ElderVo elderVo, LocalDateTime signDate, LocalDateTime startTime) {
    // 1. 获取入住配置
    CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(elderVo.getId());
    if (ObjectUtil.isEmpty(checkInConfig)) {
        log.warn("未找到入住配置，跳过护理任务生成, elderId={}", elderVo.getId());
        return;
    }
    
    // 2. 获取护理等级
    NursingLevelVo nursingLevelVo = nursingLevelService.getById(checkInConfig.getNursingLevelId());
    
    // 3. 获取护理计划
    NursingPlanVo nursingPlanVo = nursingPlanService.getById(nursingLevelVo.getPlanId());
    
    // 4. 查询当月账单
    Bill bill = billMapper.selectByElderAndMonth(elderVo.getId(), format);
    
    // 5. 生成任务（按日/周/月频次）
    for (NursingProjectPlanVo v : nursingPlanVo.getProjectPlans()) {
        if (v.getExecuteCycle().equals(0)) {
            createTaskByDay(...);      // 日频次
        } else if (v.getExecuteCycle().equals(1)) {
            createTaskByWeek(...);     // 周频次
        } else {
            createTaskByMonth(...);    // 月频次
        }
    }
    
    // 6. 批量插入
    nursingTaskMapper.batchInsert(nursingTasks);
}
```

**设计亮点**：
- ✅ 事务保护（@Transactional）
- ✅ 完善的空值防御（配置/等级/计划/账单缺失时跳过）
- ✅ 跨年日期计算修复（使用 toEpochDay()）
- ✅ 执行频次/时间合法性校验
- ✅ 批量插入（性能优化）

**已知问题**：
- ⚠️ 方法较长（>100 行），建议拆分
- ⚠️ 魔法数字（executeCycle=0/1，status=1/2/3）

### 2.4 任务执行

```java
@Override
public void executeTask(Long taskId, LocalDateTime newTime, String image, String mark) {
    NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
    if (ObjectUtil.isEmpty(exist)) {
        throw new BaseException("护理任务不存在");
    }
    // 状态机校验：仅 PENDING 可执行
    if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
        log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
        throw new BaseException("该任务已执行或已取消，无法重复执行");
    }
    NursingTask nursingTask = new NursingTask();
    nursingTask.setId(taskId);
    nursingTask.setStatus(NURSING_TASK_STATUS_DONE);
    nursingTask.setTaskImage(image);      // 护理照片
    nursingTask.setMark(mark);            // 备注
    nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
}
```

---

## 三、设备数据消费（AMQP + 阿里云 IoT）

### 3.1 AMQP 客户端架构

**文件**：`AmqpClient.java`

```
┌─────────────────────────────────────────────────────────┐
│                    阿里云 IoT AMQP                        │
└─────────────────────────────────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────┐
│                    AmqpClient (4 连接)                   │
│  ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐      │
│  │连接 0   │ │连接 1   │ │连接 2   │ │连接 3   │      │
│  └────┬────┘ └────┬────┘ └────┬────┘ └────┬────┘      │
│       │           │           │           │            │
│       └───────────┴───────────┴───────────┘            │
│                           │                             │
│                    processMessage()                      │
│                           │                             │
│         ┌─────────────────┼─────────────────┐           │
│         ▼                 ▼                 ▼           │
│    alertFilter()    deviceDataMapper    redisTemplate    │
│    (告警过滤)        (持久化)           (最新数据缓存)    │
│                           │                             │
│                    webSocketServer                      │
│                    (实时推送)                            │
└─────────────────────────────────────────────────────────┘
```

### 3.2 连接配置

```java
private static int connectionCount = 4;  // 4 个连接

String connectionUrl = "failover:(amqps://" + aliIoTConfigProperties.getHost() + ":5671?amqp.idleTimeout=80000)"
        + "?failover.reconnectDelay=30";
```

**设计亮点**：
- ✅ 多连接并行消费（建议每 500QPS 增加一个连接）
- ✅ 自动重连（failover.reconnectDelay=30）
- ✅ 空闲超时（amqp.idleTimeout=80000）
- ✅ 客户端 ID 包含 IP + PID（避免多实例冲突）
- ✅ @PreDestroy 清理连接（避免连接泄漏）

### 3.3 消息处理流程

**文件**：`AmqpClient.java:170-230`

```java
private void processMessage(Message message) {
    try {
        // 1. 解析消息体
        Body body = message.getBody(Body.class);
        Content content = body.getData();
        List<Content.Item> items = content.getItems();
        List<DeviceDataVo> list = new ArrayList<>();
        
        // 2. 遍历物模型数据
        items.forEach(c -> {
            String key = c.getKey();              // 物模型标识（如 HeartRate）
            Content.Item value = c.getValue();
            
            // 3. 查询设备信息
            DeviceVo device = deviceMapper.selectByIotId(content.getIotId());
            
            // 4. 告警过滤
            Integer status = alertFilter(key, value, content);
            
            // 5. 持久化设备数据
            DeviceData build = DeviceData.builder()
                    .iotId(content.getIotId())
                    .functionName(key)
                    .dataValue(value.getValue() + "")
                    .status(status + "")
                    .build();
            deviceDataMapper.insert(build);
            
            // 6. WebSocket 推送告警楼层
            if (Integer.valueOf(2).equals(status) && Integer.valueOf(1).equals(device.getLocationType())) {
                String[] strings = deviceDeviceDescription().split(",");
                webSocketServer.sendToAllClient(strings[0]);
            }
            
            list.add(deviceDataVo);
        });
        
        // 7. 缓存最新数据
        redisTemplate.opsForHash().put(Constants.DEVICE_LASTDATA_CACHE_KEY, content.getIotId(), JSONUtil.toJsonStr(list));
        
        // 8. 手动确认消息
        message.acknowledge();
    } catch (Exception e) {
        logger.error("processMessage occurs error ", e);
        // 异常时不确认，触发重投
    }
}
```

**设计亮点**：
- ✅ 手动确认（CLIENT_ACKNOWLEDGE）
- ✅ 异常时不确认（触发重投）
- ✅ 告警时 WebSocket 推送
- ✅ 最新数据缓存到 Redis Hash

### 3.4 告警过滤逻辑（✅ 优秀）

**文件**：`AmqpClient.java:240-406`

```java
private Integer alertFilter(String key, Content.Item value, Content content) {
    AtomicReference<Integer> finalStatus = new AtomicReference<>(0);  // 默认正常
    
    // 1. 查询告警规则（设备级 + 产品级）
    List<AlertRule> alertRules = alertRuleMapper.selectByFunctionId(key, content.getIotId(), content.getProductKey());
    List<AlertRule> allDeviceAlertRules = alertRuleMapper.selectByFunctionId(key, "-1", content.getProductKey());
    alertRules.addAll(allDeviceAlertRules);
    
    // 2. 遍历规则
    alertRules.forEach(alertRule -> {
        // 2.1 生效时段校验
        String[] aepArr = alertRule.getAlertEffectivePeriod().split("~");
        LocalDateTime startTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[0]));
        LocalDateTime endTime = LocalDateTime.of(time.toLocalDate(), LocalTime.parse(aepArr[1]));
        if (startTime.isAfter(time) || endTime.isBefore(time)) {
            return;  // 不在生效时段
        }
        
        // 2.2 阈值比对
        int val = alertRule.getValue().compareTo((float) value.getValue());
        if (alertRule.getOperator().equals(">=") && val < 0) {
            status = 1;  // 异常
        }
        
        // 2.3 沉默周期检查（防止告警风暴）
        String silent = redisTemplate.opsForValue().get(silentCacheKey);
        if (ObjectUtil.isNotEmpty(silent)) {
            return;  // 沉默期内，跳过
        }
        
        // 2.4 采样聚合（持续周期检查）
        if (count < duration) {
            // 异常但未满足持续周期，继续采样
            return;
        }
        
        // 2.5 触发告警
        redisTemplate.opsForValue().set(silentCacheKey, ..., parseSilentMinutes(...), TimeUnit.MINUTES);
        finalStatus.set(2);  // 待处理
    });
    
    return finalStatus.get();
}
```

**告警状态**：
| 状态 | 说明 |
|---|---|
| 0 | 正常 |
| 1 | 异常（未触发告警） |
| 2 | 待处理（已触发告警） |
| 3 | 已处理 |

**防告警风暴机制**：
- ✅ 沉默周期（同一设备同一规则在 N 分钟内不重复告警）
- ✅ 采样聚合（持续周期检查，避免瞬时波动误报）
- ✅ 生效时段（仅在工作时间告警）
- ✅ 阈值校验（支持 >= 和 < 操作符）

### 3.5 沉默周期解析（✅ 优秀）

```java
private int parseSilentMinutes(String remark, Long ruleId) {
    if (ObjectUtil.isEmpty(remark)) {
        return DEFAULT_SILENT_MINUTES;  // 默认 5 分钟
    }
    try {
        int minutes = Integer.parseInt(remark.trim());
        return minutes > 0 ? minutes : DEFAULT_SILENT_MINUTES;
    } catch (NumberFormatException e) {
        logger.warn("告警沉默周期配置非法，回退默认{}分钟, ruleId={}, remark={}", DEFAULT_SILENT_MINUTES, ruleId, remark);
        return DEFAULT_SILENT_MINUTES;
    }
}
```

**设计亮点**：
- ✅ 空值回退默认值
- ✅ 非法值回退默认值
- ✅ 日志记录异常配置

---

## 四、DeviceDataServiceImpl（✅ 良好）

### 4.1 设备数据处理

**文件**：`DeviceDataServiceImpl.java`

| 方法 | 功能 | 评分 |
|---|---|---|
| `createDeviceData()` | 创建设备数据 | ⭐⭐⭐⭐ |
| `readDeviceData()` | 查询设备数据 | ⭐⭐⭐⭐ |
| `updateDeviceData()` | 更新设备数据 | ⭐⭐⭐⭐ |
| `deleteDeviceData()` | 删除设备数据 | ⭐⭐⭐⭐ |
| `getDeviceDataPage()` | 分页查询 | ⭐⭐⭐⭐⭐ |
| `getDeviceWeekDataPage()` | 周数据分页 | ⭐⭐⭐⭐⭐ |

### 4.2 已知问题

**问题 1：status 硬编码 "3"**

```java
deviceData.setStatus("3");  // ← 应改为常量
```

**建议**：抽取为 `DeviceDataStatus.PROCESSED` 常量

**问题 2：使用 fastjson**

```java
User user = JSON.parseObject(subject, User.class);  // ← fastjson
```

**风险**：已知 CVE 风险（之前已记录）

---

## 五、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| — | Activiti 工作流越权防护完善 | `ActFlowCommServiceImpl.java:278` | ✅ |
| — | 护理任务状态机完整 | `NursingTaskServiceImpl.java` | ✅ |
| — | 月度任务生成逻辑完善 | `NursingTaskServiceImpl.java:224` | ✅ |
| — | AMQP 多连接消费设计优秀 | `AmqpClient.java` | ✅ |
| — | 告警过滤与沉默周期机制完善 | `AmqpClient.java:240` | ✅ |
| — | 手动确认消息（CLIENT_ACKNOWLEDGE） | `AmqpClient.java:226` | ✅ |
| — | WebSocket 实时推送告警 | `AmqpClient.java:215` | ✅ |
| ⚠️ | processMessage 方法较长（>100行） | `AmqpClient.java:170` | 建议拆分 |
| ⚠️ | createMonthTask 方法较长（>100行） | `NursingTaskServiceImpl.java:224` | 建议拆分 |
| ⚠️ | deviceLastData Hash 无 TTL | `AmqpClient.java:224` | 之前已记录 |
| ⚠️ | status 硬编码 "3" | `DeviceDataServiceImpl.java:71` | 建议改为常量 |
| ⚠️ | 使用 fastjson | `DeviceDataServiceImpl.java:66` | 之前已记录 |

---

## 六、十八轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 54 | （同第十七轮） |
| 🐛 BUG | 1 | uniapp store setToken mutation 重复定义 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 工作流与任务模块评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **Activiti 安全** | ⭐⭐⭐⭐⭐ | 越权防护完善 |
| **护理任务状态机** | ⭐⭐⭐⭐⭐ | 状态校验完整 |
| **设备数据消费** | ⭐⭐⭐⭐⭐ | AMQP 多连接、手动确认 |
| **告警机制** | ⭐⭐⭐⭐⭐ | 沉默周期、采样聚合 |
| **代码复杂度** | ⭐⭐⭐ | 部分方法较长 |

---

_本轮审查方式：main agent 直接读取 Activiti/护理任务/AMQP/设备数据源码 + Grep 批量扫描工作流与任务模块。_
