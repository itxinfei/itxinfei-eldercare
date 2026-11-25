# 第二轮审查结果（前端实际文件验证 + 后端重复代码 + 安全配置）

> 本轮重点：验证 TASK_PROGRESS 中已记录的"遗留 P2"是否仍存在；扫描后端重复代码；核对 application.yml 密钥配置。

---

## 一、前端实际文件验证（zzyl-ui 管理端）

### 1.1 smartBed WebSocket 未关闭（P1，确认存在）

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/pages/liveIn/bed/smartBed/index.vue:54-56`

```ts
onUnmounted(() => {
  clearInterval(timerId.value)
})
```

**问题**：`onUnmounted` 仅清理了轮询定时器，但 `socket.value`（WebSocket 实例，第 75 行创建）从未调用 `close()`。组件销毁后 WebSocket 连接保持，造成：
- 服务端连接数泄漏
- 客户端持续收到 `onmessage` 并调用 `userStore.setUnusualFloorId`，触发已销毁组件的响应式更新（Vue 警告 / 内存泄漏）

**修复建议**：
```ts
onUnmounted(() => {
  clearInterval(timerId.value)
  if (socket.value) {
    socket.value.close()
    socket.value = null
  }
})
```

---

### 1.2 request/index.ts 重试逻辑失效（P1，确认存在）

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/utils/request/index.ts:173-198`

```ts
responseInterceptorsCatch: (error: any) => {
  ...
  return response   // ← 第 193 行：直接返回 error.response，未重试
  // return backoff.then(...)  ← 重试逻辑被注释掉（194-197 行）
}
```

**问题**：`requestOptions.retry` 配置（count: 3, delay: 1000）形同虚设。当请求失败时，拦截器直接返回错误响应对象而非重新发起请求，业务侧的 `.catch` 立即触发，重试配置完全无效。

**修复建议**：恢复被注释的 `backoff.then((config) => request.request(config))` 逻辑，或移除 `retry` 配置避免误导。

---

