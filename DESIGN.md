# 心飞养老（itxinfei-eldercare）设计语言基线

> 真源：本文件是 `itxinfei-eldercare-ui` 全部前端的唯一设计口径。语义令牌只在 `tokens.less` 落地，字面色板只在 `theme/default.less` 定义，页面只准 `var()` 引用。
>
> 修订顺序：先改本文件 → 再改 `theme/default.less`（字面色）→ 再改 `style/tokens.less`（语义映射）→ 再改页面。

## 1. 技术栈与令牌层（实测）

| 项 | 值 |
|---|---|
| 管理端工程 | `itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java` |
| 框架 | Vue ^3.5.46 + TDesign Vue Next ^1.21.0 + Pinia ^2.2.6 + Vite ^8.4.1 + TS ^6.0.3 |
| 语义令牌 | `src/style/tokens.less`（唯一语义命名来源） |
| 字面色板 | `src/style/theme/default.less` |
| 组件库桥接 | `src/style/theme/lib-bridge.less` |
| 全局入口 | `src/style/index.less` |
| 移动端 | `itxinfei-eldercare-ui/project-itxinfei-eldercare-xcx-uniapp-java`（uni-app，共用同一套语义命名） |

## 2. 品牌色

品牌色为心飞橙 `#F0530A`（与 logo、图标同一口径）。

| 令牌 | 值 | 用途 |
|---|---|---|
| `--brand` | `#F0530A` | 主按钮、选中底、图标强调 |
| `--brand-hover` | 深/浅一档（映射 `--color-hover`） | 悬停 |
| `--brand-active` | 映射 `--color-active` | 按压 |
| `--brand-tint` | 映射 `--color-aux5` | 浅底、标签底 |
| `--brand-ring` | `rgba(240,83,10,.18)` | 聚焦环 2px |
| `--brand-on` | 映射 `--color-onbrand` | 橙底之上的文字（承白档） |

> `#F0530A` 上白字对比度 3.54:1，**不满足正文级 AA**。14px 正文与小字号按钮必须改用更深一档 `#C63F00`（白字 5.07:1，派生值，按对比度计算得出）；`#F0530A` 只用于 ≥16px/600 的文字、纯图形与选中底。

## 3. 中性与语义色

| 令牌 | 映射 | 用途 |
|---|---|---|
| `--text-title` | `--color-bk1` | 标题 |
| `--text-body` | `--color-font1` | 正文 |
| `--text-caption` | `--color-font2` | 辅助 |
| `--text-inverse` | `--color-white` | 反白 |
| `--surface-page` | `--color-bk10` | 页面底 |
| `--surface-card` | `--color-white` | 卡片 |
| `--line` / `--line-strong` | `--color-border` / `--color-border1` | 描边 |
| `--fill-hover` | `--color-surface-subtle` | 悬停底 |
| `--state-success` | `--color-success` | 已完成 |
| `--state-warning` | `--color-warning` | 待处理 |
| `--state-danger` | `--color-error` | 异常 |
| `--state-info` | `--color-main` | 中性信息（项目无独立 info 色板，沿用主色） |

状态含义全站唯一：待处理 = warning / 进行中 = brand / 已完成 = success / 异常 = danger。

## 4. 尺度

- **圆角采用项目 P0 拍板档 `4 / 8 / 12`**（`--radius-sm / --radius-md / --radius-lg`），卡片取 8，不用 ui-kit 模板的 6 档。这条是历史决定，改动需重新拍板。
- 间距阶梯：`4 / 8 / 12 / 16 / 24 / 32`。
- 字号：`12 / 13 / 14 / 16 / 20 / 24`（px），正文不小于 12px。
- 字族：`"PingFang SC","Microsoft YaHei",system-ui,-apple-system,sans-serif`。
- 阴影：`--shadow-card` 映射 `--shadow-1`，`--shadow-float` 映射 `--shadow-2`；二选一，不叠加。
- 动效：`@anim-time-fn-easing: cubic-bezier(.38,0,.24,1)`，时长 0.2s / 0.24s / 0.28s 三档（`variables.less` 已定）。

## 5. 组件库接线

- TDesign 只改它自己的 `--td-*` 变量（`--td-brand-color`、`--td-text-color-primary`、`--td-radius-default`），通过 `theme/lib-bridge.less` 把 `--brand` 接进去，页面不改。
- Element Plus 端（若同仓引用）：只改 `--el-*`，不覆盖内部类。
- 禁止新增 `:deep()` 穿透、禁止 `!important`；组件不满足需求就包一层项目组件。

## 6. 禁止清单

渐变文字、紫蓝渐变按钮、毛玻璃滥用、emoji 当图标、假状态徽章与闪烁小圆点、卡片套卡片超两层、左侧彩色竖条强调、所有元素同一圆角、编造数据冒充真实、模板内联 `style="..."`、`:deep()` 穿透、`!important`、页面裸 hex、标尺外散值、橙底 14px 白字。

## 7. 验收门禁

- 样式守卫：本次新增裸色、裸 px、`!important` 为 0。
- 布局门禁：1280 / 1366 / 1440 / 1920 四档 `document.body.scrollWidth <= window.innerWidth`；侧栏 ≥1280 常显、<1280 才折叠。
- 五态齐全：空态、加载态、错误态、超长文本、超多数据。
- 截图自查：桌面与手机宽度各一张，看过再交付。

## 8. 待办

1. 把 `#F0530A` 上承载 14px 正文的按钮与文字，统一切到 `#C63F00` 档（当前部分页面仍在用主色承白）。
2. 移动端 `uni-scss/variables.scss` 与 `tokens.less` 做一次同名同值核对，避免两端漂移。