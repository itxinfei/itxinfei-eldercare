# 第五十一轮审查结果（前端组件库一致性与设计系统 + 权限控制实现 + 错误处理机制）

> 本轮重点：前端公共组件库一致性审计、switchBar/DialogFrom/DialogForm/SearchFormBox/TableList 组件重复情况、v-has-role 权限指令实现、登录安全、错误处理模式分类。

---

## 一、前端公共组件库一致性审计

### 1.1 公共组件清单

**文件位置**：`src/components/`

| 组件 | 路径 | 行数 | 用途 |
|---|---|---|---|
| `OperateDialog` | `OperateDialog/index.vue` | 94行 | 操作确认弹窗（删除/驳回/提交/返回/拒绝/修改） |
| `OperateDialog/disable.vue` | `OperateDialog/disable.vue` | 75行 | 禁用/启用确认弹窗 |
| `OperateDialog/ResetPassword.vue` | `OperateDialog/ResetPassword.vue` | 82行 | 密码重置成功弹窗 |
| `Forbidden` | `Forbidden/index.vue` | 66行 | 禁用确认弹窗（重复） |
| `switchBar` | `switchBar/switchBar.vue` | 86行 | Tab 切换组件（水平） |
| `switchBarindex` | `switchBar/switchBarindex.vue` | 67行 | Tab 切换组件（简洁版） |
| `switchBartop` | `switchBar/switchBartop.vue` | 143行 | Tab 切换组件（顶部带下划线） |
| `noData` | `noData/index.vue` | 25行 | 无数据占位 |
| `ImageMagnify` | `ImageMagnify/index.vue` | 38行 | 图片查看弹窗 |
| `thumbnail` | `thumbnail/index.vue` | 48行 | 缩略图组件 |
| `trend` | `trend/index.vue` | 115行 | 趋势图标组件 |
| `product-card` | `product-card/index.vue` | 132行 | 产品卡片组件 |
| `result` | `result/index.vue` | 100行 | 结果页组件（403/404/500等） |
| `ApplyRecord` | `ApplyRecord/index.vue` | 196行 | 申请操作记录（步骤条） |
| `ApplyTip` | `ApplyTip/index.vue` | 198行 | 申请审批提示 |
| `OldManSelect` | `OldManSelect/index.vue` | 204行 | 选择老人弹窗+分页 |
| `Message/Success` | `Message/Success.vue` | 83行 | 成功通知弹窗 |
| `Message/ProdDisabled` | `Message/ProdDisabled.vue` | 119行 | 功能未开放提示弹窗 |
| `ExpBall` | `ExpBall.vue` | 140行 | 项目说明浮窗（拖拽小球） |

### 1.2 switchBar 组件重复分析

**发现 3 份 switchBar 组件**：

| 组件 | 文件名 | 差异 |
|---|---|---|
| `switchBar.vue` | 86行 | 水平 Tab，选中项白底+圆角背景，使用 index 匹配 |
| `switchBarindex.vue` | 67行 | 简洁版，选中项底部横线，使用 item.id 匹配，初始值 `currentId = 2` |
| `switchBartop.vue` | 143行 | 顶部 Tab，选中项底部横线（15px），使用 index 匹配，含编辑/删除图标 |

**使用统计**：
- `switchBar.vue`：appointment/comeVisit、appointment/subscribe、intelligence/facility、order/refund、financing/bill、synergy/backlog、synergy/apply（7 处）
- `switchBartop.vue`：intelligence/equipment/details、enterQuit/enter/ApplyBaseInfo1、enterQuit/enter/AssessmentForm、enterQuit/enter/ApplyBaseInfo2（4 处）
- 页面级重复：smartBed/components/SwitchBartop.vue、houseType/components/SwitchBartop.vue（2 处）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **switchBar 组件重复 3 份** | 维护困难、样式不一致 | 合并为单一组件 + props 变体（type: 'default' / 'simple' / 'top'） |
| 2 | **页面级 SwitchBartop 重复 2 份** | 代码冗余 | 移入公共组件目录 |
| 3 | **初始值不一致** | switchBar 初始 `currentId=0`，switchBarindex 初始 `currentId=2` | 统一初始值逻辑 |
| 4 | **匹配方式不一致** | switchBar 使用 index 匹配，switchBarindex 使用 item.id 匹配 | 统一使用 item.id 匹配 |

### 1.3 DialogFrom/DialogForm 组件重复分析

**命名不一致**：
- `DialogFrom`（来自）：appointment/subscribe、appointment/comeVisit、intelligence/equipment、intelligence/facility、order/refund、financing/bill、financing/prestore、financing/arrearage、serve/plan/grade、liveIn/bed/houseSet（10 处）
- `DialogForm`（表单）：permission/user、permission/dept、permission/menu、permission/post、permission/role（5 处）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **DialogFrom/DialogForm 命名不一致** | 混淆开发者 | 统一命名为 `DialogForm` |

