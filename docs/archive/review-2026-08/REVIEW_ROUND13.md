# 第十三轮审查结果（定时任务完整性 + 前端组件设计模式 + 错误处理一致性 + AI 助手实现 + 表单校验规范）

> 本轮重点：定时任务框架使用一致性、前端组件复用设计、错误处理模式统一、AI 智能助手实现质量、表单校验规范。

---

## 一、定时任务框架混用（P2，一致性）

### 1.1 问题描述

项目存在 **3 种定时任务框架** 混用：

| 框架 | 使用位置 | 调度方式 |
|---|---|---|
| **@XxlJob** | BillJob、OrderJob、TradeJob、ReservationJob、DeviceDataClearJob | XXL-Job 调度中心 |
| **@Scheduled** | ContractJob | Spring 本地调度 |
| **AmqpClient** | 设备数据消费 | MQ 消息驱动 |

### 1.2 典型问题

**ContractJob.java:30**
```java
@Scheduled(cron = "0 0 * * * *")
public void contractJob() {
    // 每小时执行一次
}
```

**BillJob.java / OrderJob.java**
```java
@XxlJob("billJob")
public void billJob() {
    // XXL-Job 调度
}
```

### 1.3 风险

- **调度管理分散**：部分任务在 XXL-Job 控制台管理，部分在 Spring 本地执行
- **集群问题**：@Scheduled 在集群环境下会重复执行，@XxlJob 支持分片广播
- **监控困难**：@Scheduled 任务无法在 XXL-Job 控制台统一监控

### 1.4 修复建议

统一迁移到 XXL-Job：

```java
@XxlJob("contractJob")
public void contractJob() {
    // 通过 XXL-Job 调度
}
```

或在 @Scheduled 上加分布式锁：

@Scheduled(cron = "0 0 * * * *")
@SchedulerLock(name = "contractJob", lockAtMostFor = "PT50M", lockAtLeastFor = "PT1M")
public void contractJob() {
    // ShedLock 保证集群只执行一次
}

---

## 二、定时任务清单与评估

### 2.1 任务清单

| 任务 | 文件 | 框架 | 功能 | 评分 |
|---|---|---|---|---|
| **BillJob** | `BillJob.java` | @XxlJob | 月度账单生成 | ⭐⭐⭐⭐⭐ |
| **OrderJob** | `OrderJob.java` | @XxlJob | 订单超时关闭/完成 | ⭐⭐⭐⭐⭐ |
| **TradeJob** | `TradeJob.java` | @XxlJob | 交易/退款状态查询 | ⭐⭐⭐⭐⭐ |
| **ReservationJob** | `ReservationJob.java` | @XxlJob | 预约过期处理 | ⭐⭐⭐⭐ |
| **DeviceDataClearJob** | `DeviceDataClearJob.java` | @XxlJob | 设备数据清理 | ⭐⭐⭐⭐⭐ |
| **ContractJob** | `ContractJob.java` | @Scheduled | 合同状态推进 | ⭐⭐⭐⭐ |
| **AmqpClient** | `AmqpClient.java` | MQ | 设备数据消费 | ⭐⭐⭐⭐⭐ |

### 2.2 优秀设计

**DeviceDataClearJob（分批删除）**
```java
private static final int BATCH_SIZE = 1000;
private static final int MAX_LOOP = 100;

public void clearDeviceDataJob() {
    for (int i = 0; i < MAX_LOOP; i++) {
        int deleted = deviceDataMapper.clearExpiredDeviceData(expireTime, BATCH_SIZE);
        total += deleted;
        if (deleted < BATCH_SIZE) {
            break;  // 删除完毕
        }
    }
}
```

- ✅ 分批删除，避免大事务锁表
- ✅ 最大循环次数兜底，防止死循环
- ✅ 异常退出，不影响下一轮

**TradeJob（分片广播）**
```java
int shardIndex = XxlJobHelper.getShardIndex();
int shardTotal = XxlJobHelper.getShardTotal();

for (Trading trading : list) {
    if (trading.getTradingOrderNo() % shardTotal != shardIndex) {
        continue;  // 分片过滤
    }
    // 处理
}
```

- ✅ 分片广播，集群并行处理
- ✅ 异常隔离，单条失败不影响其他

**ContractJob（空值防御）**
```java
if (contract.getStartTime() == null || contract.getEndTime() == null) {
    log.warn("合同起止时间为空，跳过状态推进。contractId={}", contract.getId());
    continue;
}
```

- ✅ 空值防御，脏数据不中断任务
- ✅ 日志记录，便于排查

---

## 三、前端组件设计模式

### 3.1 组件清单

