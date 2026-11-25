/**
 * UI 守卫层 —— 由 ~/.aiglobal/ui-kit/init.ps1 骨架合并进项目既有配置。
 *
 * 当前迁移期（存量清零中）：
 *  - 只约束「颜色 / 背景 / 圆角 / 阴影」域；padding/margin/gap 暂不约束（存量极大，按需推进）。
 *  - url(...) 图片背景不做 token 化，全局豁免。
 *  - !important 先 warning，逐处评估能否改用 --td-* 覆盖后再切 error。
 * 存量清零完成后把两处 severity 改为 error。
 */
const strictProps = [
  "/color$/",
  "fill",
  "stroke",
  "border-radius",
  "box-shadow"
];

const ignoreValues = [
  "transparent",
  "currentColor",
  "inherit",
  "none",
  "auto",
  "unset",
  "initial",
  "0",
  "0px",
  "100%",
  "50%",
  "/url\\(/"
];

module.exports = {
  defaultSeverity: "error",
  extends: ["stylelint-config-prettier"],
  plugins: ["stylelint-less", "stylelint-declaration-strict-value"],
  rules: {
    "scale-unlimited/declaration-strict-value": [
      strictProps,
      {
        ignoreValues,
        severity: "warning",
        message:
          "禁止裸值：颜色用 var(--brand)/var(--color-*)，圆角用 var(--radius-*)，阴影用 var(--shadow-*)"
      }
    ],
    "declaration-no-important": [
      true,
      {
        severity: "warning",
        message: "不要用 !important：优先 var(--td-*) 覆盖或换用组件插槽"
      }
    ]
  },
  ignoreFiles: [
    "src/style/tokens.less",
    "src/style/theme/**",
    "src/style/font-family.less",
    "src/assets/**",
    "node_modules/**",
    "dist/**",
    "**/*.min.css"
  ]
};
