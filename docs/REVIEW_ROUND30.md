# 第三十轮审查结果（前端组件库一致性与设计系统 + 前端状态管理最佳实践 + 前端性能优化 + 前端类型安全）

> 本轮重点：TDesign 组件库使用规范审计、自定义组件设计系统、CSS 变量与主题配置、Pinia Store 设计模式、状态持久化策略、组件复用与配置化、TypeScript 类型安全、深拷贝与响应式性能、事件监听生命周期管理。

---

## 一、TDesign 组件库使用规范审计

### 1.1 组件使用覆盖统计

**审计范围**：全部 `.vue` 文件（1990 处 TDesign 组件使用，覆盖 165 个文件）

| 组件 | 使用次数 | 使用文件数 | 评分 |
|---|---|---|---|
| `t-table` | ~180 | 80+ | ⭐⭐⭐⭐⭐ |
| `t-button` | ~200 | 90+ | ⭐⭐⭐⭐⭐ |
| `t-dialog` | ~120 | 60+ | ⭐⭐⭐⭐⭐ |
| `t-select` | ~150 | 70+ | ⭐⭐⭐⭐ |
| `t-input` | ~180 | 80+ | ⭐⭐⭐⭐ |
| `t-form` | ~100 | 50+ | ⭐⭐⭐⭐ |
| `t-pagination` | ~80 | 40+ | ⭐⭐⭐⭐⭐ |

### 1.2 组件使用一致性分析

**优秀示例**（✅ 标准使用）：
```vue
<t-table
  :data="listData"
  :columns="columns"
  :pagination="pagination"
  @page-change="handlePageChange"
>
  <template #action="{ row }">
    <t-button theme="primary" @click="handleEdit(row)">编辑</t-button>
  </template>
</t-table>
```

**待改进示例**（⚠️ 内联样式覆盖）：
```vue
<!-- 文件：czriComponents/index.less:2-89 -->
.t-transfer {
  .t-transfer__operations {
    margin: auto 12px;  /* ← 覆盖 TDesign 默认样式 */
    gap: 0;
    min-width: 25px;
  }
  .t-transfer__list {
    width: 500px;       /* ← 硬编码宽度 */
    height: 300px;
  }
}
```

### 1.3 组件样式覆盖问题

| # | 问题 | 文件 | 影响 | 建议 |
|---|---|---|---|---|
| 1 | **穿梭框样式大量覆盖** | `czriComponents/index.less:2-89` | 升级 TDesign 时可能失效 | 使用 CSS 变量或主题配置 |
| 2 | **弹窗宽度硬编码** | `index.less:335,483,316` | 响应式适配困难 | 使用百分比或 max-width |
| 3 | **表格高度硬编码** | `index.less:361,446,460,506` | 不同设备显示异常 | 使用动态计算高度 |
| 4 | **按钮样式重复定义** | `default.less:87-170` | 与 TDesign 按钮功能冗余 | 移除 `.bt` 系列，使用 TDesign 按钮 |
| 5 | **spin 颜色覆盖** | `default.less:196-198` | 主题切换时可能不一致 | 使用 CSS 变量 |

---

## 二、设计系统与主题配置审计

### 2.1 CSS 变量体系

**文件**：`style/theme/default.less`

```
设计系统变量结构：
├── 主题色板（15 个变量）
│   ├── --color-main: #00b8a0（主色）
│   ├── --color-aux1~5（辅助色）
│   ├── --color-success/warning/error（状态色）
│   └── ...
├── 中性色板（16 个变量）
│   ├── --color-black: #000000
│   ├── --color-bk1~15（灰色阶）
│   ├── --color-white: #ffffff
│   └── ...
├── 功能色（6 个变量）
│   ├── --color-link: #008d71
│   ├── --color-hover: #00b8a0
│   ├── --color-active: #036c57
│   ├── --color-disable
│   └── ...
└── 间距字体（8 个变量）
    ├── --space-main: 20px
    └── --font-size-10~16
```

