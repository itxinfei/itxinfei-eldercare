# xfyl 智慧养老院 · 后台 UI 规范基线 v1.0（评审稿）

> **作用域**：`xfyl-ui/project-xfyl-admin-vue3-java`（Vue 3.2 + TDesign Vue Next 0.25 + Vite 2 + Less）。
> **性质**：本文是**评审稿**，所有「建议值」均需确认后才进入代码；不是已拍板结论。
> **依据**：全部数值来自现有代码实测（`src/style/theme/default.less`、`src/style/componentsReast/*`、`src/pages/login/index.less`、`src/pages/opsConfig/ops-theme.less`、`src/layouts/**`），未凭空设定。
> **原则**：沿用既定「方案 A」蓝灰配色，克制、简约、可后台配置；不做一次性重构，按批次推进。
> **版本**：v1.0 / 2026-11-24。

---

## 1. 现状快照（已达标 / 待改进）

### 1.1 已达标（保持）

- 色彩 token 体系完整：`default.less` 已定义主色/辅助/语义/中性/边框/表格色，并桥接 20+ 个 `--td-*` 变量（消除「主色与组件色混用」）。
- 统一空状态组件 `src/components/noData/index.vue`（图 + 「暂无内容哦～」）。
- 统一页脚文案（Copyright @ 2026 中州养老）、登录品牌视觉、顶栏渐变。
- 原子类较全：flex/间距/宽度/字号/颜色/游标等 60+ 个（`default.less` L110-535）。
- 模块级规范范例已存在：`pages/opsConfig/ops-theme.less`（page-head / reminder / mono / value / num）。

### 1.2 待改进（本文重点）

| # | 问题 | 证据（实测） |
|---|---|---|
| P-A | **最小宽度三处冲突**，导致小视口横向溢出、顶栏蓝条被截断（截图可见蓝条约 65% 宽） | `reset.less: body{min-width:1024px}`；`top.less:348 .t-layout{min-width:1000px}`；`reset.less:72 .t-head-menu__inner{min-width:1300px !important}` |
| P-B | 列表页无页面标题/面包屑（信息层级缺失） | `top.less:315 .t-breadcrumb{display:none}`；仅配置中心有 `ops-page-head` |
| P-C | 筛选区各页自写，标签宽/控件高/按钮位不统一 | 欠费老人、客户信息、设备管理截图对比 |
| P-D | 卡片层级弱：白卡与背景 `#F8FAFC` 对比低、圆角 3/4/6/8px 混用 | 截图 + `default.less` 圆角散落（`.bt` 3px、`.br-2`、`.br-8`、ops 覆盖 6px） |
| P-E | 字号阶梯破口：出现 13px（9 处）、15px（5 处）等非阶梯值 | 全量 grep `font-size:*px` |
| P-F | 原子类自身缺陷：`.marg-24` 重复定义且值不符（先 24px 后被 32px 覆盖） | `default.less:370` 与 `:379` |
| P-G | 数字/长文本未统一：金额无千分位、编号非等宽、超长无省略 | 截图；ops 已有 `.ops-num/.ops-mono/.ops-value` 未推广 |
| P-H | 表格密度/表头底色/操作列样式未成文规范 | 表头 `--color-tableHeader-bg:#F8FAFC`、行 hover `#F8FAFC`（与表头同色，层次弱） |

---

## 2. 色彩规范（Token）

### 2.1 现状（保留）

| 语义 | 变量 | 值 |
|---|---|---|
| 主色 | `--color-main` / `--td-brand-color` | `#2563EB` |
| 主色悬停 / 按下 | `--color-hover` / `--color-active` | `#1D4ED8` / `#1E40AF` |
| 辅助浅 | `--color-aux1..5` | `#3B82F6` / `#93C5FD` / `#EFF6FF` / `#F8FAFF` / `#DBEAFE` |
| 成功 / 警告 / 错误 | `--color-success` / `--color-warning` / `--color-error` | `#16A34A` / `#D97706` / `#DC2626` |
| 正文 / 次要 / 占位 / 禁用 | `--color-font1` / `--color-font2/3` / `--td-text-color-placeholder` / `--td-text-color-disabled` | `#475569` / `#64748B` / `#64748B` / `#94A3B8` |
| 页面背景 / 容器 | `--td-bg-color-page` / `--td-bg-color-container` | `#F8FAFC` / `#FFFFFF` |
| 边框 | `--color-border` / `--td-border-level-1-color` | `#E2E8F0` |
| 表头 / 行 hover | `--color-tableHeader-bg` / `--color-tableTr-hover` | `#F8FAFC` / `#F8FAFC` |

