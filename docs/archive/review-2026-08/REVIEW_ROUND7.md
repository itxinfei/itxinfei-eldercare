# 第七轮审查结果（组件复用 + API 一致性 + URL 注入风险 + 错误处理 + 构建配置）

> 本轮重点：前端组件复用度、API 层 URL 参数编码一致性、错误处理模式、构建配置、测试配置。

---

## 一、前端 URL 参数未编码（P2，系统性问题）

### 1.1 问题描述

在 6 个 API 文件中发现 **15+ 处** URL 参数通过模板字面量直接拼接，未使用 `encodeURIComponent` 编码。如果参数值包含 `&`、`=`、`#`、`%`、空格等特殊字符，会导致 URL 解析错误或参数注入。

### 1.2 受影响文件清单

| 文件 | 行号 | 接口 | 未编码参数 |
|---|---|---|---|
| `order.ts` | 40 | `orderCancel` | `reason` |
| `checkin.ts` | 67 | `checkInSubmit` | `id`, `message`, `taskId` |
| `checkin.ts` | 73 | `rejectSubmit` | `id`, `message`, `taskId` |
| `checkin.ts` | 79 | `turnSubmit` | `id`, `message`, `taskId` |
| `checkin.ts` | 85 | `revocationSubmit` | `id`, `flowStatus`, `taskId` |
| `checkin.ts` | 91 | `cancelCheckSubmit` | `id`, `taskId` |
| `leave.ts` | 111 | `disapproveLeave` | `leaveCode`, `message`, `taskId` |
| `leave.ts` | 118 | `rejectLeave` | `leaveCode`, `reject`, `taskId` |
| `leave.ts` | 125 | `revocationLeave` | `leaveCode`, `flowStatus`, `taskId` |
| `leave.ts` | 132 | `cancelLeave` | `leaveCode`, `taskId` |
| `serve.ts` | 163 | `executePlan` | `estimatedServerTime`, `mark`, `taskId`, `taskImage` |
| `serve.ts` | 169 | `cancelPlan` | `reason`, `taskId` |
| `serve.ts` | 175 | `changePlanTime` | `estimatedServerTime`, `taskId` |
| `appointment.ts` | 82 | `visitTime` | `time` |
| `oldMan.ts` | 65 | `visitTime` | `time` |

### 1.3 典型问题代码

**order.ts:40**
```typescript
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel?reason=${params.reason}`  // ← reason 未编码
  })
}
```

**checkin.ts:67**
```typescript
export function checkInSubmit(params) {
  return request.put({
    url: `/checkIn/submit?id=${params.id}&message=${params.message}&taskId=${params.taskId}`  // ← 多个参数未编码
  })
}
```

### 1.4 风险评估

- **实际风险**：中等
  - `id` / `taskId` / `flowStatus` 通常是数字或 UUID，不含特殊字符
  - `reason` / `message` / `mark` / `reject` 是用户输入文本，可能包含任意字符
- **攻击场景**：用户在"取消原因"中输入 `&admin=true`，可能改变后端解析的参数（取决于后端是否容忍多余参数）
- **后端防护**：Spring MVC 的 `@RequestParam` 会取第一个值，部分场景可缓解

### 1.5 修复建议

**方案 A（推荐）：使用 `params` 对象**
```typescript
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel`,
    params: { reason: params.reason }  // axios 自动编码
  })
}
```

