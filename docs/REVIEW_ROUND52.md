# 第五十二轮审查结果（前端性能优化深度审查 + WebSocket 健康检查 + 深拷贝优化）

> 本轮重点：路由懒加载覆盖率、图片懒加载、代码分割配置、骨架屏、WebSocket 连接管理与健康检查、深拷贝优化（structuredClone）、localStorage 使用安全。

---

## 一、路由懒加载覆盖率审计

### 1.1 路由配置概览

**文件**：`src/router/index.ts`（89行）

**路由加载方式**：

```typescript
// 自动导入modules文件夹下所有ts文件
const modules = import.meta.globEager('./modules/**/*.ts')
```

**固定路由**：

```typescript
const defaultRouterList: Array<RouteRecordRaw> = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/pages/login/index.vue')  // ✅ 懒加载
  },
  {
    path: '/',
    redirect: '/dashboard/base'
  },
  {
    path: '/:w+',
    name: '404Page',
    redirect: '/result/404'
  }
]
```

### 1.2 路由懒加载覆盖率

**Grep 扫描结果**：所有动态路由均使用 `() => import('@/pages/...')` 懒加载语法。

| 模块 | 路由数 | 懒加载 | 覆盖率 |
|---|---|---|---|
| dashboard | 2 | ✅ | 100% |
| appointment | 2 | ✅ | 100% |
| enterQuit | 6 | ✅ | 100% |
| synergy | 3 | ✅ | 100% |
| liveIn | 7 | ✅ | 100% |
| serve | 6 | ✅ | 100% |
| dining | 3 | ✅ | 100% |
| intelligence | 4 | ✅ | 100% |
| financing | 4 | ✅ | 100% |
| permission | 5 | ✅ | 100% |
| order | 2 | ✅ | 100% |
| video | 1 | ✅ | 100% |
| ai | 2 | ✅ | 100% |
| monitor | 1 | ✅ | 100% |
| client | 1 | ✅ | 100% |
| **合计** | **49+** | **✅** | **100%** |

### 1.3 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **路由懒加载 100%** | 所有路由均使用 `() => import()` 语法，首屏加载仅需加载必要代码 |
| 2 | **自动导入路由模块** | 使用 `import.meta.globEager('./modules/**/*.ts')` 自动发现路由，无需手动注册 |

### 1.4 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **`import.meta.globEager` 已弃用** | Vite 5+ 兼容性 | 改用 `import.meta.glob('./modules/**/*.ts', { eager: true })` |
| 2 | **404 路由使用 `/:w+`** | 多级路径无法匹配 | 改为 `/:pathMatch(.*)*` |

---

## 二、代码分割配置审计

### 2.1 Vite 构建配置

**文件**：`vite.config.ts`（84行）

**代码分割配置**：

```typescript
// 修改点：新增构建产物分包，解决原先单 chunk 体积过大（约 1.69MB）导致的首屏加载慢、
// 无法利用浏览器缓存等问题。将 echarts 单独拆包，其余第三方依赖归入 vendor，
// 业务代码保持独立，提升缓存命中率与加载性能。
build: {
  rollupOptions: {
    output: {
      manualChunks(id: string) {
        if (id.includes('node_modules')) {
          if (id.includes('echarts') || id.includes('zrender')) {
            return 'echarts'
          }
          return 'vendor'
        }
      }
    }
  }
}
```

### 2.2 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **echarts 单独拆包** | echarts 体积大（约 1MB），单独拆包后不影响 vendor 缓存 |
| 2 | **vendor 分包** | 第三方依赖单独打包，业务代码变更不影响 vendor 缓存 |
| 3 | **mock 生产关闭** | `prodEnabled: false` 防止 mock 服务打进生产包 |

### 2.3 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **未配置业务代码分割** | 业务代码仍可能过大 | 考虑按模块拆分（如 `pages/dashboard`、`pages/permission`） |
| 2 | **未配置 CSS 代码分割** | CSS 全部打包在一起 | 配置 `cssCodeSplit: true` |

---

## 三、图片懒加载审计

### 3.1 图片懒加载覆盖率

**Grep 扫描结果**：`loading="lazy"` 和 `lazy-load` 均无匹配。

**结论**：项目 **未使用图片懒加载**。

### 3.2 图片使用场景