### 2.2 建议新增（补齐层次，不改变配色）

| 用途 | 建议变量 | 建议值 | 说明 |
|---|---|---|---|
| 次级容器 | `--color-surface-subtle` | `#F1F5F9` | 已有 `--color-bk8/--td-bg-color-secondarycontainer`，建议统一引用 |
| 表格 hover（区别于表头） | `--color-tableTr-hover` 改为 | `#F1F5F9`（或 `#EFF6FF`） | 现状与表头同色，hover 无反馈 |
| 主色浅底 | `--color-main-soft` | `#EFF6FF` | 标签/选中底 |
| 阴影 | `--shadow-1` / `--shadow-2` | `0 1px 2px rgba(15,23,42,.06)` / `0 4px 12px rgba(15,23,42,.08)` | 供卡片/弹层按需启用（见 §9 待确认） |
| 圆角 | `--radius-s/m/l` | `4px / 8px / 12px` | 替代散落的 2/3/6/8px |

> 硬编码颜色仅少量（`#fff` 19 处等），原则上**新代码禁止裸 hex**，一律走 token。

---

## 3. 字号与行高

### 3.1 现状

`default.less` 已声明 `--font-size-10/11/12/14/16` 与 `.ft-12/14/16/18/20`；全局字体栈 `-apple-system, BlinkMacSystemFont, var(--td-font-family)`，正文 `var(--td-font-body-medium)`。

### 3.2 建议阶梯（收敛）

| 档位 | 字号 | 行高 | 用途 |
|---|---|---|---|
| xs | 11px | 16px | 徽标、极小辅助（慎用） |
| sm | 12px | 18px | 表格辅助、说明文字 |
| base | 13px | 20px | **表格正文默认（可选，见 §9）** |
| md | 14px | 22px | 正文、表单、按钮 |
| lg | 16px | 24px | 卡片标题、区块标题 |
| xl | 18px | 26px | 页面标题（备用） |
| 2xl | 20px | 28px | 工作台大数字 |
| 3xl | 24/30px | 32/38px | 指标卡大数 |

- 处理：现有 `13px`（9 处）、`15px`（5 处）归入 12 或 14 档；确需 13px 时以 `--font-size-13` 显式声明并注明理由。
- 统一规则：正文行高 1.5（≈22/14）；标题行高 1.3；表格单元格行高 1.5。

---

## 4. 间距 · 圆角 · 阴影

### 4.1 间距阶梯（4 的倍数）

`4 / 8 / 12 / 16 / 20 / 24 / 32 / 40`

- 页面左右留白：24px（内容区）；卡片内边距：20px（紧凑场景 16px）。
- 元素间距：表单项间 16px、区块间 24px、卡片间距 16px。
- 修复 `.marg-24` 重名（P-F）：保留一个定义，另一个改名或删除。

### 4.2 圆角

统一 `2px`（标签/输入内嵌）/ `4px`（按钮/输入）/ `8px`（卡片）/ `12px`（弹层）。
现状 `.bt` 3px、ops 覆盖 6px 收敛到 4/8px；TDesign 全局圆角变量对齐 `--td-radius-medium`。

### 4.3 阴影

默认**扁平**（仅边框分层）；卡片仅在悬浮或需要强调时用 `--shadow-1`；弹层/下拉用 `--shadow-2`。是否默认启用卡片阴影见 §9。

---

## 5. 布局骨架

| 项 | 现状 | 建议 |
|---|---|---|
| 最小宽度 | 1024 / 1000 / 1300 三处冲突 | **统一 1200px**（`body`、layout、header 同源变量 `--min-width-app`），去掉 `!important` |
| 侧栏宽 | 208px（`top.less` sider） | 保持 |
| 顶栏高 | 56px（`.t-layout__sider{margin-top:56px}`） | 保持；内容 `padding-top:80px` 保持 |
| 内容区 | `.xfyl-content-layout{padding-top:80px}` | 增加左右 24px 留白（现仅上下） |
| 页面标题 | 无 | 每页统一 `xfyl-page-head`（标题 16-18px + 右侧操作区），面包屑可选恢复 |

---

## 6. 组件用法规范（新增通用类，供各页复用）

> 命名沿用项目前缀 `xfyl-`，落地位置建议 `src/style/xfyl-ui.less`（新建，纳入 `style/index.less`）。