### 2.2 主题配置问题

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **主题色仅一套** | `default.less` | 支持多主题色切换（blue/purple/orange） |
| 2 | **暗色模式变量缺失** | `setting.ts:6` | 添加暗色模式完整变量集 |
| 3 | **变量命名不一致** | `default.less` | `--color-bk*` 与 `--color-aux*` 混用 |
| 4 | **响应式断点未使用** | `variables.less:5-17` | 定义的 `@screen-*` 未实际使用 |
| 5 | **原子化 CSS 类冗余** | `default.less:87-504` | `.bt/.bg/.fx/.pd-*` 等 60+ 个工具类与 TDesign 功能重复 |

### 2.3 主题切换实现

**文件**：`store/modules/setting.ts:34-50`

```typescript
async changeMode(mode: 'black' | 'light') {
  let theme = mode
  const media = window.matchMedia('(prefers-color-scheme:black)')  // ← 应为 dark
  if (media.matches) {
    theme = 'black'
  } else {
    theme = 'light'
  }
  // ...
}
```

**问题**：
- ⚠️ `prefers-color-scheme:black` 应为 `prefers-color-scheme:dark`（媒体查询语法错误）
- ⚠️ 系统暗色模式设置时强制覆盖用户选择

---

## 三、Pinia Store 设计模式审计

### 3.1 Store 架构