### 1.4 SearchFormBox 组件重复分析

**使用统计**（页面级重复 10+ 份）：
- appointment/subscribe、appointment/comeVisit、order/refund、financing/prestore、liveIn/contract、client、permission/user、permission/dept、permission/post、order/order（10 处）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **SearchFormBox 组件重复 10+ 份** | 维护困难 | 抽取通用组件 + 配置化（参考 TDesign SearchForm） |

### 1.5 TableList 组件重复分析

**使用统计**（页面级重复 15+ 份）：
- client、appointment/subscribe、appointment/comeVisit、intelligence/facility、intelligence/warn、enterQuit/quit、enterQuit/enter、financing/prestore、liveIn/contract、permission/user 等（15 处）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **TableList 组件重复 15+ 份** | 维护困难 | 抽取 useTableList composable 或统一配置 |

---

## 二、v-has-role 权限指令实现审计

### 2.1 权限指令实现

**文件**：`src/utils/permission.ts`

```typescript
import { useUserStore } from '@/store'
// 用来控制权限配置的按钮显示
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
            el.parentNode.removeChild(el)
          }
        }
      }
    })
  }
}
```

### 2.2 权限指令使用

**文件**：`src/pages/serve/plan/project/components/TableList.vue`

```html
<button v-hasRole="['新增']" class="bt wt-120" @click="handleBulid()">
  新增护理项目
</button>
<a v-hasRole="['删除']" class="btn-dl" @click="handleClickDelete(row)">删除</a>
<a v-hasRole="['编辑']" class="font-bt" @click="handleEdit(row)">编辑</a>
<a v-hasRole="['禁用']" class="delete" @click="handleForbidden(row)">禁用</a>
```

### 2.3 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **按钮级权限控制** | 无权限时移除 DOM，用户无法看到按钮 |
| 2 | **权限码中文化** | 使用 `['新增']`、`['删除']` 等中文权限码，可读性强 |
| 3 | **绑定用户权限列表** | 从 `userStore.routeNewButton` 获取当前用户权限 |

### 2.4 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **移除 DOM 可被恢复** | 用户可通过开发者工具恢复被移除的 DOM，重新显示按钮 | 后端必须校验权限，前端仅做 UX 优化 |
| 2 | **未监听权限变化** | 权限变化时不会重新渲染（如切换角色后） | 添加 `updated` 钩子或使用 `computed` |
| 3 | **权限码硬编码在模板中** | `'新增'`、`'删除'` 等硬编码，维护困难 | 抽取为常量 `PERMISSIONS = { ADD: '新增', DELETE: '删除' }` |
| 4 | **仅在一处使用** | 搜索发现只有 `serve/plan/project` 页面使用 `v-hasRole`，其他页面未使用 | 推广到所有需要权限控制的按钮 |

---

## 三、登录安全审计

### 3.1 登录组件实现

**文件**：`src/pages/login/components/Login.vue`（179行）

**关键代码**：

```typescript
// 修改点：移除硬编码的管理员账号与明文密码（原 password 为真实可用凭据，会打进 JS 生产包，任何人可登录）。
// 默认值清空，账号密码由用户自行输入；演示账号如需保留，应通过 import.meta.env.VITE_DEMO_USER 仅 development 注入。
const formData = ref({
  username: '',
  password: ''
})

// 修改点：自动登录仅缓存用户名与勾选状态，禁止明文密码写入 localStorage
const data = {
  username: formData.value.username,
  checkbox: checkbox.value
}
if (checkbox.value) {
  localStorage.setItem('userdata', JSON.stringify(data))
} else {
  localStorage.removeItem('userdata')
}

// 修改点：使用初始密码登录时，提示用户尽快修改密码（后端返回 needResetPwd 标记）
if (res.data.needResetPwd) {
  MessagePlugin.warning('当前使用的是初始密码，为保障账号安全请尽快修改密码')
}
```

### 3.2 设计亮点

| # | 亮点 | 说明 |
|---|---|---|
| 1 | **移除硬编码凭据** | 原实现包含真实可用的管理员账号密码，已清空默认值 |
| 2 | **禁止明文密码缓存** | 自动登录仅缓存用户名+勾选状态，不缓存明文密码 |
| 3 | **初始密码提示** | 使用初始密码登录时提示用户尽快修改密码 |
| 4 | **自动登录逻辑修复** | 原实现在取消勾选时反而写入凭据，已修复 |