| 组件 | 路径 | 用途 | 复用度 |
|---|---|---|---|
| **SwitchBar** | `components/switchBar/` | Tab 切换 | 15+ 页面 |
| **SearchFormBox** | `pages/*/components/` | 搜索表单 | 15+ 页面（重复） |
| **TableList** | `pages/*/components/` | 表格列表 | 15+ 页面（重复） |
| **DialogFrom** | `pages/*/components/` | 弹窗表单 | 10+ 页面（重复） |
| **CancelFrom** | `pages/*/components/` | 取消弹窗 | 5+ 页面（重复） |
| **OldManSelect** | `components/OldManSelect/` | 老人选择器 | 全局复用 |
| **ImageMagnify** | `components/ImageMagnify/` | 图片放大 | 全局复用 |
| **noData** | `components/noData/` | 空状态 | 全局复用 |
| **result** | `components/result/` | 结果页 | 全局复用 |

### 3.2 SwitchBar 组件设计（✅ 良好）

**文件**：`components/switchBar/switchBar.vue`

```typescript
// 父组件传值
const props = defineProps({
  data: {
    type: Array<Type>,
    default: []
  }
})

// 触发父组件事件
const emit: Function = defineEmits(['changeId'])

// 向父组件暴露数据与方法
defineExpose({
  currentId
})
```

**设计亮点**：
- ✅ 使用 `defineExpose` 暴露状态给父组件
- ✅ 使用 `defineEmits` 触发父组件事件
- ✅ TypeScript 类型定义

### 3.3 组件重复问题（P2）

**问题**：SearchFormBox、TableList、DialogFrom、CancelFrom 在每个页面目录下重复实现

```
src/pages/
├── order/order/components/
│   ├── TableList.vue      ← 重复
│   ├── SearchForm.vue     ← 重复
│   ├── Cancel.vue         ← 重复
│   └── Refund.vue         ← 重复
├── financing/bill/components/
│   ├── TableList.vue      ← 重复
│   ├── SearchForm.vue     ← 重复
│   ├── DialogFrom.vue     ← 重复
│   └── CancelFrom.vue     ← 重复
├── serve/task/components/
│   ├── TableList.vue      ← 重复
│   └── ...
```

**风险**：
- 修改一处需同步修改多处
- 样式/逻辑不一致
- 代码冗余

**修复建议**：抽取为通用组件 + 配置化

```vue
<!-- src/components/TableList.vue -->
<template>
  <t-table
    :data="data"
    :columns="columns"
    :pagination="pagination"
    @page-change="handlePageChange"
  />
</template>

<script setup lang="ts">
const props = defineProps({
  data: Array,
  columns: Array,
  pagination: Object
})
</script>
```

---

## 四、错误处理模式分析

### 4.1 三种错误处理模式

| 模式 | 示例 | 问题 |
|---|---|---|
| **模式 A：try/catch + 兜底文案** | `ai/assistant/index.vue:107-108` | ✅ 最佳实践 |
| **模式 B：try/finally 无 catch** | `order/order/index.vue:91-97` | ⚠️ 错误被吞 |
| **模式 C：if/else 判断 code** | `financing/bill/index.vue:147-154` | ⚠️ 未处理异常 |

### 4.2 典型问题代码

**模式 B：try/finally 无 catch**
```typescript
// order/order/index.vue:91-97
const getList = async () => {
  dataLoading.value = false
  try {
    const res: any = await getOrderList(pagination.value)
    listData.value = res.data.records
    total.value = Number(res.data.total)
  } finally {
    dataLoading.value = false  // ← 错误被吞，用户无感知
  }
}
```

**风险**：
- API 请求失败时，用户看不到任何错误提示
- 列表数据为空，用户不知道为什么
- 无法排查问题

**修复建议**：
```typescript
const getList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getOrderList(pagination.value)
    listData.value = res.data.records
    total.value = Number(res.data.total)
  } catch (error) {
    MessagePlugin.error('获取列表失败，请稍后重试')
    console.error('getList error:', error)
  } finally {
    dataLoading.value = false
  }
}
```

**模式 C：if/else 判断 code**
```typescript
// financing/bill/index.vue:147-154
const res: any = await billPay(parent)
if (res.code === 200) {
  MessagePlugin.success('支付成功')
  getList()
  handleClose()
  formRef.value.handleClear()
} else {
  MessagePlugin.error(res.msg)  // ← 未处理网络异常
}
```

**风险**：
- 网络异常时，res 为 undefined，res.code 报错
- 未捕获 Promise rejection

**修复建议**：
```typescript
try {
  const res: any = await billPay(parent)
  if (res.code === 200) {
    MessagePlugin.success('支付成功')
    getList()
    handleClose()
    formRef.value.handleClear()
  } else {
    MessagePlugin.error(res.msg || '支付失败')
  }
} catch (error) {
  MessagePlugin.error('支付服务异常，请稍后重试')
  console.error('billPay error:', error)
}
```

---

## 五、AI 智能助手实现（✅ 优秀）

### 5.1 页面设计

**文件**：`src/pages/ai/assistant/index.vue`