### 1.3 AI 助手仍显示"mock"模式（P2，确认存在）

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/pages/ai/assistant/index.vue:75`

```ts
const sourceText = ref('机构知识库（mock）')
```

**问题**：UI 副标题仍显示"mock"，给用户/测试人员造成"功能未真实接入"的误解。实际后端 `aiChat` 接口已接入（第 97 行调用 `aiChat`），但前端文案未更新。

**修复建议**：根据后端实际来源动态显示（如 `sourceText = data.source === 'dashscope' ? '大模型' : '机构知识库'`），或移除 mock 标识。

---

### 1.4 transformRequestHook 死代码（P2，与 TASK_PROGRESS 记录略有出入）

**文件**：`zzyl-ui/project-zhyl-admin-vue3-java/src/utils/request/index.ts:20-58`

实际阅读代码后发现：`transformRequestHook` **是被使用的** —— 它在第 21 行定义，通过 `transform` 对象传入 `VAxios`（第 215 行）。TASK_PROGRESS 中"死代码"的记录可能指的是旧版本或特定调用链。

**结论**：`transformRequestHook` 本身有效，但第 48 行 `if (code === 500) { return data }` 逻辑可疑 —— 500 错误时返回 data 而非抛错，业务侧无法区分"成功返回"和"服务器错误"。建议改为抛错或返回统一错误结构。

---

## 二、uniapp 小程序端验证

### 2.1 wx.login 应改为 uni.login（P2，确认存在）

**文件**：`zzyl-ui/project-zhyl-xcx-uniapp-java/pages/login/index.vue:75`

```ts
wx.login({
  success(res) { ... }
})
```

**问题**：使用微信原生 `wx.login` 而非 uni-app 封装的 `uni.login`。在 uni-app 跨平台编译（如编译到 H5/其他小程序）时 `wx` 对象可能未定义。当前虽仅运行于微信小程序，但违反 uni-app 最佳实践。

**修复建议**：改为 `uni.login({ provider: 'weixin', success(res) { ... } })`。

---

### 2.2 baseUrl localhost 硬编码（已修复 ✅）

**文件**：`zzyl-ui/project-zhyl-xcx-uniapp-java/utils/env.js:9`

```js
const DEFAULT_BASE_URL = 'https://your-domain.com/customer'  // 占位，需部署时替换
export function setBaseUrl(url) { ... }  // 动态写入入口已提供
```

**结论**：TASK_PROGRESS 中记录的"localhost 硬编码"已修复。当前使用占位域名 + `setBaseUrl` 动态配置机制，符合预期。

---

### 2.3 request.js 错误处理（已修复 ✅）

**文件**：`zzyl-ui/project-zhyl-xcx-uniapp-java/utils/request.js:42-89`

401 立即清 token 跳登录、500 恢复 toast 提示、先 handleError 再 reject，逻辑已修复。

---

## 三、后端重复代码确认

### 3.1 `getRecoreVo` 重复 2 处（P2）

| 文件 | 行号 |
|---|---|
| `zzyl-service/.../RetreatServiceImpl.java` | 230 |
| `zzyl-service/.../LeaveServiceImpl.java` | 177 |

**差异**：仅 `type` 字段不同（`AccraditationRecordConstant.RECORD_TYPE_RETREAT` vs `PendingTasksConstant.TASK_TYPE_LEAVE`），其余字段赋值完全一致（id / flowStatus / status / option / nextStep / nextAssignee / userId / realName / handleType / step）。

**修复建议**：抽取到 `RecoreVoFactory.create(type, business, user, status, option, step, nextStep, nextAssignee, handleType)` 静态方法。

---

### 3.2 `defaultStatus` 重复 2 处（P2）

| 文件 | 行号 |
|---|---|
| `zzyl-service/.../VideoDeviceServiceImpl.java` | 65 |
| `zzyl-service/.../AiKnowledgeServiceImpl.java` | 64 |

**问题**：两个 Service 各自定义了相同的 `private Integer defaultStatus(Integer status)` 方法（逻辑：status 为 null 时返回默认值）。

**修复建议**：抽取到 `StatusDefaultUtil.defaultStatus(Integer status, Integer defaultValue)` 工具类。

---

### 3.3 `convertToVO` / `convertToVOList` 重复 3+ 处（P2）

| 文件 | 行号 |
|---|---|
| `VisitServiceImpl` | 143, 150 |
| `RoomTypeServiceImpl` | 126 |
| `ReservationServiceImpl` | 202, 209 |

**问题**：每个 Service 各自实现 Entity → VO 的转换方法。字段映射逻辑分散，增加维护成本。

**修复建议**：使用 `BeanUtil.toBean` + 统一 `VoConverter` 工具类，或引入 MapStruct。

---

## 四、BigDecimal 精度处理（P2，遗留）

**文件**：
- `BillServiceImpl.java:188, 643, 794`
- `WechatCommonPayHandler.java:150`

```java
cost.divide(new BigDecimal(days), 60, BigDecimal.ROUND_HALF_UP)
```

**问题**：
1. 精度 60 位过高（金额通常保留 2-4 位），虽不影响正确性但增加计算开销。
2. 使用已弃用的 `BigDecimal.ROUND_HALF_UP` 常量（Java 9+ 推荐 `RoundingMode.HALF_UP`）。

**修复建议**：统一为 `divide(divisor, 4, RoundingMode.HALF_UP)`，并在 `BillAmountCalc` 中固化。

---

## 五、安全配置（application.yml 密钥）

### 5.1 明文密钥（P2，已记录但未修复）

**文件**：`zzyl-web/src/main/resources/application.yml`（已确认被 `.gitignore:40` 排除，未入库）

**明文密钥清单**：
- `jwt.base64-encoded-secret-key`（第 91 行）
- `oss.accessKeyId` / `accessKeySecret`（第 95-96 行）
- `wechat.appId` / `appSecret`（第 99-100 行）
- `aliyun.accessKeyId` / `accessKeySecret`（第 105-106 行）

**风险评估**：
- ✅ 未入库（.gitignore 排除）
- ⚠️ 本地文件明文存储，若机器被入侵或备份泄露则密钥暴露
- ⚠️ `application-example.yml` 使用 `${JWT_SECRET_KEY:}` 占位符，但实际 `application.yml` 直接硬编码

**修复建议**：
1. 部署时通过环境变量注入（`${JWT_SECRET_KEY}` 已在 example 中示范）
2. 本地开发使用 `.env.local`（加入 `.gitignore`）+ `dotenv` 加载
3. 定期轮换已泄露的密钥（OSS / 微信 / 阿里云）

### 5.2 JWT 密钥长度（P1，待部署验证）

**文件**：`application.yml:91`

```
base64-encoded-secret-key: <REDACTED>
```

**问题**：该值是 BCrypt 哈希（`$2a$10$...` 格式），不是原始密钥。`jjwt 0.11` 的 `hmacShaKeyFor` 要求：
- 若传入原始字符串，需 ≥ 32 字节（256 bit）
- 若传入 Base64 解码后的字节，需 ≥ 32 字节

当前配置语义不明确（BCrypt 哈希无法直接用作 HMAC 密钥），需确认：
1. `JwtUtil` 是否对该值做了 Base64 解码？
2. 解码后字节长度是否 ≥ 32？

**修复建议**：部署前运行 `JwtUtilTest` 验证，若抛出 `WeakKeyException` 则需更换为 ≥ 32 字节的随机密钥。

---

## 六、总结

| 级别 | 确认问题 | 文件 |
|---|---|---|
| P1 | smartBed WebSocket 未关闭（内存/连接泄漏） | smartBed/index.vue:54 |
| P1 | request 重试逻辑失效（retry 配置形同虚设） | request/index.ts:193 |
| P1 | JWT 密钥长度/格式待部署验证 | application.yml:91 |
| P2 | AI 助手 UI 仍显示"mock" | ai/assistant/index.vue:75 |
| P2 | uniapp wx.login 应改为 uni.login | login/index.vue:75 |
| P2 | getRecoreVo 重复 2 处 | RetreatServiceImpl / LeaveServiceImpl |
| P2 | defaultStatus 重复 2 处 | VideoDeviceServiceImpl / AiKnowledgeServiceImpl |
| P2 | convertToVO 重复 3+ 处 | Visit / RoomType / Reservation |
| P2 | BigDecimal.ROUND_HALF_UP 已弃用 | BillServiceImpl / WechatCommonPayHandler |
| P2 | application.yml 明文密钥（未入库但本地明文） | application.yml:91-106 |

**已修复验证**：
- ✅ uniapp baseUrl localhost → 动态 setBaseUrl
- ✅ uniapp request.js 401/500 错误处理
- ✅ 管理端 permission.ts 权限闭环

---

_本轮审查方式：main agent 直接读取代码 + Grep 批量扫描；未使用子 agent（避免 API 参数错误）。_