### 3.3 问题

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **登录失败无频率限制** | 暴力破解 | 添加频率限制（如每分钟 5 次） |
| 2 | **登录日志未记录** | 无法审计 | 添加登录日志记录 |

---

## 四、错误处理机制审计

### 4.1 错误处理模式分类

通过 Grep 扫描，发现 **3 种错误处理模式并存**：

#### 模式 1：try/finally 无 catch（错误被吞）

**文件**：`src/pages/order/order/index.vue:91-98`

```typescript
const getList = async () => {
  dataLoading.value = false
  try {
    const res: any = await getOrderList(pagination.value)
    listData.value = res.data.records
    total.value = Number(res.data.total)
  } finally {
    dataLoading.value = false
  }
}
```

**问题**：请求失败时错误被吞，用户无法感知。

**使用位置**：order/order/index.vue、order/refund/index.vue 等。

#### 模式 2：try/catch + 错误提示（标准模式）

**文件**：`src/pages/video/index.vue:185-210`

```typescript
try {
  const res: any = await updateVideoDevice(params)
  if (res.code === 200) {
    MessagePlugin.success('保存成功')
    handleClose()
    getList()
  }
} catch (err) {
  MessagePlugin.error('保存失败，请稍后重试')
}
```

**优点**：错误可感知，用户友好。

**使用位置**：video/index.vue、ai/knowledge/index.vue、dining/package/index.vue 等。

#### 模式 3：.catch() Promise 模式

**文件**：`src/pages/permission/dept/index.vue:139-145`

```typescript
updateDept(params)
  .then(() => {
    MessagePlugin.success('操作成功')
    dialogForm.value.handleClose()
    fetchData()
  })
  .catch(() => {
    MessagePlugin.error('操作失败')
  })
```

**优点**：链式调用清晰。

**使用位置**：permission/dept、permission/menu、permission/post、permission/role 等。

### 4.2 错误处理模式统计

| 模式 | 使用位置数 | 优点 | 缺点 |
|---|---|---|---|
| try/finally 无 catch | 5+ 处 | 简洁 | **错误被吞** |
| try/catch + MessagePlugin | 10+ 处 | 用户友好 | 代码略长 |
| .catch() Promise | 15+ 处 | 链式清晰 | 与 async/await 混用 |

### 4.3 消息提示文案不一致

**Grep 扫描结果**：

| 文案 | 使用位置 |
|---|---|
| `MessagePlugin.success('保存成功')` | video、ai/knowledge、dining/package、dining/dish（4 处） |
| `MessagePlugin.success('删除成功')` | video、ai/knowledge、dining/package、dining/dish、intelligence/warn（5 处） |
| `MessagePlugin.success('操作成功')` | appointment/subscribe、permission/dept、permission/menu（3 处） |
| `MessagePlugin.success('添加成功')` | appointment/comeVisit、intelligence/warn/details（2 处） |
| `MessagePlugin.success('状态更新成功')` | dining/order（1 处） |
| `MessagePlugin.success('充值成功')` | financing/prestore（1 处） |
| `MessagePlugin.success('登录成功')` | login/Login.vue、login/Login2.vue（2 处） |
| `MessagePlugin.success('取消成功')` | order/order（1 处） |
| `MessagePlugin.success('退款成功')` | order/order（1 处） |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **消息提示文案不一致** | 用户体验不统一 | 制定文案规范：统一使用「操作成功」或「{动作}成功」 |
| 2 | **try/finally 无 catch 错误被吞** | 用户无法感知失败 | 统一为 try/catch + 兜底文案 |

---

## 五、总结

### 5.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | switchBar 组件重复 3 份（含页面级 2 份） | `src/components/switchBar/` + 页面级 | 维护困难、样式不一致 |
| ⚠️ P2 | DialogFrom/DialogForm 命名不一致 | 15+ 个页面 | 混淆开发者 |
| ⚠️ P2 | SearchFormBox 组件重复 10+ 份 | `src/pages/*/components/` | 维护困难 |
| ⚠️ P2 | TableList 组件重复 15+ 份 | `src/pages/*/components/` | 维护困难 |
| ⚠️ P2 | v-has-role 权限码硬编码在模板中 | `serve/plan/project/TableList.vue` | 维护困难 |
| ⚠️ P2 | v-has-role 仅在一处使用 | `serve/plan/project/TableList.vue` | 其他页面无按钮权限控制 |
| ⚠️ P2 | try/finally 无 catch 错误被吞 | `order/order/index.vue` 等 5+ 处 | 用户无法感知失败 |
| ⚠️ P2 | 消息提示文案不一致（9 种风格） | 20+ 个文件 | 用户体验不统一 |
| ⚠️ P2 | 登录失败无频率限制 | `Login.vue` | 暴力破解 |
| — | 登录组件已移除硬编码凭据 | `Login.vue` | ✅ 安全加固 |
| — | 自动登录禁止明文密码缓存 | `Login.vue` | ✅ 安全加固 |
| ✅ 通过 | 按钮级权限指令 v-has-role 实现 | `src/utils/permission.ts` | ✅ 权限控制 |
| ✅ 通过 | 申请操作记录组件（ApplyRecord） | `ApplyRecord/index.vue` | ✅ 步骤条完整 |
| ✅ 通过 | 结果页组件（result） | `result/index.vue` | ✅ 6 种结果类型 |