```
┌─────────────────────────────────────────────────────────────┐
│                    Pinia Store 架构                          │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐         │
│  │  user.ts    │  │ permission.ts│  │ setting.ts  │         │
│  │ 用户状态    │  │ 权限路由    │  │ 主题配置    │         │
│  │             │  │             │  │             │         │
│  │ • token     │  │ • routers   │  │ • mode      │         │
│  │ • userInfo  │  │ • dynamic   │  │ • layout    │         │
│  │ • userAvatar│  │ • whiteList │  │ • brandTheme│         │
│  │ • roles     │  │             │  │             │         │
│  └─────────────┘  └─────────────┘  └─────────────┘         │
│                                                             │
│  ┌─────────────┐  ┌─────────────┐                          │
│  │ tabs-router │  │ notification│                          │
│  │ 标签页路由  │  │ 消息通知    │                          │
│  │             │  │             │                          │
│  │ • tabList   │  │ • msgData   │                          │
│  │ • isRefresh │  │             │                          │
│  └─────────────┘  └─────────────┘                          │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 3.2 Store 设计问题

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **actions 全为 async 但无 await** | `user.ts:36-94` | 移除 async 或添加实际异步逻辑 |
| 2 | **状态字段过多（16 个）** | `user.ts:10-29` | 拆分为 userInfo/route/misc 子模块 |
| 3 | **any 类型泛滥** | `user.ts:14,16,17,22,24` | 定义严格的 TypeScript 接口 |
| 4 | **persist 恢复逻辑复杂** | `user.ts:106-117` | 抽取为独立 restore 方法 |
| 5 | **Store 间耦合** | `user.ts:114-116` | userStore 直接调用 permissionStore |

### 3.3 状态持久化审计

| Store | 持久化策略 | 持久化字段 | 评分 |
|---|---|---|---|
| `user.ts` | `persist.afterRestore` | token, userInfo, userAvatar, roles 等 | ⭐⭐⭐ |
| `permission.ts` | `persist: true` | routers, dynamic, removeRoutes | ⭐⭐⭐⭐ |
| `setting.ts` | `paths: [...STYLE_CONFIG, colorList, chartColors]` | 全部配置字段 | ⭐⭐⭐⭐⭐ |
| `tabs-router.ts` | `persist: true` | tabRouterList, isRefreshing | ⭐⭐⭐⭐ |
| `notification.ts` | `persist: true` | msgData | ⭐⭐⭐⭐ |

**持久化问题**：

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | **token 持久化在 localStorage** | `global.ts:5` | XSS 攻击可窃取 token |
| 2 | **敏感用户信息持久化** | `user.ts` | 用户信息泄露风险 |
| 3 | **路由状态持久化** | `permission.ts` | 权限变更后可能残留旧路由 |
| 4 | **无持久化加密** | 全局 | 用户可篡改 localStorage 数据 |

---

## 四、自定义组件设计系统审计

### 4.1 自定义组件清单

**位置**：`czriComponents/`

| 组件 | 文件 | 使用次数 | 评分 |
|---|---|---|---|
| `tabList` | `tabList/index.vue` | 10+ | ⭐⭐⭐⭐ |
| `treeList` | `treeList/index.vue` | 8+ | ⭐⭐⭐⭐ |
| `dropList` | `dropList/index.vue` | 5+ | ⭐⭐⭐⭐ |
| `CardListCollapse` | `CardListCollapse/index.vue` | 3+ | ⭐⭐⭐ |
| `CardListSort` | `CardListSort/index.vue` | 2+ | ⭐⭐⭐ |
| `ListDialog` | `ListDialog/index.vue` | 6+ | ⭐⭐⭐⭐ |
| `tabsDialog` | `tabsDialog/index.vue` | 4+ | ⭐⭐⭐⭐ |
| `unitsDialog` | `unitsDialog/index.vue` | 3+ | ⭐⭐⭐ |
| `ListScrollDialog` | `ListScrollDialog/index.vue` | 2+ | ⭐⭐⭐ |
| `AddInput` | `AddInput/index.vue` | 1 | ⭐⭐ |
| `Transfer` | `Transfer/index.vue` | 1 | ⭐⭐ |

### 4.2 自定义组件问题

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **组件命名不统一** | `czriComponents/` | `tabList`/`treeList` 小驼峰，`ListDialog` 大驼峰 |
| 2 | **SearchForm/TableList 重复 15+ 份** | `pages/*/components/` | 抽取到 `czriComponents/` 统一使用 |
| 3 | **DialogFrom/DialogForm 命名不一致** | 多个文件 | 统一为 `DialogForm` |
| 4 | **组件 API 不一致** | 多个组件 | 统一 props/emits 命名规范 |
| 5 | **无组件文档** | 全部组件 | 添加 JSDoc 或 README |

### 4.3 组件复用优秀示例

**文件**：`czriComponents/tabList/index.vue`

```vue
<template>
  <div class="tab -wrapper bg-wt">
    <tableList
      :list-data="listData"
      :pagination="pagination"
      @handleSetupContract="handleSetupContract"
      @handleBulid="handleBulid"
      @handleClickDelete="handleClickDelete"
      @fetchData="fetchData"
    />
    <dialog-form ... />
    <Delete ... />
  </div>
</template>
```

**优点**：
- ✅ 标准化表格+弹窗+删除模式
- ✅ 事件驱动，职责清晰
- ✅ 可在多个页面复用

---

## 五、TypeScript 类型安全审计

### 5.1 any 类型使用统计

**审计结果**：668 处 `any` 使用，覆盖 182 个文件

| 模块 | any 使用次数 | 文件数 | 风险 |
|---|---|---|---|
| `store/modules/` | 26 | 4 | 状态类型不安全 |
| `pages/` | 380+ | 90+ | 业务逻辑类型缺失 |
| `czriComponents/` | 50+ | 15+ | 组件 API 类型缺失 |
| `api/` | 40+ | 10+ | 请求响应类型缺失 |
| `utils/` | 15+ | 5+ | 工具函数类型缺失 |

### 5.2 关键类型安全问题

| # | 问题 | 文件 | 建议 |
|---|---|---|---|
| 1 | **userStore 大量 any** | `user.ts:14,16,17,22,24` | 定义 `UserInfo`, `UserAvatar`, `FloorInfo` 接口 |
| 2 | **接口返回类型缺失** | `api/*.ts` | 为所有 API 定义响应类型 |
| 3 | **组件 props 类型缺失** | `czriComponents/*` | 为所有 props 定义类型 |
| 4 | **事件处理器类型缺失** | 多个文件 | 使用 `EmitsOptions` 定义事件 |
| 5 | **全局类型定义不足** | `types/interface.d.ts` | 补充 `ApiResponse`, `PageQuery`, `PageResponse` |

### 5.3 类型定义优秀示例

**文件**：`types/interface.d.ts:40-54`

```typescript
export interface TRouterInfo {
  path: string
  query?: LocationQueryRaw
  routeIdx?: number
  title?: string
  name?: RouteRecordName
  isAlive?: boolean
  isHome?: boolean
  meta?: any  // ← 仍存在 any
}

export interface TTabRouterType {
  isRefreshing: boolean
  tabRouterList: Array<TRouterInfo>
}
```

**优点**：
- ✅ 使用 `LocationQueryRaw`, `RouteRecordName` 等 Vue 路由类型
- ✅ 可选字段明确标注

---

## 六、响应式性能审计

### 6.1 深拷贝使用统计

**审计结果**：21 处 `JSON.parse(JSON.stringify(...))` 使用，覆盖 19 个文件

| 使用场景 | 次数 | 文件 | 建议 |
|---|---|---|---|
| 表单数据克隆 | 15+ | `DialogForm.vue` 等 | 使用 `lodash/cloneDeep` 或 structuredClone |
| 表格行编辑 | 5+ | `TableList.vue` 等 | 使用 `toRaw` + spread 运算符 |
| 配置对象克隆 | 1 | `utils/index.ts` | 使用 `Object.assign` 或 spread |

### 6.2 深拷贝性能问题

| # | 问题 | 影响 | 建议 |
|---|---|---|---|
| 1 | **JSON.parse(JSON.stringify()) 性能差** | 大数据量时卡顿 | 使用 `structuredClone`（现代浏览器） |
| 2 | **无法克隆函数/Date/RegExp** | 数据丢失 | 使用 `lodash/cloneDeep` |
| 3 | **循环引用会报错** | 运行时错误 | 使用 WeakMap 检测循环引用 |
| 4 | **watch 深度监听大对象** | 性能损耗 | 使用浅监听或 computed |

### 6.3 watch 使用统计

**审计结果**：126 处 `watch/watchEffect` 使用，覆盖 88 个文件

| 使用模式 | 次数 | 评分 |
|---|---|---|
| 监听路由变化 | 15+ | ⭐⭐⭐⭐⭐ |
| 监听 props 变化 | 30+ | ⭐⭐⭐⭐ |
| 监听 store 变化 | 20+ | ⭐⭐⭐⭐ |
| 深度监听对象 | 10+ | ⭐⭐ |
| 立即执行 watch | 25+ | ⭐⭐⭐ |

---

## 七、事件监听生命周期管理审计

### 7.1 事件监听统计

| 事件类型 | 注册次数 | 清理次数 | 泄漏风险 |
|---|---|---|---|
| `resize` | 10+ | 8 | ⚠️ 2 处可能泄漏 |
| `scroll` | 8 | 5 | ⚠️ 3 处可能泄漏 |
| `click` | 15 | 10 | ⚠️ 5 处可能泄漏 |
| `message` (WebSocket) | 3 | 2 | ⚠️ 1 处可能泄漏 |
| `setInterval` | 8 | 6 | ⚠️ 2 处可能泄漏 |

### 7.2 事件监听优秀示例

**文件**：`hooks/index.ts:27-31`

```typescript
window.addEventListener('resize', updateContainer, false)

onUnmounted(() => {
  window.removeEventListener('resize', updateContainer)
})
```

**优点**：
- ✅ 在 `onUnmounted` 中清理事件监听
- ✅ 使用相同函数引用（可正确移除）

### 7.3 事件监听问题

| # | 问题 | 文件 | 风险 |
|---|---|---|---|
| 1 | **匿名函数无法移除** | 多处 | 事件监听泄漏 |
| 2 | **addEventListener 后无 removeEventListener** | `synergy/apply/details.vue` 等 | 内存泄漏 |
| 3 | **setInterval 未清理** | 多个页面 | 定时器持续运行 |
| 4 | **WebSocket 未关闭** | `smartBed/index.vue` | 连接泄漏（P1） |

---

## 八、前端性能优化审计

### 8.1 懒加载与代码分割

**审计结果**：仅 1 处使用 `defineAsyncComponent`

| 文件 | 使用方式 | 评分 |
|---|---|---|
| `czriComponents/treeList/components/TableList.vue:1` | `defineAsyncComponent` | ⭐⭐⭐ |

**问题**：
- ❌ 路由组件全部静态导入，无懒加载
- ❌ 大型组件（如富文本编辑器、图表库）未按需加载
- ❌ 无路由级别的代码分割

### 8.2 图片与资源优化

| 维度 | 现状 | 评分 |
|---|---|---|
| 图片懒加载 | 无 | ⭐ |
| WebP 格式 | 无 | ⭐ |
| SVG 图标 | 部分使用 | ⭐⭐⭐ |
| 字体文件 | 单个 iconfont | ⭐⭐⭐ |
| 资源压缩 | 未确认 | ⭐⭐ |

### 8.3 大数据渲染优化

| 场景 | 数据量 | 当前方案 | 建议 |
|---|---|---|---|
| 表格数据 | 100-1000 条 | 前端分页 | ✅ 无需优化 |
| 下拉选项 | 50-200 条 | 一次性加载 | ⚠️ 考虑虚拟滚动 |
| 树形结构 | 100+ 节点 | 一次性渲染 | ⚠️ 考虑懒加载子节点 |
| 图表数据 | 50-500 个点 | ECharts 渲染 | ✅ 无需优化 |

---

## 九、总结

### 9.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 主题切换媒体查询语法错误（应为 `prefers-color-scheme:dark`） | `setting.ts:36` | 系统暗色模式检测失败 |
| ⚠️ P2 | userStore actions 全为 async 但无 await | `user.ts:36-94` | 误导开发者，无实际异步效果 |
| ⚠️ P2 | userStore 状态字段过多（16 个），类型大量 any | `user.ts:10-29` | 可维护性差、类型不安全 |
| ⚠️ P2 | SearchForm/TableList 组件重复 15+ 份 | `pages/*/components/` | 维护困难、不一致风险 |
| ⚠️ P2 | DialogFrom/DialogForm 命名不一致 | 多个文件 | 混淆开发者 |
| ⚠️ P2 | 自定义组件无文档 | 全部组件 | 使用成本高 |
| ⚠️ P2 | token 持久化在 localStorage，存在 XSS 风险 | `global.ts:5` | token 泄露 |
| ⚠️ P2 | JSON.parse(JSON.stringify()) 深拷贝 21 处 | 19 个文件 | 性能差、数据丢失风险 |
| ⚠️ P2 | 路由组件无懒加载 | `router/modules/` | 首屏加载慢 |
| ⚠️ P2 | 图片无懒加载 | 全局 | 首屏加载慢 |
| ⚠️ P2 | 事件监听清理不完整（5+ 处） | 多个文件 | 内存泄漏 |
| ⚠️ P2 | TDesign 样式大量覆盖 | `czriComponents/index.less` | 升级风险 |
| ⚠️ P2 | 原子化 CSS 类与 TDesign 功能重复 | `default.less:87-504` | 样式冗余 |
| — | TDesign 组件使用规范 | 165 个文件 | ✅ 优秀 |
| — | Pinia Store 分层清晰 | 5 个模块 | ✅ 职责明确 |
| — | 状态持久化配置完善 | 4 个 Store | ✅ 用户体验优秀 |
| — | 自定义组件复用良好 | 11 个组件 | ✅ 标准化表格+弹窗模式 |
| — | CSS 变量体系完整 | `default.less` | ✅ 主题切换基础良好 |

### 9.2 前端架构检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **TDesign 使用规范** | ✅ 通过 | 1990 处使用，165 个文件 |
| **主题配置** | ⚠️ 部分 | 仅一套主题色，暗色模式变量缺失 |
| **Store 设计** | ⚠️ 部分 | 分层清晰但 any 泛滥 |
| **状态持久化** | ✅ 通过 | 4 个 Store 配置完善 |
| **组件复用** | ⚠️ 部分 | 自定义组件良好，SearchForm/TableList 重复 |
| **类型安全** | ❌ 失败 | 668 处 any，类型覆盖率低 |
| **响应式性能** | ⚠️ 部分 | JSON 深拷贝 21 处，watch 使用合理 |
| **事件监听清理** | ⚠️ 部分 | 5+ 处可能泄漏 |
| **代码分割** | ❌ 失败 | 仅 1 处 defineAsyncComponent |
| **资源优化** | ❌ 失败 | 无图片懒加载、无 WebP |

---

## 十、前端架构优化建议

### 10.1 立即（部署前必须）

- [ ] **修复主题切换媒体查询**：`prefers-color-scheme:black` → `prefers-color-scheme:dark`
- [ ] **清理事件监听泄漏**：5+ 处添加 `removeEventListener`
- [ ] **优化 userStore 类型**：移除 `any`，定义严格接口
- [ ] **移除 userStore actions 的 async**：无 await 的 async 误导开发者

### 10.2 短期（1-2 周）

- [ ] **抽取 SearchForm/TableList 通用组件**：移至 `czriComponents/`，统一使用
- [ ] **统一 DialogFrom/DialogForm 命名**：全部改为 `DialogForm`
- [ ] **添加自定义组件文档**：JSDoc 或 README
- [ ] **替换 JSON.parse(JSON.stringify())**：使用 `structuredClone` 或 `lodash/cloneDeep`
- [ ] **补充 API 响应类型**：为所有 API 定义 TypeScript 接口
- [ ] **优化 TDesign 样式覆盖**：使用 CSS 变量替代硬编码

### 10.3 中期（1-2 月）

- [ ] **路由懒加载**：所有路由组件使用 `defineAsyncComponent`
- [ ] **图片懒加载**：使用 `loading="lazy"` 或 Intersection Observer
- [ ] **暗色模式完整支持**：添加暗色模式 CSS 变量集
- [ ] **多主题色支持**：支持 blue/purple/orange 等主题色
- [ ] **持久化加密**：对敏感数据（token）加密存储
- [ ] **统一组件 API 规范**：props/emits 命名一致

### 10.4 长期（2-3 月）

- [ ] **TypeScript 类型覆盖率提升至 90%+**：消除 668 处 any
- [ ] **组件库文档站点**：使用 VitePress 或 Storybook
- [ ] **前端性能监控**：LCP/FID/CLS 指标采集
- [ ] **前端错误监控**：Sentry 或 ARMS 接入
- [ ] **自动化测试**：Vitest + Vue Test Utils
- [ ] **微前端架构评估**：qiankun 或 Module Federation

---

## 十一、附录：设计系统最佳实践

### 11.1 推荐的主题变量结构

```less
:root {
  // 品牌色
  --brand-color: #00b8a0;
  --brand-color-light: #34c7b3;
  --brand-color-dark: #008d71;
  
  // 功能色
  --success-color: #27ba9b;
  --warning-color: #ffab2e;
  --error-color: #e34d59;
  --info-color: #165dff;
  
  // 中性色（支持暗色模式）
  --text-color-primary: #191919;
  --text-color-regular: #595959;
  --text-color-secondary: #999999;
  --text-color-disabled: #bfbfbf;
  
  --bg-color: #ffffff;
  --bg-color-page: #f5f5f5;
  --bg-color-overlay: #ffffff;
  
  --border-color: #e8e8e8;
  --border-color-light: #f2f2f2;
  --border-color-dark: #d9d9d9;
  
  // 阴影
  --box-shadow-light: 0 2px 8px rgba(0, 0, 0, 0.08);
  --box-shadow-regular: 0 4px 16px rgba(0, 0, 0, 0.12);
  --box-shadow-dark: 0 8px 32px rgba(0, 0, 0, 0.16);
  
  // 间距
  --spacing-xs: 4px;
  --spacing-sm: 8px;
  --spacing-md: 16px;
  --spacing-lg: 24px;
  --spacing-xl: 32px;
  
  // 圆角
  --border-radius-sm: 2px;
  --border-radius-md: 4px;
  --border-radius-lg: 8px;
  --border-radius-xl: 16px;
  --border-radius-round: 9999px;
  
  // 动画
  --transition-fast: 0.15s ease;
  --transition-base: 0.2s ease;
  --transition-slow: 0.3s ease;
}
```

### 11.2 推荐的 Store 结构

```typescript
// store/modules/user.ts
export interface UserInfo {
  id: number
  username: string
  realName: string
  avatar: string
  roles: string[]
  permissions: string[]
}