| 特性 | 实现 | 评价 |
|---|---|---|
| **空状态** | 欢迎语 + 快捷问题 | ✅ 引导用户 |
| **消息列表** | 用户/助手分角色展示 | ✅ 清晰 |
| **来源标注** | 显示"大模型"或"知识库" | ✅ 透明 |
| **加载状态** | "正在思考中..." | ✅ 友好 |
| **错误处理** | try/catch + 兜底文案 | ✅ 完善 |
| **自动滚动** | scrollToBottom | ✅ 体验好 |
| **字数限制** | maxlength=500 | ✅ 防滥用 |

### 5.2 关键代码

```typescript
// 发送消息
const handleSend = async () => {
  const content = question.value.trim()
  if (!content || loading.value) {
    return
  }
  messages.value.push({ role: 'user', content })
  question.value = ''
  loading.value = true
  scrollToBottom()
  try {
    const res: any = await aiChat({ question: content })
    const data = res?.data || {}
    messages.value.push({
      role: 'assistant',
      content: data.answer || '抱歉，暂时无法回答该问题，请稍后再试。',
      source: data.source || 'mock'
    })
    if (data.source === 'dashscope') {
      sourceText.value = '大模型（dashscope）'
    }
  } catch (error) {
    MessagePlugin.error('智能助手服务异常，请稍后再试')
  } finally {
    loading.value = false
    scrollToBottom()
  }
}
```

### 5.3 评估

- ✅ 错误处理完善（try/catch + 兜底文案）
- ✅ 加载状态清晰
- ✅ 空状态友好
- ✅ 来源标注透明
- ⚠️ UI 仍显示"mock"标识（之前已记录）

---

## 六、表单校验规范

### 6.1 校验方式统计

| 方式 | 使用场景 | 文件示例 |
|---|---|---|
| **TDesign 表单校验** | 复杂表单 | `dining/order/index.vue` |
| **手动校验** | 简单表单 | `user/personal/index.vue` |
| **无校验** | 部分弹窗 | `order/order/components/Cancel.vue` |

### 6.2 良好实践

**TDesign 表单校验**
```vue
<t-form ref="formRef" :data="formData" :rules="rules">
  <t-form-item label="选择菜品" name="dishId">
    <t-select v-model="formData.dishId" />
  </t-form-item>
</t-form>

<script setup>
const rules = {
  dishId: [{ required: true, message: '请选择菜品' }]
}
</script>
```

**手动校验**
```typescript
// user/personal/index.vue:194
if (!/^1[3-9]\d{9}$/.test(phone.value)) {
  MessagePlugin.error('手机号格式错误，请重新输入')
  return
}
```

### 6.3 潜在问题

**问题**：部分弹窗表单无校验

```vue
<!-- order/order/components/Cancel.vue -->
<t-textarea v-model="reason" placeholder="请输入取消原因" />
```

**风险**：
- 用户可提交空原因
- 后端可能因空值报错

**修复建议**：
```typescript
const handleSubmit = () => {
  if (!reason.value.trim()) {
    MessagePlugin.error('请输入取消原因')
    return
  }
  // 提交
}
```

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | 定时任务框架混用（@Scheduled + @XxlJob） | `ContractJob.java:30` | 新发现 |
| P2 | 前端 SearchFormBox/TableList/DialogFrom 组件重复 15+ 份 | `src/pages/*/components/` | 新发现 |
| P2 | 错误处理模式不一致（3 种模式） | `order/order/index.vue` 等 | 新发现 |
| P2 | try/finally 无 catch 导致错误被吞 | `order/order/index.vue:91` | 新发现 |
| P2 | 部分弹窗表单无校验 | `order/order/components/Cancel.vue` 等 | 新发现 |
| — | DeviceDataClearJob 分批删除设计优秀 | `DeviceDataClearJob.java` | ✅ |
| — | TradeJob 分片广播设计优秀 | `TradeJob.java` | ✅ |
| — | ContractJob 空值防御完善 | `ContractJob.java` | ✅ |
| — | AI 智能助手页面设计良好 | `ai/assistant/index.vue` | ✅ |
| — | SwitchBar 组件设计规范 | `components/switchBar/` | ✅ |

---

## 八、十三轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 41 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码、定时任务框架混用、前端组件重复、错误处理模式不一致、try/finally 无 catch、表单无校验 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 定时任务评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **调度框架** | ⭐⭐⭐ | @Scheduled 与 @XxlJob 混用 |
| **分批处理** | ⭐⭐⭐⭐⭐ | DeviceDataClearJob 分批删除 |
| **分片广播** | ⭐⭐⭐⭐⭐ | TradeJob 分片并行 |
| **异常隔离** | ⭐⭐⭐⭐⭐ | 单条失败不影响其他 |
| **空值防御** | ⭐⭐⭐⭐⭐ | ContractJob 脏数据处理 |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描定时任务、组件目录、错误处理模式、表单校验。_
