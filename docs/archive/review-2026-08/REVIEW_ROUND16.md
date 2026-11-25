# 第十六轮审查结果（前端内存泄漏 + 声明式安全缺失 + 功能完整性审计 + 事务边界复查 + BaseController 设计）

> 本轮重点：前端资源清理完整性（WebSocket/事件监听器/定时器）、声明式安全注解审计、导出导入/限流/CORS 功能完整性、BaseController 公共方法设计、事务注解一致性复查、前端 API URL 参数编码复查。

---

## 一、前端内存泄漏审计（⚠️ 发现新问题）

### 1.1 smartBed WebSocket 泄漏（P1，已确认）

**文件**：`liveIn/bed/smartBed/index.vue:54-80`

```typescript
// onMounted 中创建 WebSocket
onMounted(() => {
  // ...
  socket.value = new WebSocket(
    `${(import.meta.env as any).VITE_APP_SOCKET_URL}/ws/${clientId}`
  )
  socket.value.onmessage = (event) => {
    userStore.setUnusualFloorId(event.data)
  }
})

// onUnmounted 仅清理定时器，未关闭 WebSocket
onUnmounted(() => {
  clearInterval(timerId.value)  // ← 只清理了定时器
})
```

**问题**：WebSocket 连接在组件销毁时未关闭，导致：
- 连接泄漏
- 内存泄漏
- Vue 响应式更新已销毁组件（onmessage 回调仍在执行）

**修复建议**：
```typescript
onUnmounted(() => {
  clearInterval(timerId.value)
  if (socket.value) {
    socket.value.close()  // ← 关闭 WebSocket
    socket.value = null
  }
})
```

### 1.2 事件监听器泄漏（🆕 新发现，P2）

**文件 1**：`synergy/apply/details.vue:450`
**文件 2**：`enterQuit/enter/details.vue:419`

```typescript
// onMounted 中添加 scroll 事件
nextTick(() => {
  window.addEventListener('scroll', scrollToTop, true)
})
```

**问题**：
- 添加了全局 scroll 事件监听
- 但 `onUnmounted` 中没有移除
- 组件销毁后回调仍在执行，可能导致内存泄漏或访问已销毁的响应式数据

**修复建议**：
```typescript
onMounted(() => {
  nextTick(() => {
    window.addEventListener('scroll', scrollToTop, true)
  })
})

onUnmounted(() => {
  window.removeEventListener('scroll', scrollToTop, true)
})
```

### 1.3 定时器清理情况（✅ 良好）

| 文件 | 定时器类型 | onUnmounted 清理 | 评分 |
|---|---|---|---|
| `smartBed/index.vue` | setInterval | ✅ clearInterval | ⭐⭐⭐⭐ |
| `dashboard/.../TopPanel.vue` | 未使用 | — | ⭐⭐⭐⭐⭐ |
| `dashboard/.../OutputOverview.vue` | 未使用 | — | ⭐⭐⭐⭐⭐ |

### 1.4 事件监听器清理情况（✅ 良好）

| 文件 | 事件类型 | onUnmounted 清理 | 评分 |
|---|---|---|---|
| `dashboard/.../OutputOverview.vue` | resize | ✅ removeEventListener | ⭐⭐⭐⭐⭐ |
| `hooks/index.ts` | resize | ✅ removeEventListener | ⭐⭐⭐⭐⭐ |
| `hooks/event/useWindowSizeFn.ts` | resize | ✅ removeEventListener | ⭐⭐⭐⭐⭐ |
| `synergy/apply/details.vue` | scroll | ❌ 未清理 | ⭐⭐ |
| `enterQuit/enter/details.vue` | scroll | ❌ 未清理 | ⭐⭐ |

---

## 二、声明式安全注解审计（架构观察）

### 2.1 搜索结果

**搜索范围**：全项目 Java 文件

| 注解 | 搜索结果 |
|---|---|
| `@PreAuthorize` | 0 处 |
| `@PostAuthorize` | 0 处 |
| `@Secured` | 0 处 |
| `@RolesAllowed` | 0 处 |

### 2.2 项目安全策略

项目采用**编程式安全**而非声明式安全：

| 安全机制 | 实现位置 | 用途 |
|---|---|---|
| **DataScopeAuthHelper** | `zzyl-security` | 数据范围过滤（部门/用户级别） |
| **ElderOwnershipGuard** | `zzyl-security` | 老人归属校验（IDOR 防护） |
| **JwtAuthorizationManager** | `zzyl-security` | JWT 认证 |

