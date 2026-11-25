# 第三十一轮审查结果（前端数据流与API调用模式 + 前端表单与表格设计模式 + 前端权限控制实现 + 前端错误处理机制）

> 本轮重点：Axios 封装与拦截器审计、API 层设计与类型安全、URL 参数编码问题、表单验证模式、表格组件复用、按钮级权限实现、错误处理与重试机制、请求并发控制。

---

## 一、Axios 封装与拦截器审计

### 1.1 请求架构

```
┌─────────────────────────────────────────────────────────────┐
│                     请求架构总览                              │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  API Layer（api/*.ts）                                      │
│       │                                                     │
│       ▼                                                     │
│  Utils Layer（utils/request/index.ts）                      │
│       │                                                     │
│       ▼                                                     │
│  VAxios Class（utils/request/Axios.ts）                     │
│       │                                                     │
│       ├─ 请求拦截器（requestInterceptors）                   │
│       │    ├─ Token 校验                                    │
│       │    ├─ URL 前缀拼接                                  │
│       │    └─ 参数序列化                                    │
│       │                                                     │
│       ├─ 响应拦截器（responseInterceptors）                  │
│       │    ├─ 数据解包                                      │
│       │    └─ 错误处理                                      │
│       │                                                     │
│       └─ 重试机制（retry）                                  │
│            ├─ 最多 3 次                                     │
│            └─ 延迟 1 秒                                     │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 1.2 拦截器设计分析

**请求拦截器**（`utils/request/index.ts:127-165`）：

```typescript
requestInterceptors: (config, options) => {
  const user = JSON.parse(localStorage.getItem('user') || '{}')
  
  // Token 过期校验
  if (user && user.tokenExpireAt && Date.now() > user.tokenExpireAt) {
    localStorage.removeItem('user')
    if (!requestRedirecting) {
      requestRedirecting = true
      router.push('/login')
      setTimeout(() => { requestRedirecting = false }, 1500)
    }
    throw new Error('token expired')
  }
  
  // Token 缺失校验
  if (!user || !user.token) {
    if (!requestRedirecting) {
      requestRedirecting = true
      router.push('/login')
      setTimeout(() => { requestRedirecting = false }, 1500)
    }
    throw new Error('no token')
  }
  
  // JWT Token 注入
  let token = ''
  if (user) token = user.token
  if (token && (config as Recordable)?.requestOptions?.withToken !== false) {
    (config as Recordable).headers.Authorization =
      options.authenticationScheme
        ? `${options.authenticationScheme} ${token}`
        : token
  }
  return config
}
```

**设计亮点**：
- ✅ 并发跳转去重（`requestRedirecting` 标志）
- ✅ Token 前端过期时间校验
- ✅ 无 Token 时中断请求并跳转登录

**潜在问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **localStorage 读取未缓存** | 每次请求都读取 localStorage，性能损耗 | 从 Pinia Store 读取 token |
| 2 | **并发去重标志不完整** | `requestRedirecting` 与 `Axios.ts` 的 `redirectingToLogin` 重复 | 统一使用一个标志 |
| 3 | **错误抛出后无提示** | `throw new Error('token expired')` 无用户提示 | 添加 MessagePlugin 提示 |

### 1.3 响应拦截器设计

**响应处理**（`utils/request/index.ts:20-58`）：

```typescript
transformRequestHook: (res, options) => {
  const { isTransformResponse, isReturnNativeResponse } = options

  // 204 无内容直接返回
  const method = res.config.method?.toLowerCase()
  if (res.status === 204 || method === 'put' || method === 'patch') {
    return res
  }

  // 返回原生响应头
  if (isReturnNativeResponse) {
    return res
  }

  // 不进行任何处理
  if (!isTransformResponse) {
    return res.data
  }

  // 错误处理
  const { data } = res
  if (!data) {
    throw new Error('请求接口错误')
  }

  const { code } = data
  if (code === 500) {
    return data
  }
  
  const hasSuccess = data && code === 200
  if (hasSuccess) {
    return data
  }

  throw new Error(`请求接口错误, 错误码: ${code}`)
}
```

**问题**：

| # | 问题 | 影响 | 建议 |
|---|---|---|---|
| 1 | **PUT/PATCH 直接返回 res** | 调用方无法获取 data | 返回 res.data |
| 2 | **code === 500 直接返回 data** | 调用方无法区分成功与失败 | 抛出错误或返回标记 |
| 3 | **错误信息过于笼统** | 用户无法了解具体错误 | 返回后端错误消息 |

### 1.4 重试机制

**重试逻辑**（`utils/request/index.ts:173-194`）：

```typescript
responseInterceptorsCatch: (error: any) => {
  const { config, response } = error
  if (!config || !config.requestOptions.retry) return Promise.reject(error)

  config.retryCount = config.retryCount || 0

  if (config.retryCount >= config.requestOptions.retry.count)
    return Promise.reject(error)

  config.retryCount += 1

  const backoff = new Promise((resolve) => {
    setTimeout(() => {
      resolve(config)
    }, config.requestOptions.retry.delay || 1)
  })
  
  // 修复点：原 return response 为死代码，现已修复为重新发起请求
  return backoff.then((conf) => {
    return request.request(conf)
  })
}
```

**设计亮点**：
- ✅ 配置化重试（count: 3, delay: 1000ms）
- ✅ 已修复重试逻辑（原死代码已修复）

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **401/403 也会重试** | 添加状态码判断，401/403 不重试 |
| 2 | **POST 请求重试可能导致重复提交** | 仅对 GET 请求启用重试 |
| 3 | **无指数退避** | 添加指数退避策略（1s, 2s, 4s） |

---

## 二、API 层设计与类型安全审计

### 2.1 API 层统计

| 维度 | 数量 |
|---|---|
| API 文件数 | 19 个 |
| API 函数总数 | 272 个 |
| 使用 `request.get` | ~80 |
| 使用 `request.post` | ~90 |
| 使用 `request.put` | ~60 |
| 使用 `request.delete` | ~30 |
| 使用 `request.patch` | ~12 |

### 2.2 URL 参数编码问题（⚠️ P2）

**问题描述**：37 处 URL 参数使用字符串拼接，未进行 `encodeURIComponent` 编码。

**影响范围**（10 个文件）：

| 文件 | 问题数量 | 示例 |
|---|---|---|
| `checkin.ts` | 5 | `` `/checkIn/submit?id=${params.id}&message=${params.message}` `` |
| `serve.ts` | 7 | `` `/nursingTask/do?estimatedServerTime=${params.estimatedServerTime}&mark=${params.mark}` `` |
| `leave.ts` | 4 | `` `/leave?leaveCode=${params.leaveCode}&message=${params.message}` `` |
| `synergy.ts` | 4 | `` `/elder/reject?retreatCode=${params.retreatCode}&reject=${params.reject}` `` |
| `appointment.ts` | 3 | `` `/reservation/${params.id}/visit?time=${params.time}` `` |
| `liveIn.ts` | 3 | `` `/roomTypes/status/${params.status}` `` |
| `intelligence.ts` | 3 | `` `/alert-rule/update/${params.id}` `` |
| `oldMan.ts` | 3 | `` `/reservation/${params.id}/visit?time=${params.time}` `` |
| `order.ts` | 1 | `` `/orders/${params.orderId}/cancel?reason=${params.reason}` `` |
| `permission.ts` | 4 | `` `/resource/menus/${params.id}` `` |

**风险**：
- 参数包含特殊字符（空格、&、=、中文）时导致 URL 解析错误
- 参数包含 HTML/JS 代码时存在 XSS 风险

**修复建议**：

```typescript
// ❌ 错误示例
url: `/checkIn/submit?id=${params.id}&message=${params.message}`