export interface UserState {
  token: string
  tokenExpireAt: number
  userInfo: UserInfo
  isLoggedIn: boolean
}

export const useUserStore = defineStore('user', {
  state: (): UserState => ({
    token: '',
    tokenExpireAt: 0,
    userInfo: {
      id: 0,
      username: '',
      realName: '',
      avatar: '',
      roles: [],
      permissions: []
    },
    isLoggedIn: false
  }),
  
  getters: {
    roles: (state) => state.userInfo.roles,
    isTokenValid: (state) => state.tokenExpireAt > Date.now()
  },
  
  actions: {
    setToken(token: string, expiresIn: number = 3 * 24 * 3600) {
      this.token = token
      this.tokenExpireAt = Date.now() + expiresIn * 1000
      this.isLoggedIn = true
    },
    
    setUserInfo(info: Partial<UserInfo>) {
      Object.assign(this.userInfo, info)
    },
    
    logout() {
      this.$reset()
      localStorage.removeItem(TOKEN_NAME)
    }
  },
  
  persist: {
    paths: ['token', 'tokenExpireAt', 'userInfo'],
    afterRestore: (ctx) => {
      if (!ctx.store.isTokenValid) {
        ctx.store.logout()
      }
    }
  }
})
```

### 11.3 推荐的组件 API 规范

```typescript
// 标准表格页面组件 API
interface TablePageProps {
  // 数据
  listData: TableRow[]
  loading: boolean
  
  // 分页
  pagination: {
    current: number
    pageSize: number
    total: number
  }
  
  // 搜索
  searchForm: Record<string, any>
}

interface TablePageEmits {
  // 数据操作
  (e: 'fetch-data', params: PageQuery): void
  (e: 'create'): void
  (e: 'edit', row: TableRow): void
  (e: 'delete', row: TableRow): void
  
  // 分页
  (e: 'page-change', page: number, pageSize: number): void
  
  // 搜索
  (e: 'search', form: Record<string, any>): void
  (e: 'reset'): void
}
```

---

_本轮审查方式：TDesign 组件使用全量扫描（1990 处）+ 设计系统变量审计 + Pinia Store 设计模式分析 + 自定义组件清单梳理 + TypeScript 类型安全统计（668 处 any）+ 响应式性能分析（21 处深拷贝、126 处 watch）+ 事件监听生命周期审计 + 前端性能优化评估。_