| 场景 | 组件 | 数量 |
|---|---|---|
| 表格缩略图 | `t-image-viewer`（表格内） | 8+ 处 |
| 表单图片 | `t-upload` 预览 | 10+ 处 |
| 详情页图片 | `t-image-viewer`（详情） | 5+ 处 |
| 静态资源 | `src/assets/` | 20+ 张 |

### 3.3 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **图片无懒加载** | 首屏加载慢、流量浪费 | 表格外图片添加 `loading="lazy"` |
| 2 | **大尺寸图片未压缩** | 加载慢 | 使用 WebP 格式 + CDN 图片处理 |

---

## 四、骨架屏审计

### 4.1 骨架屏覆盖率

**Grep 扫描结果**：`t-skeleton` 和 `Skeleton` 均无匹配。

**结论**：项目 **未使用骨架屏**。

### 4.2 加载状态现状

| 模式 | 使用位置 | 说明 |
|---|---|---|
| `t-loading` | 表格、按钮 | ✅ 标准 loading |
| `dataLoading` | 表格加载 | ✅ 表格级 loading |
| `loadSt` | 登录按钮 | ✅ 按钮级 loading |

### 4.3 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无骨架屏组件** | 加载体验差（白屏 → 突然显示内容） | 引入 TDesign `t-skeleton` 或自定义骨架屏 |

---

## 五、WebSocket 连接管理与健康检查审计

### 5.1 WebSocket 实现

**文件**：`src/pages/liveIn/bed/smartBed/index.vue`

**关键代码**：

```typescript
const socket = ref(null)

onUnmounted(() => {
  clearInterval(timerId.value)
  // 修改点：组件卸载时关闭 WebSocket，原实现仅 clearInterval，socket 连接泄漏导致资源不释放
  if (socket.value) {
    socket.value.close()
    socket.value = null
  }
})

onMounted(() => {
  const clientId = Math.random().toString(36).substr(2)
  // 修改点：import.meta.env 类型未声明 VITE_APP_SOCKET_URL（全局 env.d.ts 合并未生效），桥接 any 访问
  socket.value = new WebSocket(
    `${(import.meta.env as any).VITE_APP_SOCKET_URL}/ws/${clientId}`
  )
  socket.value.onmessage = (event) => {
    userStore.setUnusualFloorId(event.data)
  }
})
```

### 5.2 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **组件卸载时关闭 WebSocket** | 修复原实现 socket 连接泄漏问题 |
| 2 | **随机 clientId** | `Math.random().toString(36).substr(2)` 生成唯一标识 |
| 3 | **消息处理** | 通过 Pinia Store 更新异常楼层状态 |

### 5.3 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **WebSocket 无心跳检测** | 死连接无法检测 | 添加定时 ping/pong 心跳机制（每 30 秒） |
| 2 | **WebSocket 无重连机制** | 断线后无法恢复 | 添加断线自动重连（指数退避） |
| 3 | **clientId 随机性不足** | 可能重复 | 使用 UUID 或时间戳+随机数 |
| 4 | **WebSocket 无错误处理** | 连接失败无提示 | 添加 `onerror` 事件处理 |
| 5 | **WebSocket 无连接超时** | 连接超时无提示 | 添加连接超时检测 |
| 6 | **import.meta.env 桥接 any** | 类型不安全 | 声明 `VITE_APP_SOCKET_URL` 类型到 `env.d.ts` |

---

## 六、深拷贝优化审计

### 6.1 structuredClone 采用情况

**Grep 扫描结果**：

| 文件 | 行数 | 优化状态 |
|---|---|---|
| `src/utils/request/Axios.ts` | 212-216 | ✅ 已优化（structuredClone + 降级） |
| `src/utils/index.ts` | 336-340 | ✅ 已优化（structuredClone + 降级） |
| `src/pages/permission/menu/index.vue` | 261, 275, 282 | ✅ 已优化（对象展开替代） |
| 其他 15+ 个文件 | - | ❌ 仍使用 JSON.parse(JSON.stringify()) |

### 6.2 仍使用 JSON.parse(JSON.stringify()) 的位置