// ✅ 正确示例（使用 params 对象）
url: '/checkIn/submit',
params: { id: params.id, message: params.message }

// ✅ 正确示例（手动编码）
url: `/checkIn/submit?id=${encodeURIComponent(params.id)}&message=${encodeURIComponent(params.message)}`
```

### 2.3 API 类型定义审计

**类型定义文件**：`api/model/*.ts`（12 个文件）

| 模型文件 | 接口数量 | 评分 |
|---|---|---|
| `orderModel.ts` | 5 | ⭐⭐⭐⭐ |
| `userModel.ts` | 3 | ⭐⭐⭐ |
| `checkInModel.ts` | 4 | ⭐⭐⭐ |
| `serveModel.ts` | 8 | ⭐⭐⭐⭐ |
| `appointmentModel.ts` | 3 | ⭐⭐⭐ |
| `synergyModel.ts` | 3 | ⭐⭐⭐ |
| `liveInModel.ts` | 4 | ⭐⭐⭐⭐ |
| `listModel.ts` | 2 | ⭐⭐⭐ |
| `detailModel.ts` | 2 | ⭐⭐ |
| `formModel.ts` | 2 | ⭐⭐ |
| `permissionModel.ts` | 1 | ⭐⭐ |
| `orderModel.ts` | 5 | ⭐⭐⭐⭐ |

**类型定义问题**：

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **API 函数参数类型缺失** | `api/order.ts:10 getOrderList(params)` | 添加 `(params: PageQuery)` |
| 2 | **API 函数返回类型不完整** | `api/user.ts:27 getpersonal(): any` | 返回 `request.get<UserInfo>` |
| 3 | **Model 字段使用 any** | `orderModel.ts:3 data: any[]` | 定义具体类型 |
| 4 | **部分 API 无 Model 定义** | `api/finance.ts` | 补充 FinanceModel |

### 2.4 API 设计优秀示例

**文件**：`api/appointment.ts`

```typescript
// ✅ 类型完整的 API 定义
export function subscribeAdd(params: ListModel) {
  return request.post<ListModel>({
    url: '/reservation',
    data: params
  })
}

export function subscribeUpdate(params: ListModel) {
  return request.put<ListModel>({
    url: `/reservation/${params.id}`,  // ← 此处仍有 URL 拼接问题
    data: params
  })
}

export function subscribeCancel(id: number) {
  return request.put<ListResult>({
    url: `/reservation/${id}/cancel`  // ← 此处仍有 URL 拼接问题
  })
}
```

**优点**：
- ✅ 参数类型明确（`ListModel`, `number`）
- ✅ 返回类型明确（`ListResult`, `ListModel`）
- ✅ RESTful 风格 URL

---

## 三、前端表单设计模式审计

### 3.1 表单组件统计

| 组件类型 | 数量 | 文件数 | 评分 |
|---|---|---|---|
| `DialogForm.vue` | 15+ | 15+ | ⭐⭐⭐ |
| `SearchForm.vue` | 10+ | 10+ | ⭐⭐⭐ |
| `AssessmentForm.vue` | 5 | 1 | ⭐⭐⭐ |
| `ApplyForm.vue` | 3 | 3 | ⭐⭐⭐ |
| `ConfigurationForm.vue` | 1 | 1 | ⭐⭐ |

### 3.2 表单命名不一致（⚠️ P2）

| 命名 | 文件 | 数量 |
|---|---|---|
| `DialogForm.vue` | `permission/menu`, `permission/dept`, `permission/post`, `permission/role`, `permission/user` 等 | 10 |
| `DialogFrom.vue` | `serve/task`, `serve/plan/*`, `finance/*`, `client`, `appointment/*` | 8 |
| `dialog-form.vue` | 无 | 0 |

**问题**：
- `DialogForm`（大写 F）与 `DialogFrom`（小写 f）混用
- 同一功能多种命名，混淆开发者

### 3.3 表单验证模式

**验证触发时机统计**：

| 触发方式 | 使用次数 | 文件数 |
|---|---|---|
| `trigger: 'blur'` | 50+ | 30+ |
| `trigger: 'change'` | 30+ | 20+ |
| 两者混用 | 20+ | 15+ |
| 无 trigger 配置 | 10+ | 10+ |

**问题**：同一表单内 blur 和 change 混用，用户体验不一致。

### 3.4 表单验证优秀示例

**文件**：`permission/user/components/DialogForm.vue`

```typescript
mobile: [
  {
    required: false,
    message: '请输入正确的手机号',
    type: 'error',
    trigger: 'blur'
  },
  {
    validator: (val) => {
      const reg = /^1[3456789]\d{9}$/
      if (val && val.trim() !== '' && !reg.test(val)) {
        return { result: false, message: '请输入正确的手机号', type: 'error' }
      }
      return true
    }
  },
  { min: 11, message: '请输入正确的手机号', type: 'error' },
  { max: 11, message: '请输入正确的手机号', type: 'error' }
]
```

**优点**：
- ✅ 非必填字段允许为空，但填写时校验格式
- ✅ 使用 `validator` 自定义校验
- ✅ `min`/`max` 双重保障

---

## 四、前端表格设计模式审计

### 4.1 表格组件统计

| 组件 | 数量 | 文件数 | 评分 |
|---|---|---|---|
| `TableList.vue` | 15+ | 15+ | ⭐⭐⭐ |
| `t-table` 直接使用 | 80+ | 60+ | ⭐⭐⭐⭐ |

### 4.2 TableList 组件重复问题

**问题**：`TableList.vue` 在 15+ 个文件中重复定义，功能高度相似：

| 功能 | 重复实现 |
|---|---|
| 分页逻辑 | 15+ |
| 搜索表单 | 10+ |
| 新增/编辑/删除 | 15+ |
| 数据加载状态 | 10+ |

**建议**：抽取通用 `TableList` 组件到 `czriComponents/`，通过配置化支持不同场景。

### 4.3 表格操作列设计

**操作列模式**：

```vue
<!-- 标准操作列 -->
<template #action="{ row }">
  <t-button theme="primary" @click="handleEdit(row)">编辑</t-button>
  <t-button theme="danger" @click="handleDelete(row)">删除</t-button>
  <t-button v-if="row.status === 0" @click="handleEnable(row)">启用</t-button>
  <t-button v-if="row.status === 1" @click="handleDisable(row)">禁用</t-button>
</template>
```

**问题**：
- 操作列逻辑分散在各个页面
- 权限控制使用 `v-if` 硬编码，不够灵活

---

## 五、前端权限控制实现审计

### 5.1 按钮级权限实现

**实现方式**：`utils/permission.ts`

```typescript
export const hasRole = {
  install: (app: any) => {
    app.directive('hasRole', {
      mounted(el: any, binding: any) => {
        const roles = []
        const routeStore = useUserStore()
        routeStore.routeNewButton.forEach((ele) => {
          roles.push(ele.name)
        })
        const value = binding.value
        const flag = value.filter((v: any) => {
          return roles.indexOf(v) !== -1
        })
        if (flag.length <= 0) {
          if (!el.parentNode) {
            el.style.display = 'none'
          } else {
            el.parentNode.removeChild(el)  // ← 直接移除 DOM
          }
        }
      }
    })
  }
}
```

**使用示例**：

```vue
<button v-hasRole="['新增']" class="bt wt-120" @click="handleBulid()">
  新增
</button>
<button v-hasRole="['删除']" class="bt wt-120" @click="handleClickDelete(row)">
  删除
</button>
<button v-hasRole="['编辑']" class="bt wt-120" @click="handleSetupContract(row)">
  编辑
</button>
<button v-hasRole="['禁用']" class="bt wt-120" @click="handleDisable(row)">
  禁用
</button>
```

**设计亮点**：
- ✅ 自定义指令 `v-hasRole` 实现按钮级权限
- ✅ 支持多个权限码（数组形式）
- ✅ 无权限时直接移除 DOM（安全性高）

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **权限码硬编码在模板中** | 抽取为常量 `PERMISSIONS = { ADD: '新增', EDIT: '编辑' }` |
| 2 | **无权限提示** | 添加 Tooltip 提示"无权限" |
| 3 | **不支持逻辑与/或** | 扩展指令支持 `v-hasRole:all` 和 `v-hasRole:any` |

### 5.2 路由级权限

**实现方式**：`permission.ts`（路由守卫）+ `store/modules/permission.ts`（动态路由）

**流程**：
1. 用户登录后获取菜单树（`/resource/menus`）
2. 菜单树存入 `permissionStore.dynamic`
3. 路由守卫调用 `initRoutes()` 过滤本地路由
4. 无权限路由通过 `router.removeRoute()` 移除

**设计亮点**：
- ✅ 后端菜单驱动前端路由
- ✅ 动态移除无权限路由

---

## 六、前端错误处理机制审计

### 6.1 错误处理模式统计

| 模式 | 使用次数 | 文件数 | 评分 |
|---|---|---|---|
| `try/catch + MessagePlugin` | 50+ | 40+ | ⭐⭐⭐⭐ |
| 无错误处理（依赖拦截器） | 100+ | 60+ | ⭐⭐⭐ |
| `catch` 仅打印日志 | 10+ | 8+ | ⭐⭐ |
| 全局错误边界 | 0 | 0 | ⭐ |

### 6.2 错误处理优秀示例

**文件**：`order/order/index.vue`

```typescript
const fetchData = async (val) => {
  dataLoading.value = true
  try {
    const res: any = await getOrderList(val)
    listData.value = res.data.list
    pagination.value.total = res.data.total
  } catch (error) {
    MessagePlugin.error('获取数据失败，请稍后重试')
  } finally {
    dataLoading.value = false
  }
}
```

**优点**：
- ✅ try/catch/finally 完整
- ✅ 错误提示用户友好
- ✅ loading 状态正确管理

### 6.3 错误处理问题

| # |问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **错误信息过于笼统** | 多个文件 | 显示后端返回的具体错误 |
| 2 | **无错误上报** | 全局 | 接入 Sentry/ARMS |
| 3 | **无错误边界** | 全局 | 添加 Vue ErrorBoundary 组件 |
| 4 | **网络错误无重试** | 全局 | 网络错误自动重试 |

---

## 七、请求并发控制审计

### 7.1 请求取消机制

**实现方式**：`utils/request/AxiosCancel.ts`

```typescript
export class AxiosCanceler {
  // 添加请求到 pending Map
  addPending(config: AxiosRequestConfig) {
    const url = getPendingUrl(config)
    this.pendingMap.set(url, config)
  }
  
  // 移除 pending 中的请求
  removePending(config: AxiosRequestConfig) {
    const url = getPendingUrl(config)
    if (this.pendingMap.has(url)) {
      this.pendingMap.delete(url)
    }
  }
  
  // 取消所有 pending 请求
  removeAllPending() {
    this.pendingMap.forEach((config) => {
      const controller = this.controllerMap.get(getPendingUrl(config))
      controller?.abort()
    })
    this.pendingMap.clear()
  }
}
```

**设计亮点**：
- ✅ 支持请求去重（`ignoreRepeatRequest`）
- ✅ 路由切换时自动取消 pending 请求

### 7.2 并发 401 处理

**问题**：多个接口同时返回 401 时，会触发多次跳转登录。

**修复**：使用 `redirectingToLogin` 和 `requestRedirecting` 标志去重。

**问题**：
- 两个标志分散在不同文件（`Axios.ts` 和 `index.ts`）
- 建议使用单一标志统一管理

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | URL 参数未编码（37 处字符串拼接） | `checkin.ts`, `serve.ts`, `leave.ts`, `synergy.ts` 等 10 个文件 | URL 解析错误、XSS |
| ⚠️ P2 | DialogForm/DialogFrom 命名不一致 | 18 个文件 | 混淆开发者 |
| ⚠️ P2 | API 函数参数类型缺失 | `api/*.ts` | 类型不安全 |
| ⚠️ P2 | TableList 组件重复 15+ 份 | `pages/*/components/` | 维护困难 |
| ⚠️ P2 | 重试机制 401/403 也会重试 | `utils/request/index.ts` | 无意义重试 |
| ⚠️ P2 | PUT/PATCH 响应直接返回 res | `utils/request/index.ts:25-27` | 调用方无法获取 data |
| ⚠️ P2 | 并发去重标志分散 | `Axios.ts`, `index.ts` | 维护困难 |
| ⚠️ P2 | localStorage 读取未缓存 | `utils/request/index.ts:128` | 性能损耗 |
| ⚠️ P2 | 按钮权限码硬编码 | 多个文件 | 维护困难 |
| ⚠️ P2 | 无错误边界组件 | 全局 | 组件渲染错误无法捕获 |
| ⚠️ P2 | SearchForm/TableList 组件重复 15+ 份 | `pages/*/components/` | 维护困难 |
| — | Axios 封装结构清晰 | `utils/request/` | ✅ 职责明确 |
| — | 拦截器设计完善 | `utils/request/index.ts` | ✅ Token 校验、重试、数据解包 |
| — | 按钮级权限实现安全 | `utils/permission.ts` | ✅ 直接移除 DOM |
| — | 动态路由过滤安全 | `store/modules/permission.ts` | ✅ 后端菜单驱动 |
| — | 请求取消机制完善 | `utils/request/AxiosCancel.ts` | ✅ 路由切换自动取消 |

### 8.2 API 与数据流检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **Axios 封装** | ✅ 通过 | 结构清晰、功能完善 |
| **拦截器设计** | ✅ 通过 | Token 校验、重试、数据解包 |
| **API 类型安全** | ⚠️ 部分 | 部分函数参数类型缺失 |
| **URL 编码** | ❌ 失败 | 37 处未编码 |
| **表单设计** | ⚠️ 部分 | 命名不一致、验证触发混用 |
| **表格设计** | ⚠️ 部分 | 组件重复 15+ 份 |
| **按钮权限** | ✅ 通过 | 自定义指令实现 |
| **路由权限** | ✅ 通过 | 动态路由过滤 |
| **错误处理** | ⚠️ 部分 | 无错误边界、无上报 |
| **请求并发** | ✅ 通过 | 取消机制、401 去重 |

---

## 九、API 与数据流优化建议

### 9.1 立即（部署前必须）

- [ ] **修复 URL 参数编码**：37 处字符串拼接改为 `params` 对象或 `encodeURIComponent`
- [ ] **统一 DialogForm 命名**：全部改为 `DialogForm.vue`
- [ ] **修复重试机制**：401/403 不重试
- [ ] **修复 PUT/PATCH 响应**：返回 `res.data` 而非 `res`

### 9.2 短期（1-2 周）

- [ ] **补充 API 类型定义**：为所有 API 函数添加参数和返回类型
- [ ] **统一并发去重标志**：合并 `redirectingToLogin` 和 `requestRedirecting`
- [ ] **优化 localStorage 读取**：从 Pinia Store 读取 token
- [ ] **抽取通用 TableList 组件**：移至 `czriComponents/`

### 9.3 中期（1-2 月）

- [ ] **添加错误边界组件**：捕获组件渲染错误
- [ ] **接入错误监控**：Sentry 或 ARMS
- [ ] **抽取通用 SearchForm 组件**：统一搜索表单逻辑
- [ ] **优化重试策略**：添加指数退避

### 9.4 长期（2-3 月）

- [ ] **API 文档自动化**：从 TypeScript 类型生成 API 文档
- [ ] **请求性能监控**：统计请求耗时、成功率
- [ ] **前端错误监控**：接入 Sentry/ARMS
- [ ] **统一权限码管理**：抽取为常量

---

## 十、附录：API 最佳实践示例

### 10.1 标准 API 定义

```typescript
// api/order.ts
import { request } from '@/utils/request'
import type { PageQuery, PageResult, OrderList } from '@/api/model/orderModel'

// ✅ 标准 API 定义
export function getOrderList(params: PageQuery): Promise<PageResult<OrderList>> {
  return request.get<PageResult<OrderList>>({
    url: '/orders/search',
    params  // ← 使用 params 对象，自动编码
  })
}

export function orderCancel(params: { orderId: number; reason: string }): Promise<void> {
  return request.post<void>({
    url: `/orders/${params.orderId}/cancel`,
    params: { reason: params.reason }  // ← 使用 params 对象
  })
}
```

### 10.2 标准表单验证

```typescript
// constants/validators.ts
export const PHONE_REGEX = /^1[3-9]\d{9}$/
export const EMAIL_REGEX = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/

export const phoneRule = {
  validator: (val: string) => {
    if (!val) return true
    if (!PHONE_REGEX.test(val)) {
      return { result: false, message: '请输入正确的手机号', type: 'error' }
    }
    return true
  },
  trigger: 'blur'
}
```

### 10.3 标准错误处理

```typescript
// utils/errorHandler.ts
import { MessagePlugin } from 'tdesign-vue-next'

export function handleApiError(error: any, defaultMessage = '操作失败') {
  const message = error?.response?.data?.msg || error?.message || defaultMessage
  MessagePlugin.error(message)
  // 可选：上报到 Sentry
  // Sentry.captureException(error)
  throw error
}

// 使用示例
const fetchData = async () => {
  try {
    const res = await getOrderList(params)
    return res
  } catch (error) {
    handleApiError(error, '获取订单列表失败')
  }
}
```

---

_本轮审查方式：Axios 封装全量审计 + API 层 272 个函数扫描 + URL 参数编码问题统计（37 处）+ 表单组件命名一致性审计（18 个文件）+ 表格组件重复统计（15+ 份）+ 按钮级权限实现分析 + 错误处理模式统计 + 请求并发控制审计。_