**评估**：
- ✅ 功能等效，可精确控制
- ⚠️ 安全逻辑分散，不如声明式注解直观
- ⚠️ 容易遗漏检查（需开发者自觉调用）

**建议**：考虑在 C 端核心接口增加 `@PreAuthorize` 作为纵深防御

---

## 三、功能完整性审计

### 3.1 导出/导入功能（❌ 未实现）

**搜索结果**：未发现 Excel 导出导入相关代码

| 功能 | 状态 | 影响 |
|---|---|---|
| **Excel 导出** | ❌ 未实现 | 管理员无法导出数据离线分析 |
| **Excel 导入** | ❌ 未实现 | 批量数据录入需逐条手动输入 |
| **CSV 导出** | ❌ 未实现 | 无简单数据交换格式 |

**建议**：根据业务优先级实现导出功能（如账单、订单、老人档案）

### 3.2 限流机制（❌ 未实现）

**搜索结果**：未发现限流相关代码

| 限流类型 | 状态 | 影响 |
|---|---|---|
| **全局限流** | ❌ 未实现 | 无法防御 CC 攻击 |
| **接口级限流** | ❌ 未实现 | 高频接口（如设备数据上报）可能压垮系统 |
| **用户级限流** | ❌ 未实现 | 无法防御恶意用户 |

**建议**：
1. 使用 Redis + Lua 实现滑动窗口限流
2. 或引入 Sentinel / Resilience4j
3. 优先保护设备数据上报、登录等高频接口

### 3.3 CORS 配置（❌ 未显式配置）

**搜索结果**：未发现 `CorsFilter` / `@CrossOrigin` / `WebMvcConfigurer.addCorsMappings`

**现状**：
- 前端通过 Vite 代理转发 API 请求（开发环境）
- 生产环境需确认 Nginx 是否配置 CORS

**风险**：
- 如果生产环境 Nginx 未配置 CORS，跨域请求会失败
- 移动端（uniapp）直接请求后端时可能跨域

**建议**：
1. 在 Spring Boot 中显式配置 CORS（`CorsConfigurationSource`）
2. 或确保 Nginx 配置 `Access-Control-Allow-*` 头

### 3.4 通知系统（最小化实现）

**现状**：
- 仅在 `TradeJob` 中有通知调用
- 无独立的通知模块
- 无通知记录表

**建议**：根据业务需要实现站内信、短信或推送通知

---

## 四、BaseController 设计（✅ 良好）

### 4.1 公共方法清单

**文件**：`BaseController.java`

| 方法 | 用途 | 返回类型 |
|---|---|---|
| `toAjax(int rows)` | 根据影响行数返回成功/失败 | `ResponseResult` |
| `toAjax(boolean result)` | 根据布尔结果返回成功/失败 | `ResponseResult` |
| `success()` | 返回成功（无数据） | `ResponseResult` |
| `success(String message)` | 返回成功（带消息） | `ResponseResult` |
| `success(Object message)` | 返回成功（带数据） | `ResponseResult` |
| `success(Object data, String message)` | 返回成功（数据+消息） | `ResponseResult` |
| `error()` | 返回失败（无消息） | `ResponseResult` |
| `error(String message)` | 返回失败（带消息） | `ResponseResult` |

### 4.2 继承情况

| Controller | 继承 BaseController | 使用 toAjax |
|---|---|---|
| `BedController` | ✅ | ✅ |
| `DeviceController` | ✅ | ✅ |
| `FloorController` | ✅ | ✅ |
| `CustomerRoomTypeController` | ✅ | ✅ |
| `CustomerUserController` | ✅ | ✅ |
| `CustomerReservationController` | ✅ | ✅ |

**评估**：
- ✅ 统一响应格式
- ✅ 减少重复代码
- ⚠️ 部分 Controller 未继承（如 BillController、OrderController）

---

## 五、事务注解一致性复查

### 5.1 事务注解统计

| Service 实现类 | 事务方法数 | 有 rollbackFor | 无 rollbackFor |
|---|---|---|---|
| **BillServiceImpl** | 8 | 6 | 2（行 588、943） |
| **CheckInServiceImpl** | 7 | 4 | 3（行 80、333、370） |
| **BalanceServiceImpl** | 1 | 1 | 0 |
| **LeaveServiceImpl** | 6 | 6 | 0 |
| **UserServiceImpl** | 3 | 3 | 0 |
| **RoleServiceImpl** | 3 | 1 | 2（行 116、131） |
| **DeptServiceImpl** | 3 | 3 | 0 |