### 5.2 组件库检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **switchBar 组件** | ⚠️ 部分 | 3 份重复，需合并 |
| **Dialog 组件** | ⚠️ 部分 | From/Form 命名不一致 |
| **SearchFormBox 组件** | ⚠️ 部分 | 10+ 份重复 |
| **TableList 组件** | ⚠️ 部分 | 15+ 份重复 |
| **权限指令 v-has-role** | ⚠️ 部分 | 仅在一处使用 |
| **登录安全** | ✅ 通过 | 已移除硬编码凭据、禁止明文密码缓存 |
| **错误处理** | ⚠️ 部分 | 3 种模式并存，try/finally 无 catch 错误被吞 |

---

## 六、优化建议

### 6.1 立即（部署前必须）

- [ ] **登录添加频率限制**：防止暴力破解（每分钟 5 次）
- [ ] **修复 try/finally 无 catch**：order/order 等 5+ 处添加 catch 块 + 错误提示

### 6.2 短期（1-2 周）

- [ ] **switchBar 组件合并**：3 份合并为 1 份 + props 变体
- [ ] **DialogFrom/DialogForm 命名统一**：统一为 `DialogForm`
- [ ] **消息提示文案规范**：制定统一文案规范（操作成功 / {动作}成功）
- [ ] **权限码常量化**：抽取 `PERMISSIONS` 常量

### 6.3 中期（1-2 月）

- [ ] **SearchFormBox/TableList composable 抽取**：useTableList、useSearchForm
- [ ] **v-has-role 推广**：推广到所有需要权限控制的按钮
- [ ] **v-has-role 添加 updated 钩子**：权限变化时重新渲染
- [ ] **页面级 SwitchBartop 移入公共组件目录**

### 6.4 长期（2-3 月）

- [ ] **组件文档站点**：添加 JSDoc + Storybook
- [ ] **设计系统规范**：统一组件 API、样式、交互
- [ ] **错误处理规范**：制定统一错误处理规范文档

---

## 七、附录：组件重复统计

### 7.1 页面级组件重复清单

| 组件类型 | 重复数量 | 涉及页面 |
|---|---|---|
| SearchForm.vue | 10+ | appointment/subscribe、appointment/comeVisit、order/refund、financing/prestore、liveIn/contract、client、permission/user、permission/dept、permission/post、order/order |
| TableList.vue | 15+ | client、appointment/subscribe、appointment/comeVisit、intelligence/facility、intelligence/warn、enterQuit/quit、enterQuit/enter、financing/prestore、liveIn/contract、permission/user 等 |
| DialogFrom/DialogForm.vue | 15+ | appointment/subscribe、appointment/comeVisit、intelligence/equipment、intelligence/facility、order/refund、financing/bill、financing/prestore、financing/arrearage、serve/plan/grade、liveIn/bed/houseSet、permission/user、permission/dept、permission/menu、permission/post、permission/role |
| SwitchBartop.vue | 2 | smartBed/components/SwitchBartop.vue、houseType/components/SwitchBartop.vue |

### 7.2 错误处理模式分布

| 模式 | 典型代码 | 使用页面 |
|---|---|---|
| try/finally 无 catch | `try {...} finally { loading = false }` | order/order、order/refund、enterQuit/enter、enterQuit/quit、synergy/backlog |
| try/catch + MessagePlugin | `try {...} catch(e) { MessagePlugin.error('失败') }` | video、ai/knowledge、dining/package、dining/dish、dining/order、appointment/comeVisit、appointment/subscribe、financing/prestore、intelligence/warn、intelligence/facility、serve/plan/project、serve/plan/nurse、serve/task、serve/task/oldPeople、liveIn/contract、client |
| .catch() Promise | `.then(...).catch(() => MessagePlugin.error('失败'))` | permission/dept、permission/menu、permission/post、permission/role、permission/user |

---

_本轮审查方式：前端公共组件清单盘点（19 个公共组件）、switchBar/DialogFrom/DialogForm/SearchFormBox/TableList 组件重复统计、v-has-role 权限指令实现审计、登录安全审计、错误处理模式分类（3 种模式）、消息提示文案一致性扫描。_