### 6.1 页头 `.xfyl-page-head`
```less
// 标题 16px/600，与内容区间距 16px；右侧操作区右对齐
.xfyl-page-head { display:flex; align-items:center; justify-content:space-between; margin: 4px 0 16px; }
.xfyl-page-head__title { font-size:16px; font-weight:600; color: var(--color-bk2); }
```

### 6.2 工具条 `.xfyl-toolbar`
- 结构：`label(右对齐, 88px) + 控件(高 32px) … 右侧操作区`。
- 控件默认高 32px、圆角 4px；筛选项间距 16px；分区间距 24px；与表格间 12px 分隔线（`--color-border`）。
- 搜索/重置按钮：主色实心 + 次要描边；宽度 ≥ 72px。

### 6.3 卡片 `.xfyl-card`
- 白底 + 1px `--color-border` + 8px 圆角 + 20px 内边距；标题 14px/600；可选 `--shadow-1`。

### 6.4 表格
- 表头：`--color-tableHeader-bg` 建议 `#F1F5F9`（或维持 `#F8FAFC` 但 hover 必须区分）；字重 500、字号 13/14。
- 行高：默认 48px（compact 40px）；单元格内边距 12px 16px。
- 操作列：固定右侧，文字按钮主色，危险操作用 `--color-error`；列宽 ≥ 88px。
- 分页：右下；每页 10/20/50。
- 数字列：右对齐 + 千分位（`.xfyl-num`，等宽数字）。

### 6.5 表单
- 栅格：2 列（窄屏 1 列）；标签宽 96px（长标签 120px），右对齐；必填红点 `*`。
- 控件高 32px；错误提示 12px `--color-error`。
- 分组：`.xfyl-card` 承载，组标题 14px/600 + 描述 12px 次要色。
- 底部操作条：sticky 底部，右对齐主/次按钮，高度 56px，顶部 1px 分隔。

### 6.6 按钮与状态
- 主按钮 `--color-main` 32px 高；次按钮白底描边；文字按钮 `.font-bt`；危险 `.bt-red`/`.font-del`。
- 空态统一 `NoData`；加载用 TDesign loading；禁用 `--color-disable` + `not-allowed`。

---

## 7. 可访问性基线（硬性）

- 所有 `<img>` 必须有 `alt`：信息图给描述（如「房间照片」「身份证人像面」），装饰图 `alt=""`；**禁止 `alt="test"` 等占位**（本轮已清理 10 处）。
- 正文对比度 ≥ 4.5:1；次要文字用 `--color-font2`（#64748B on #FFF = 5.0:1，达标；on `#F8FAFC` 需复核）。
- 可点击元素热区 ≥ 8×8px；表格行内操作间距 ≥ 8px。
- 焦点态使用 `--td-shadow-focus`，不得移除 outline。
- 数字/金额使用等宽数字（`font-variant-numeric: tabular-nums`）。

---

## 8. 落地批次（确认后执行）

| 批次 | 内容 | 涉及范围 | 验收 |
|---|---|---|---|
| **P0 基建** | 新增 token（surface/radius/shadow/table-hover）+ 修 `.marg-24` 冲突 + 统一最小宽 1200 + 新 `xfyl-ui.less` 通用类 | 全局样式 | build + stylelint |
| **P1 列表页** | 页头 + 工具条 + 表格规范 + 分页，选 2 个代表页试点（建议：欠费老人、客户信息）后推广 | 页面级 | build + 视觉复核（需访问条件） |
| **P2 表单页** | 栅格/标签宽/必填/底部操作条，选入住登记为代表 | 页面级 | 同上 |
| **P3 工作台/详情** | 卡片层级、指标卡、留白、图表区 | 页面级 | 同上 |

> 每批独立提交，批内改动尽量外科手术式；不做跨批顺手改。

---

## 9. 待你确认（评审项）

1. **最小宽度**：统一 `1200px`（推荐）还是 1280 / 1024？
2. **圆角/阴影**：保持扁平（推荐，改动小）还是卡片默认启用柔和阴影 + 8px 圆角？
3. **字号**：表格正文是否从 14px 降到 13px（更紧凑、更"后台感"）？13/15px 收敛方式。
4. **表头/hover**：是否把 hover 色改为 `#F1F5F9` 以产生反馈？
5. **通用类命名**：`xfyl-` 前缀 + 独立 `xfyl-ui.less`（推荐）还是并入 `componentsReast/index.less`？

---

*本文档由妙手整理，数据源自代码实测；确认后按批次实施，未确认前不改代码。*