**方案 B：手动编码**
```typescript
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel?reason=${encodeURIComponent(params.reason)}`
  })
}
```

**方案 C：使用 `qs` 库（已在依赖中）**
```typescript
import qs from 'qs'
export function orderCancel(params) {
  return request.post<ListModel>({
    url: `/orders/${params.orderId}/cancel?${qs.stringify(params)}`
  })
}
```

---

## 二、前端组件重复（P2，维护成本）

### 2.1 重复组件清单

| 组件 | 重复位置 | 行数 | 差异 |
|---|---|---|---|
| `TableList.vue` | 15+ 个页面 | 100-136 行 | 每页各自实现，列定义不同 |
| `SearchForm.vue` / `SearchFormBox.vue` | 15+ 个页面 | 80-120 行 | 每页搜索字段不同 |

**重复位置**：
- `appointment/comeVisit/components/`
- `appointment/subscribe/components/`
- `client/components/`
- `enterQuit/enter/components/`
- `enterQuit/quit/components/`
- `financing/arreage/components/`
- `financing/balance/components/`
- `financing/bill/components/`
- `financing/prestore/components/`
- `intelligence/equipment/components/`
- `intelligence/warn/components/`
- `intelligence/facility/components/`
- `order/order/components/`
- `order/refund/components/`
- `serve/task/components/`

### 2.2 良好实践

**全局复用组件**（`src/components/`）：
- `switchBar/switchBar.vue` — 多页面复用 ✅
- `OperateDialog/` — 操作弹窗 ✅
- `ApplyRecord/` — 申请记录 ✅
- `noData/` — 空状态 ✅
- `thumbnail/` — 缩略图 ✅

### 2.3 修复建议

**短期**：保持现状（每页列定义不同，强行统一反而增加耦合）

**中期**：抽取通用逻辑
```typescript
// src/components/TableList/useTableList.ts
export function useTableList(apiFn: Function) {
  const listData = ref([])
  const total = ref(0)
  const loading = ref(false)
  const pagination = reactive({ pageNum: 1, pageSize: 10 })
  
  const getList = async () => {
    loading.value = true
    try {
      const res = await apiFn(pagination)
      listData.value = res.data.list
      total.value = res.data.total
    } finally {
      loading.value = false
    }
  }
  
  return { listData, total, loading, pagination, getList }
}
```

**长期**：使用 TDesign 的 `TTable` 通用配置 + 列定义 props

---

## 三、错误处理模式不一致（P2）

### 3.1 三种模式并存

**模式 A：try/catch + 用户反馈（良好）**
```typescript
// ai/assistant/index.vue:96-112
try {
  const res = await aiChat({ question: content })
  // ...
} catch (error) {
  MessagePlugin.error('智能助手服务异常，请稍后再试')
} finally {
  loading.value = false
}
```

**模式 B：if/else 检查 code（部分良好）**
```typescript
// serve/task/index.vue:165-172
const res = await executePlan({ ... })
if (res.code === 200) {
  MessagePlugin.success('执行成功')
} else {
  MessagePlugin.error(res.msg)  // ← 依赖 res.msg
}
```

**模式 C：无错误处理（缺陷）**
```typescript
// order/order/index.vue:150-151
const res: any = await orderCancel(params)
if (res.code === 200) {
  MessagePlugin.success(`取消成功`)
}
// ← 无 else，失败时无任何反馈
```

### 3.2 受影响页面

| 页面 | 模式 | 问题 |
|---|---|---|
| `order/order/index.vue` | C | 取消/退款失败无反馈 |
| `order/refund/index.vue` | C | 退款失败无反馈 |
| `enterQuit/enter/details.vue` | B | 审批失败依赖 res.msg |
| `synergy/apply/details.vue` | B | 驳回失败依赖 res.msg |

### 3.3 修复建议

**统一为 try/catch 模式**：
```typescript
const handleCancelSubmit = async (val) => {
  if (isChick.value) return
  isChick.value = true
  try {
    const res = await orderCancel({ orderId: orderId.value, reason: val.reason })
    MessagePlugin.success('取消成功')
    handleCancelClose()
    cancel.value.handleClear()
    getList()
  } catch (error) {
    MessagePlugin.error('取消失败，请稍后再试')
  } finally {
    setTimeout(() => { isChick.value = false }, 3000)
  }
}
```

**或增强模式 B**：
```typescript
if (res.code === 200) {
  MessagePlugin.success('取消成功')
} else {
  MessagePlugin.error(res.msg || '操作失败，请稍后再试')  // ← 兜底文案
}
```

---

## 四、switchBar 组件重复 3 份（P2）

### 4.1 文件清单

| 文件 | 用途 |
|---|---|
| `src/components/switchBar/switchBar.vue` | 基础 tab 组件 |
| `src/components/switchBar/switchBarindex.vue` | 带索引？ |
| `src/components/switchBar/switchBartop.vue` | 顶部样式？ |

### 4.2 问题

- 3 个文件命名不规范（大小写混用、语义不清）
- 可能存在功能重叠
- 部分页面直接复制组件到本地 `components/` 目录

### 4.3 修复建议

1. 合并为单一 `SwitchBar.vue`，通过 props 控制样式变体
2. 统一命名（PascalCase）
3. 清理页面本地副本，统一使用全局组件

---

## 五、前端测试脚本为空（P2）

### 5.1 package.json 脚本

```json
"test": "echo \"no test specified,work in process\"",
"test:coverage": "echo \"no test:coverage specified,work in process\""
```

### 5.2 问题

- 测试脚本仅为占位符，不执行任何测试
- 无法在 CI 中自动验证
- 与后端 19 个测试类形成对比

### 5.3 修复建议

**短期**：添加类型检查脚本
```json
"type-check": "vue-tsc --noEmit"
```

**中期**：添加单元测试（Vitest + Vue Test Utils）
```json
"test": "vitest run",
"test:coverage": "vitest run --coverage"
```

**测试优先级**：
1. 工具函数（formatDate、validateIdCard 等）
2. 组件（SwitchBar、OperateDialog）
3. Store（Pinia）

---

## 六、构建配置审查

### 6.1 良好实践

| 配置 | 状态 | 说明 |
|---|---|---|
| `build` 脚本 | ✅ | `vue-tsc --noEmit && vite build` 类型检查在前 |
| `lint-staged` | ✅ | 提交前自动格式化 |
| `commitlint` | ✅ | 强制 conventional commits |
| `husky` | ✅ | Git hooks |
| `paths` alias | ✅ | `@/*` → `src/*` |

### 6.2 依赖版本

| 依赖 | 版本 | 状态 |
|---|---|---|
| `vue` | ^3.2.31 | ✅ 最新 3.4.x |
| `tdesign-vue-next` | ^0.25.0 | ⚠️ 较旧（最新 1.x） |
| `typescript` | ~4.8.4 | ⚠️ 较旧（最新 5.x） |
| `vite` | ^2.7.1 | ⚠️ 较旧（最新 5.x） |
| `axios` | ^1.1.3 | ✅ |
| `echarts` | ^5.4.1 | ✅ |

### 6.3 修复建议

- **tdesign-vue-next**：评估升级至 1.x（可能有 breaking changes）
- **typescript**：升级至 5.x（更好的类型推断）
- **vite**：升级至 4.x/5.x（更快的 HMR）

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | URL 参数未编码（15+ 处） | `order.ts` / `checkin.ts` / `leave.ts` / `serve.ts` / `appointment.ts` / `oldMan.ts` | 新发现 |
| P2 | TableList/SearchFormBox 组件重复 15+ 份 | `src/pages/*/components/` | 新发现 |
| P2 | 错误处理模式不一致（3 种模式） | `order/order/index.vue` 等 | 新发现 |
| P2 | switchBar 组件重复 3 份 | `src/components/switchBar/` | 新发现 |
| P2 | 前端测试脚本为空 | `package.json` | 新发现 |
| — | 构建配置良好（类型检查 + lint-staged + commitlint） | `package.json` / `tsconfig.json` | ✅ |

---

## 八、七轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 19 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码、组件重复、错误处理不一致 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 新增模块质量评估

| 模块 | 代码质量 | 安全性 | 测试 |
|---|---|---|---|
| AI 智能助手 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |
| 视频监控 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |
| 餐饮管理 | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描 API 文件和组件目录。_