| 文件 | 行数 | 场景 |
|---|---|---|
| `src/czriComponents/dropList/index.vue` | 100 | 表单数据拷贝 |
| `src/czriComponents/dropList/components/DialogForm.vue` | 126 | 表单数据拷贝 |
| `src/czriComponents/treeList/index.vue` | 102 | 表单数据拷贝 |
| `src/czriComponents/treeList/components/DialogForm.vue` | 129 | 表单数据拷贝 |
| `src/czriComponents/tabList/index.vue` | 100 | 表单数据拷贝 |
| `src/czriComponents/tabList/components/DialogForm.vue` | 131 | 表单数据拷贝 |
| `src/pages/permission/dept/index.vue` | 248 | 表单数据拷贝 |
| `src/pages/permission/user/index.vue` | 281 | 表单数据拷贝 |
| `src/pages/permission/dept/components/DialogForm.vue` | 260 | 表单数据拷贝 |
| `src/pages/permission/role/components/DialogForm.vue` | 158 | 表单数据拷贝 |
| `src/pages/permission/post/index.vue` | 277 | 表单数据拷贝 |
| `src/pages/liveIn/bed/houseType/components/AddFloor.vue` | 170 | 楼层信息拷贝 |

### 6.3 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **核心工具函数已优化** | `utils/index.ts` 和 `utils/request/Axios.ts` 已使用 structuredClone |
| 2 | **降级方案** | 不支持 structuredClone 的浏览器使用 JSON 方法降级 |

### 6.4 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **12+ 处仍使用 JSON.parse(JSON.stringify())** | 性能差、不支持 Date/Map/Set 等类型 | 统一使用 structuredClone 或 cloneDeep |

---

## 七、localStorage 使用安全审计

### 7.1 localStorage 使用位置

| 文件 | 行数 | 存储内容 | 敏感度 |
|---|---|---|---|
| `src/utils/request/index.ts` | 128 | `user`（token、userInfo） | 🔴 高 |
| `src/pages/login/Login.vue` | 99, 114, 163 | `userdata`（username、checkbox） | 🟢 低（已移除密码） |

### 7.2 token 过期校验

**文件**：`src/utils/request/index.ts:132-142`

```typescript
if (user && user.tokenExpireAt && Date.now() > user.tokenExpireAt) {
  localStorage.removeItem('user')
  if (!requestRedirecting) {
    requestRedirecting = true
    router.push('/login')
    setTimeout(() => {
      requestRedirecting = false
    }, 1500)
  }
  throw new Error('token expired')
}
```

### 7.3 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **token 过期校验** | 前端主动校验 token 过期，避免无效请求 |
| 2 | **并发跳转去重** | `requestRedirecting` 标志防止并发跳转导致 NavigationDuplicated 告警 |
| 3 | **自动登录禁止缓存密码** | Login.vue 仅缓存 username+checkbox，不缓存明文密码 |

### 7.4 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **token 明文存储在 localStorage** | XSS 可窃取 token | 加密存储或使用 HttpOnly Cookie |
| 2 | **localStorage 读取未缓存** | 每次请求都读取 localStorage | 从 Pinia Store 读取 token |

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | `import.meta.globEager` 已弃用 | `src/router/index.ts` | Vite 5+ 兼容性 |
| ⚠️ P2 | 404 路由使用 `/:w+` | `src/router/index.ts` | 多级路径无法匹配 |
| ⚠️ P2 | 图片无懒加载 | 全局 | 首屏加载慢、流量浪费 |
| ⚠️ P2 | 无骨架屏组件 | 全局 | 加载体验差 |
| ⚠️ P2 | WebSocket 无心跳检测 | `smartBed/index.vue` | 死连接无法检测 |
| ⚠️ P2 | WebSocket 无重连机制 | `smartBed/index.vue` | 断线后无法恢复 |
| ⚠️ P2 | WebSocket clientId 随机性不足 | `smartBed/index.vue` | 可能重复 |
| ⚠️ P2 | WebSocket 无错误处理 | `smartBed/index.vue` | 连接失败无提示 |
| ⚠️ P2 | 12+ 处仍使用 JSON.parse(JSON.stringify()) | 多个文件 | 性能差、不支持复杂类型 |
| ⚠️ P2 | token 明文存储在 localStorage | `utils/request/index.ts` | XSS 可窃取 |
| ✅ 通过 | 路由懒加载 100% | 全局 | ✅ 首屏性能优秀 |
| ✅ 通过 | echarts/vendor 代码分割 | `vite.config.ts` | ✅ 缓存命中率高 |
| ✅ 通过 | 组件卸载时关闭 WebSocket | `smartBed/index.vue` | ✅ 防止连接泄漏 |
| ✅ 通过 | token 过期校验 | `utils/request/index.ts` | ✅ 前端主动校验 |
| ✅ 通过 | 并发跳转去重 | `utils/request/index.ts` | ✅ 防止 NavigationDuplicated |