### 5.2 风险

`@Transactional` 默认只回滚 `RuntimeException`，若抛出 checked exception（如 IOException）不会回滚，可能导致数据不一致。

**修复建议**：统一为 `@Transactional(rollbackFor = Exception.class)`

---

## 六、前端 API URL 参数编码复查

### 6.1 问题代码清单

**checkin.ts（5 处）**
```typescript
// 行 67
url: `/checkIn/submit?id=${params.id}&message=${params.message}&taskId=${params.taskId}`

// 行 73
url: `/checkIn/reject?id=${params.id}&message=${params.message}&taskId=${params.taskId}`

// 行 79
url: `/checkIn?id=${params.id}&message=${params.message}&taskId=${params.taskId}`

// 行 85
url: `/checkIn/revocation?id=${params.id}&flowStatus=${params.flowStatus}&taskId=${params.taskId}`

// 行 91
url: `/checkIn/cancel?id=${params.id}&taskId=${params.taskId}`
```

**appointment.ts（1 处）**
```typescript
// 行 82
url: `/reservation/${params.id}/visit?time=${params.time}`
```

### 6.2 风险

- `message` 包含特殊字符（`&`、`#`、`?`、中文）时破坏 URL 结构
- 参数截断或解析错误

### 6.3 修复建议

```typescript
// 使用 params 对象（推荐）
export function checkInSubmit(params) {
  return request.put({
    url: `/checkIn/submit`,
    params  // ← 自动编码
  })
}

// 或手动编码
export function checkInSubmit(params) {
  const queryString = new URLSearchParams(params).toString()
  return request.put({
    url: `/checkIn/submit?${queryString}`
  })
}
```

---

## 七、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| P2 | 事件监听器泄漏（scroll 未移除） | `synergy/apply/details.vue:450`、`enterQuit/enter/details.vue:419` | 🆕 新发现 |
| P2 | 事务注解未指定 rollbackFor | BillServiceImpl:588,943 / CheckInServiceImpl:80,333,370 / RoleServiceImpl:116,131 | 复查确认 |
| P2 | checkin.ts 5 处 URL 参数未编码 | `checkin.ts:67,73,79,85,91` | 新发现 |
| P2 | appointment.ts 1 处 URL 参数未编码 | `appointment.ts:82` | 新发现 |
| — | 无 @PreAuthorize 声明式安全 | 全项目 | 架构观察 |
| — | 无导出导入功能 | 全项目 | 功能缺失 |
| — | 无限流机制 | 全项目 | 功能缺失 |
| — | 无 CORS 显式配置 | 全项目 | 功能缺失 |
| — | BaseController 设计良好 | `BaseController.java` | ✅ |
| — | 部分页面定时器/事件清理完善 | `OutputOverview.vue` 等 | ✅ |

---

## 八、十六轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 50 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码（20+ 处）、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码、定时任务框架混用、前端组件重复、错误处理模式不一致、try/finally 无 catch、表单无校验、dish_ids 违反 1NF、elder_name 冗余、设备数据 Hash 无 TTL、前端字典结构不一致、SQL 日志生产环境开启、事件监听器泄漏、checkin/appointment URL 参数未编码 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### 前端资源管理评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **WebSocket 清理** | ⭐⭐ | smartBed 未关闭 |
| **定时器清理** | ⭐⭐⭐⭐ | 大部分页面正确清理 |
| **事件监听器清理** | ⭐⭐⭐ | 2 处泄漏 |
| **内存泄漏风险** | ⭐⭐⭐ | 低风险，但需修复 |

### 功能完整性评估

| 维度 | 状态 | 说明 |
|---|---|---|
| **导出功能** | ❌ 缺失 | 需后续实现 |
| **导入功能** | ❌ 缺失 | 需后续实现 |
| **限流机制** | ❌ 缺失 | 需后续实现 |
| **CORS 配置** | ❌ 缺失 | 需确认 Nginx |
| **通知系统** | ⚠️ 最小化 | 仅 TradeJob |

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描前端资源清理、安全注解、事务注解、API URL 拼接。_
