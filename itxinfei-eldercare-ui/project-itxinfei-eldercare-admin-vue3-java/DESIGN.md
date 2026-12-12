# 心飞养老院智慧管理系统 · 管理端设计规范（DESIGN.md）

> 本文件是本项目视觉的唯一依据。AI 写页面前先读它；与本文件冲突的"设计建议"一律不改。
> 由 `~/.aiglobal/ui-kit/init.ps1` 生成骨架后，按项目实际值改写（2026-11-24）。
> 详细调研与批次记录见 `docs/UI规范基线_v1.0.md`；两者冲突时以本文件为准。

## 1. 定位
- 端类型：运营后台（PC Web）
- 模式：Operate 任务型
- 组件库：TDesign Vue Next（`tdesign-vue-next ^0.25.0`）
- 技术栈：Vue 3 + TypeScript + Vite + Less

## 2. 色彩
| Token | 值 | 用途 |
|---|---|---|
| `--brand` | `#F0530A`（= `--color-main`，心飞橙） | 图形、选中底、图标、渐变；**不承白字** |
| `--brand-hover` / `--brand-active` | `#D94A08` / `#C2410C` | 图形场景悬停/按下 |
| `--brand-tint` | `#FFE3CC` | 浅底、选中底、浅色标签 |
| `--brand-on` / `-hover` / `-active` | `#C2410C` / `#B23A0A` / `#9A3408` | **承白档**：主按钮底、链接文字等白字或浅底场景，白字对比 ≥4.5:1（WCAG AA） |
| `--text-title` | `#0F172A` | 标题、关键数值 |
| `--text-body` | `#475569` | 正文 |
| `--text-caption` | `#64748B` | 次要说明（≥14px 才能用） |
| `--surface-page` | `#F8FAFC` | 页面底 |
| `--surface-card` | `#FFFFFF` | 卡片、输入面 |
| `--line` | `#E2E8F0` | 分割线、表格线 |
| `--line-strong` | `#CBD5E1` | 强分隔、输入边框 |
| `--state-success` | `#16A34A` | 成功、已完成 |
| `--state-warning` | `#D97706` | 待处理、预警 |
| `--state-danger` | `#DC2626` | 危险、失败、删除 |
| `--state-info` | `#F0530A` | 信息、进行中（沿用主色，项目无独立 info 色板） |

规则：全站只有一个强调色（心飞橙）；状态色只表达状态，不当装饰；正文对比度 ≥ 4.5:1。

## 3. 字体
- 字族：`-apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif`（`--font-sans`）。
- 字号阶梯：11/12 辅助 · **13 表格正文（compact 档）** · 14 正文/表单 · 16 区块标题 · 20+ 关键指标。
- 字重：标题 600–700，正文 400；金额与编号用 `font-variant-numeric: tabular-nums`（`--font-num`）。

## 4. 间距 / 圆角 / 阴影
- 间距只用 4 / 8 / 12 / 16 / 24 / 32（`--space-1` … `--space-6`）。
- 圆角三档：标签/小元件 4（`--radius-sm`）、**卡片与面板 8（`--radius-md`，soft 拍板档）**、大容器 12（`--radius-lg`）。
- 阴影二选一：常驻卡片 `--shadow-card`（= `--shadow-1`），浮层 `--shadow-float`（= `--shadow-2`），不叠加。
- 动效：悬停 0.15s，展开 0.2s，缓动 `cubic-bezier(.38,0,.24,1)`。

## 5. 组件规范
- 卡片：白底 + 1px `--line` 边框 + 8px 圆角 + 20px 内边距，可选 `--shadow-1`；卡片内不再嵌卡片。
- 列表页：顶部页面标题头（`.itxinfei-eldercare-page-head`）+ 工具条 + 卡片化表格容器（`.itxinfei-eldercare-card`）；表格正文 13px（`.itxinfei-eldercare-table`），表头底 `#F8FAFC`、行 hover `#F1F5F9`。
- 表单：控件高 32；label 右对齐，宽度 **96px（长标签 120px）**，按最长标签定档；错误就地提示。
- 底部操作条：高 56px、顶部 1px 分隔、按钮右对齐（sticky）。
- 按钮：主按钮高 40，次按钮 32/40；同排间距 8；危险操作用文字按钮。
- 标签：浅底深字（`--brand-tint` + `--brand-on`），圆角 4。
- 空态：一句说明 + 一个引导动作，禁止纯图标白屏。
- 反馈：成功/失败用 Message，停留 ≥ 2s；文案写清"发生了什么 + 怎么办"。

## 6. 禁用清单
渐变文字、紫蓝渐变按钮、毛玻璃、emoji 当图标、假状态徽章与闪烁小圆点、
卡片套卡片超过两层、左侧彩色竖条当强调、所有元素同一个圆角、
编造数据冒充真实、"现代化/简洁/优雅"这类空话。

## 7. 落地位置
- token 定义：`src/style/tokens.less`（语义层）→ 字面色板 `src/style/theme/default.less`
- 组件库接线：`src/style/theme/lib-bridge.less`（心飞橙色阶，由 ui-kit 骨架改造）
- 通用类库：`src/style/itxinfei-eldercare-ui.less`
- 页面局部样式：各页面 scoped 样式，只允许 `var()` 取值
- 守卫：`stylelint.config.js`（裸值必须为 0；迁移期可先 warning，清零后切 error）

## 8. 验收
```bash
npx stylelint "src/**/*.{vue,less}"        # 新增裸值 0
python ~/.aiglobal/ui-kit/audit.py .        # 得分环比不下降
```