### 8.2 性能优化检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **路由懒加载** | ✅ 通过 | 100% 懒加载 |
| **代码分割** | ✅ 通过 | echarts + vendor 分包 |
| **图片懒加载** | ❌ 缺失 | 未使用 |
| **骨架屏** | ❌ 缺失 | 未使用 |
| **WebSocket 心跳** | ❌ 缺失 | 无心跳检测 |
| **WebSocket 重连** | ❌ 缺失 | 无重连机制 |
| **深拷贝优化** | ⚠️ 部分 | 核心已优化，12+ 处仍使用 JSON 方法 |
| **localStorage 安全** | ⚠️ 部分 | token 明文存储 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **WebSocket 添加心跳检测**：每 30 秒 ping/pong，防止死连接
- [ ] **WebSocket 添加重连机制**：断线后指数退避重连（1s → 2s → 4s → 8s）
- [ ] **WebSocket 添加错误处理**：`onerror` 事件处理连接失败

### 9.2 短期（1-2 周）

- [ ] **修复 `import.meta.globEager`**：改用 `import.meta.glob('./modules/**/*.ts', { eager: true })`
- [ ] **修复 404 路由**：`/:w+` 改为 `/:pathMatch(.*)*`
- [ ] **统一深拷贝**：12+ 处 JSON 方法改为 structuredClone 或 cloneDeep
- [ ] **token 加密存储**：localStorage 中的 token 加密存储

### 9.3 中期（1-2 月）

- [ ] **添加图片懒加载**：表格外图片添加 `loading="lazy"`
- [ ] **引入骨架屏**：使用 TDesign `t-skeleton` 或自定义骨架屏
- [ ] **WebSocket clientId 使用 UUID**：`Math.random()` 改为 `crypto.randomUUID()`

### 9.4 长期（2-3 月）

- [ ] **业务代码分割**：按模块拆分业务代码 chunk
- [ ] **CSS 代码分割**：配置 `cssCodeSplit: true`
- [ ] **WebSocket 封装为 composable**：`useWebSocket` 统一心跳、重连、错误处理

---

## 十、附录：WebSocket 最佳实践

### 10.1 推荐的 WebSocket 封装

```typescript
// useWebSocket.ts
export function useWebSocket(url: string, options = {}) {
  const socket = ref<WebSocket | null>(null)
  const isConnected = ref(false)
  let heartbeatTimer: number | null = null
  let reconnectAttempts = 0
  const maxReconnectAttempts = 5

  const connect = () => {
    socket.value = new WebSocket(url)
    
    socket.value.onopen = () => {
      isConnected.value = true
      reconnectAttempts = 0
      startHeartbeat()
    }
    
    socket.value.onmessage = (event) => {
      // 处理消息
    }
    
    socket.value.onerror = (error) => {
      console.error('WebSocket error:', error)
    }
    
    socket.value.onclose = () => {
      isConnected.value = false
      stopHeartbeat()
      if (reconnectAttempts < maxReconnectAttempts) {
        const delay = Math.pow(2, reconnectAttempts) * 1000
        setTimeout(connect, delay)
        reconnectAttempts++
      }
    }
  }
  
  const startHeartbeat = () => {
    heartbeatTimer = window.setInterval(() => {
      if (socket.value?.readyState === WebSocket.OPEN) {
        socket.value.send(JSON.stringify({ type: 'ping' }))
      }
    }, 30000)
  }
  
  const stopHeartbeat = () => {
    if (heartbeatTimer) {
      clearInterval(heartbeatTimer)
      heartbeatTimer = null
    }
  }
  
  const disconnect = () => {
    stopHeartbeat()
    socket.value?.close()
    socket.value = null
  }
  
  return { socket, isConnected, connect, disconnect }
}
```

---

_本轮审查方式：路由懒加载覆盖率扫描（49+ 路由）、代码分割配置审计、图片懒加载扫描、骨架屏扫描、WebSocket 连接管理深度审计（smartBed/index.vue 134 行全量审计）、深拷贝优化统计（15+ 处）、localStorage 使用安全审计。_
