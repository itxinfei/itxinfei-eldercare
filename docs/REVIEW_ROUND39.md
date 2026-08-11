# 第三十九轮审查结果（前端金额精度与表单验证安全深度审计）

> 本轮重点：前端金额计算精度（decimalsReplenish、Number()、toFixed）、表单验证规则（validate.ts）、金额输入控件安全（t-input-number）、按钮级权限指令（v-has-role）、文件上传安全（t-upload）、XSS 防护（HTML 转义）、退款按钮前端校验、金额显示格式化一致性。

---

## 一、前端金额计算精度审计

### 1.1 金额格式化函数分析

**文件**：`utils/index.ts:198-224`

```typescript
// 钱数自动补充两位小数
export function decimalsReplenish(value) {
  value = typeof value === 'string' ? Number(value) : value
  if (!value) return '0.00'

  value = value.toFixed(2)
  const intPart = Math.trunc(value) // 获取整数部分
  let intPartFormat = intPart.toString().replace(/(\d)(?=(?:\d{3})+$)/g, '$1,') // 将整数部分逢三一断
  if (value < 0 && value > -1) {
    intPartFormat = `-${intPartFormat}`
  }
  // 去除，分隔符
  if (intPartFormat.indexOf(',') !== -1) {
    intPartFormat = intPartFormat.split(',').join('')
  }

  let floatPart = '.00' // 预定义小数部分
  const value2Array = value.split('.')
  // =2表示数据有小数位
  if (value2Array.length === 2) {
    floatPart = value2Array[1].toString() // 拿到小数部分
    if (floatPart.length === 1) {
      return `${intPartFormat}.${floatPart}0`
    }
    return `${intPartFormat}.${floatPart}`
  }
  return intPartFormat + floatPart
}
```

**使用统计**：该函数在 **50+ 处**被调用，涉及退款、账单、订单、退住清算、入住配置等所有金额显示场景。

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **Math.trunc(value) 传入字符串** | `toFixed()` 返回字符串，`Math.trunc('1.50')` 返回 1，但 `Math.trunc('abc')` 返回 NaN | 先转 Number 再 trunc |
| 2 | **千分位格式化后立即去除** | 代码先添加千分位分隔符（`,`），然后又立即去除，逻辑冗余且混乱 | 直接输出无千分位格式，或保留千分位 |
| 3 | **NaN 处理缺失** | `Number('abc')` 返回 NaN，`!value` 对 NaN 返回 true，返回 '0.00'，掩盖错误 | 添加 `Number.isNaN()` 检查 |
| 4 | **负数边界判断冗余** | `value < 0 && value > -1` 判断无意义，因为前面已经 `toFixed(2)` | 简化逻辑 |
| 5 | **返回值类型不一致** | 函数返回字符串，但部分场景需要数值计算 | 明确函数职责：仅用于显示格式化 |

### 1.2 金额计算中的 Number() 使用

**扫描结果**：**40+ 处**使用 `Number()` 进行类型转换

| 文件 | 行号 | 使用场景 | 风险 |
|---|---|---|---|
| `financing/prestore/components/DialogFrom.vue` | 244 | `Number(formData.value.rechargeAmount)` | 充值金额转换 |
| `synergy/apply/components/AdjustBill.vue` | 221,232,259,271,280 | 退住清算金额计算 | 多处累加 |
| `enterQuit/enter/components/BillDetails.vue` | 299-326 | 账单金额计算 | 直接相加 |
| `synergy/apply/components/ApproveBill.vue` | 206 | 审批金额计算 | 金额累加 |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **浮点数精度丢失** | `0.1 + 0.2 = 0.30000000000000004`，直接 `Number()` 相加可能导致金额误差 0.01 元 | 使用整数（分）计算，或 Decimal.js |
| 2 | **NaN 传播** | `Number('')` 返回 0，`Number('abc')` 返回 NaN，`Number(null)` 返回 0 | 添加输入校验 |
| 3 | **无上限校验** | 前端未对金额上限进行校验，后端虽有校验但前端可绕过 | 添加金额上限校验 |

### 1.3 toFixed() 使用分析

**扫描结果**：**10+ 处**使用 `toFixed()`

| 文件 | 行号 | 使用场景 | 风险 |
|---|---|---|---|
| `utils/charts.ts` | 39 | `Number((Math.random() * num).toFixed(0))` | 图表数据生成 |
| `utils/index.ts` | 203 | `value.toFixed(2)` | 金额格式化 |
| `monitor/index.vue` | 119 | `(bytes / Math.pow(1024, idx)).toFixed(2)` | 字节格式化 |
| `enterQuit/enter/components/BillDetails.vue` | 321 | `).toFixed(2)` | 账单金额 |

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **toFixed 返回字符串** | `toFixed()` 返回字符串类型，直接参与数学运算可能导致字符串拼接 | 先计算再格式化 |
| 2 | **四舍五入规则不一致** | JavaScript `toFixed` 采用"银行家舍入"（四舍六入五成双），与财务"四舍五入"不同 | 使用自定义舍入函数 |

---

## 二、表单验证规则审计

### 2.1 验证函数清单

**文件**：`utils/validate.ts`

| 函数 | 功能 | 使用次数 | 评分 |
|---|---|---|---|
| `validatePhone` | 手机号验证 | 10+ | ⭐⭐⭐⭐ |
| `validateIdentityCard` | 身份证格式验证 | 5+ | ⭐⭐⭐ |
| `validateIdentityNum` | 数字验证 | 3+ | ⭐⭐⭐⭐ |
| `validateCode` | 验证码验证 | 2+ | ⭐⭐⭐⭐ |
| `validatePasswordL` | 密码长度验证 | 5+ | ⭐⭐⭐⭐ |
| `validatePasswordN` | 密码数字验证 | 3+ | ⭐⭐⭐⭐ |
| `validatePasswordLc` | 密码小写验证 | 3+ | ⭐⭐⭐⭐ |
| `validatePasswordUc` | 密码大写验证 | 3+ | ⭐⭐⭐⭐ |
| `isCardID` | 严格身份证验证 | 1 | ⭐⭐⭐⭐⭐ |
| `validateNum` | 数字范围验证 | 5+ | ⭐⭐⭐⭐ |
| `validateText` | 文本长度验证 | 10+ | ⭐⭐⭐⭐ |

### 2.2 手机号验证分析

**文件**：`utils/validate.ts:59-68`

```typescript
export const validatePhone = (val) => {
  if (val !== undefined && val !== '') {
    const reg =
      /^(13[0-9]|14[01456879]|15[0-35-9]|16[2567]|17[0-8]|18[0-9]|19[0-35-9])\d{8}$/
    if (reg.test(val)) {
      return true
    }
    return false
  }
  return true  // ← 空值返回 true
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **空值返回 true** | 空值时返回 `true`，配合 `required: true` 使用，但单独使用时空值会通过 | 改为返回 false 或添加参数控制 |
| 2 | **正则未覆盖新号段** | 148、195、197 等新号段未覆盖 | 更新正则或使用宽松验证 |
| 3 | **未去除空格** | 用户输入 `138 0000 0000` 会验证失败 | 先去除空格再验证 |

### 2.3 身份证验证分析

**文件**：`utils/validate.ts:93-112`

```typescript
// 简单格式验证
export const validateIdentityCard = (value) => {
  const accountreg = /(^\d{15}$)|(^\d{17}(\d|X|x)$)/g
  if (accountreg.test(value)) {
    return true
  }
  return false
}

// 数字校验
export const validateIdentityNum = (value) => {
  if (Number.isNaN(value)) {
    return false
  }
  const accountreg = /^[0-9]*$/
  if (accountreg.test(value)) {
    return true
  }
  return false
}
```

**文件**：`utils/validate.ts:167-244`

```typescript
// 严格身份证验证（含城市码、出生日期校验）
export const isCardID = (sId) => {
  if (!/^\d{6}(18|19|20)?\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}(\d|X)$/i.test(sId)) {
    return false
  }
  // 城市码验证
  const aCity = { 11: '北京', ... }
  if (!aCity[parseInt(sId.substr(0, 2))]) {
    return false
  }
  // 出生日期验证
  const sBirthday = `...`
  const d = new Date(sBirthday)
  if (sBirthday !== `${d.getFullYear()}/${d.getMonth() + 1}/${d.getDate()}`) {
    return false
  }
  return true
}
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **两个身份证验证函数并存** | `validateIdentityCard` 只做格式校验，`isCardID` 做严格校验，使用不一致 | 统一使用 `isCardID` |
| 2 | **校验码验证被注释** | `isCardID` 中最后的校验码验证被注释掉，无法识别伪造身份证 | 启用校验码验证 |
| 3 | **`\d` 匹配 Unicode 数字** | `\d` 在某些正则引擎中匹配 Unicode 数字，可能导致误判 | 使用 `[0-9]` 替代 `\d` |

### 2.4 充值金额验证分析

**文件**：`financing/prestore/components/DialogFrom.vue:161-174`

```typescript
rechargeAmount: [
  {
    required: true,
    message: '充值金额为空，请输入充值金额',
    type: 'error',
    trigger: 'blur'
  },
  {
    validator: (val) => val >= 0.01,
    message: '充值金额为空，请输入充值金额',
    type: 'error',
    trigger: 'change'
  }
]
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无上限校验** | 充值金额无上限，恶意用户可输入 `999999999` | 添加上限校验（如 100 万） |
| 2 | **无小数位数限制** | 虽然 `t-input-number` 设置 `decimal-places="2"`，但校验未限制 | 添加小数位数校验 |
| 3 | **校验消息重复** | 两个校验规则的消息完全相同 | 区分"为空"和"过小"的消息 |

---

## 三、金额输入控件安全

### 3.1 t-input-number 使用分析

**文件**：`financing/prestore/components/DialogFrom.vue:59-67`

```vue
<t-input-number
  v-model="formData.rechargeAmount"
  :min="0"
  :step="10"
  placeholder="0.00"
  :decimal-places="2"
  @blur="textBlurPrice"
  @change="textBlurPrice"
></t-input-number>
```

**设计亮点**：
- ✅ 设置 `min="0"` 防止负数
- ✅ 设置 `decimal-places="2"` 限制小数位数
- ✅ 设置 `step="10"` 控制步进

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **无 max 属性** | 可输入任意大的金额 | 添加 `max` 属性 |
| 2 | **textBlurPrice 函数逻辑缺陷** | 仅处理 `< 0` 的情况，未处理 `null`/`undefined` | 完善边界处理 |
| 3 | **Number() 转换风险** | `Number(formData.value.rechargeAmount)` 可能返回 NaN | 添加 NaN 检查 |

**文件**：`financing/prestore/components/DialogFrom.vue:243-252`

```typescript
const textBlurPrice = () => {
  const data = Number(formData.value.rechargeAmount)
  minNum(data)
}
// 当前输入的金额小于0的时候显示0.00
const minNum = (val) => {
  if (val < 0) {
    formData.value.rechargeAmount = '0.00'
  }
}
```

**问题**：
- ❌ `Number('')` 返回 0，`Number('abc')` 返回 NaN
- ❌ `NaN < 0` 返回 false，不会触发重置
- ❌ 赋值字符串 `'0.00'` 给 `t-input-number`，类型不一致

---

## 四、按钮级权限指令审计

### 4.1 v-has-role 指令分析

**文件**：`utils/permission.ts`

```typescript
import { useUserStore } from '@/store'
// 用来控制权限配置的按钮显示
export const hasRole = {
  install: (app: any) => {
    app.directive('v-has-role', {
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

**设计亮点**：
- ✅ 基于后端返回的 `routeNewButton` 权限列表
- ✅ 无权限时移除 DOM 元素（不仅是隐藏）

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **前端权限可被绕过** | 用户可通过开发者工具修改 DOM 或 JS 绕过前端权限 | 前端权限仅用于 UI，后端必须校验 |
| 2 | **无权限时移除 DOM** | 用户可通过浏览器开发者工具恢复被移除的元素 | 使用 `display: none` 或禁用按钮 |
| 3 | **未监听权限变化** | 权限变化时不会重新渲染 | 添加 `updated` 钩子 |

### 4.2 退款按钮前端校验

**文件**：`order/order/components/TableList.vue:34-43`

```vue
<a
  class="font-bt"
  :class="
    (row.status === 1 && !row.refundRecordVo.refundStatus) ||
    (row.status === 1 && row.refundRecordVo.refundStatus === 3) ||
    row.status === 2
      ? ''
      : 'disabled'
  "
  @click="handleRefund(row)"
  >退款</a
>
```

**设计亮点**：
- ✅ 根据订单状态和退款状态动态禁用退款按钮
- ✅ `status === 1`（已支付）且无退款记录时可退款
- ✅ `refundStatus === 3`（退款失败）时可再次退款

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **前端校验可绕过** | 用户可通过开发者工具移除 `disabled` class | 后端必须校验订单状态 |
| 2 | **未校验金额** | 前端未校验退款金额是否超过可退余额 | 后端必须校验金额 |
| 3 | **未校验登录态** | 前端未校验用户登录状态和权限 | 后端必须校验登录态 |

---

## 五、文件上传安全

### 5.1 上传组件使用统计

**扫描结果**：**10+ 处**使用 `t-upload` 组件

| 文件 | 用途 | accept | size-limit | 评分 |
|---|---|---|---|---|
| `financing/prestore/components/DialogFrom.vue` | 充值凭证 | `.jpg,.jpeg,.png` | 2MB | ⭐⭐⭐⭐ |
| `user/personal/index.vue` | 头像上传 | `.jpg,.jpeg,.png` | 2MB | ⭐⭐⭐⭐ |
| `synergy/apply/components/ApplyBaseInfo.vue` | 退住凭证 | — | — | ⭐⭐⭐ |

### 5.2 上传安全分析

**文件**：`financing/prestore/components/DialogFrom.vue:70-83`

```vue
<t-upload
  ref="uploadRef"
  v-model="photoFile"
  action="api/common/upload"
  :autoUpload="autoUpload"
  theme="image"
  :size-limit="sizeLimit"
  tips="图片大小不超过2M,仅支持上传PNG JPG JPEG类型图片"
  accept=".jpg,.jpeg,.png"
  :before-upload="beforeUpload"
  @remove="remove"
  @fail="handleFail"
  @success="handleSuccess"
></t-upload>
```

**设计亮点**：
- ✅ 限制文件类型（`accept`）
- ✅ 限制文件大小（`size-limit`）
- ✅ 前端 `before-upload` 二次校验

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **前端校验可绕过** | 用户可通过开发者工具修改 `accept` 和 `size-limit` | 后端必须校验文件类型和大小 |
| 2 | **未校验文件内容** | 前端仅校验扩展名，可伪造图片文件上传恶意脚本 | 后端校验文件内容（Magic Number） |
| 3 | **上传路径可控** | `action="api/common/upload"` 固定，但未校验上传路径 | 后端限制上传路径 |
| 4 | **文件名未处理** | 未处理文件名，可能导致路径遍历攻击 | 后端重命名文件 |

---

## 六、XSS 防护审计

### 6.1 v-html 使用分析

**扫描结果**：**1 处**使用 `v-html`

| 文件 | 行号 | 用途 | 风险 |
|---|---|---|---|
| `layouts/components/EaseRequest.vue` | 108 | 渲染 HTML 内容 | 存储型 XSS |

**文件**：`utils/index.ts:95`

```typescript
// 修改点：转义 HTML 特殊字符，防御 v-html 渲染 API 响应 JSON 时的存储型 XSS
```

**设计亮点**：
- ✅ 已添加 HTML 特殊字符转义，防御存储型 XSS

### 6.2 其他 XSS 风险点

**扫描结果**：**0 处**使用 `v-text`、`innerHTML`、`dangerouslySetInnerHTML`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **API 响应直接渲染** | 部分页面直接渲染 API 返回的文本内容，未做转义 | 使用 `{{ }}` 插值表达式自动转义 |
| 2 | **URL 参数未编码** | 37 处 URL 参数未编码（第 25 轮已发现） | 使用 `encodeURIComponent` |

---

## 七、退款按钮前端校验一致性

### 7.1 退款按钮状态逻辑

**文件**：`order/order/components/TableList.vue:34-43`

```typescript
// 退款按钮启用条件：
(row.status === 1 && !row.refundRecordVo.refundStatus) ||  // 已支付且无退款记录
(row.status === 1 && row.refundRecordVo.refundStatus === 3) ||  // 已支付且退款失败
row.status === 2  // 已完成
```

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **退款中状态未禁用** | `refundStatus === 1`（退款中）时按钮未禁用，用户可重复发起退款 | 添加 `refundStatus === 1` 禁用逻辑 |
| 2 | **退款成功未禁用** | `refundStatus === 2`（退款成功）时按钮未禁用 | 添加 `refundStatus === 2` 禁用逻辑 |
| 3 | **已完成订单可退款** | `status === 2`（已完成）时按钮启用，但后端可能不允许 | 与后端对齐退款规则 |

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| 🔴 P1 | 金额计算使用浮点数直接相加，存在精度丢失风险（0.1 + 0.2 ≠ 0.3） | `AdjustBill.vue` / `ApproveBill.vue` / `BillDetails.vue` | 金额误差 0.01 元，对账不一致 |
| ⚠️ P2 | `decimalsReplenish` 函数千分位格式化后立即去除，逻辑冗余 | `utils/index.ts:205-212` | 代码混乱、维护困难 |
| ⚠️ P2 | `decimalsReplenish` 函数未处理 NaN，返回 '0.00' 掩盖错误 | `utils/index.ts:200-201` | 错误数据被静默处理 |
| ⚠️ P2 | 两个身份证验证函数并存（`validateIdentityCard` / `isCardID`），使用不一致 | `utils/validate.ts:93,167` | 验证强度不一致 |
| ⚠️ P2 | `isCardID` 校验码验证被注释，无法识别伪造身份证 | `utils/validate.ts:225-241` | 伪造身份证可通过验证 |
| ⚠️ P2 | 充值金额无上限校验，可输入任意大金额 | `DialogFrom.vue:161-174` | 恶意输入风险 |
| ⚠️ P2 | `t-input-number` 未设置 `max` 属性 | `DialogFrom.vue:59-67` | 可输入任意大金额 |
| ⚠️ P2 | `textBlurPrice` 函数未处理 NaN，`NaN < 0` 返回 false | `DialogFrom.vue:243-252` | 异常输入无法拦截 |
| ⚠️ P2 | 退款按钮前端校验可绕过（`disabled` class 可移除） | `TableList.vue:34-43` | 用户可重复发起退款 |
| ⚠️ P2 | 退款中状态（`refundStatus === 1`）时退款按钮未禁用 | `TableList.vue:34-43` | 用户可重复发起退款 |
| ⚠️ P2 | 文件上传前端校验可绕过（`accept` 和 `size-limit` 可修改） | `DialogFrom.vue:70-83` | 恶意文件上传风险 |
| ⚠️ P2 | 文件上传未校验文件内容（Magic Number） | `DialogFrom.vue` | 伪造图片上传恶意脚本 |
| ⚠️ P2 | 手机号验证空值返回 `true`，单独使用时空值通过 | `utils/validate.ts:59-68` | 验证逻辑缺陷 |
| ⚠️ P2 | 手机号正则未覆盖新号段（148、195、197） | `utils/validate.ts:62` | 新号段无法通过验证 |
| ⚠️ P2 | `v-has-role` 指令无权限时移除 DOM，用户可恢复 | `utils/permission.ts:17-21` | 前端权限被绕过 |
| ⚠️ P2 | `v-has-role` 指令未监听权限变化 | `utils/permission.ts` | 权限变化不重新渲染 |
| ⚠️ P2 | 充值金额校验消息重复（"为空"和"过小"消息相同） | `DialogFrom.vue:161-174` | 用户体验差 |
| — | 金额格式化函数统一使用 `decimalsReplenish` | 50+ 处 | ✅ 一致性良好 |
| ✅ 通过 | XSS 防护（HTML 转义） | `utils/index.ts:95` | ✅ 防御存储型 XSS |
| ✅ 通过 | 文件上传限制类型和大小 | `DialogFrom.vue:70-83` | ✅ 基础防护 |
| ✅ 通过 | 退款按钮根据订单状态动态禁用 | `TableList.vue:34-43` | ✅ 基础防护 |

### 8.2 前端金额与验证检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **金额计算精度** | ❌ 失败 | 浮点数直接相加，存在 0.01 元误差风险 |
| **金额格式化** | ⚠️ 部分 | `decimalsReplenish` 统一使用，但逻辑冗余 |
| **金额输入校验** | ⚠️ 部分 | 有最小值校验，无上限校验 |
| **手机号验证** | ⚠️ 部分 | 正则覆盖不全，空值处理缺陷 |
| **身份证验证** | ⚠️ 部分 | 两个函数并存，校验码验证被注释 |
| **按钮级权限** | ⚠️ 部分 | 前端权限可被绕过，后端必须校验 |
| **文件上传安全** | ⚠️ 部分 | 前端校验可绕过，后端必须校验 |
| **XSS 防护** | ✅ 通过 | HTML 转义已添加 |
| **退款按钮校验** | ⚠️ 部分 | 退款中状态未禁用 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **修复金额计算精度**：使用整数（分）计算，或引入 Decimal.js
- [ ] **修复退款按钮状态**：退款中（`refundStatus === 1`）和退款成功（`refundStatus === 2`）时禁用按钮
- [ ] **添加充值金额上限校验**：前端添加 `max` 属性，后端添加上限校验
- [ ] **修复 `textBlurPrice` 函数**：添加 NaN 检查

### 9.2 短期（1-2 周）

- [ ] **统一身份证验证**：统一使用 `isCardID`，启用校验码验证
- [ ] **修复 `decimalsReplenish` 函数**：添加 NaN 检查，简化千分位逻辑
- [ ] **更新手机号正则**：覆盖新号段（148、195、197）
- [ ] **修复 `v-has-role` 指令**：使用 `display: none` 替代移除 DOM
- [ ] **添加文件内容校验**：后端校验文件 Magic Number

### 9.3 中期（1-2 月）

- [ ] **统一金额格式化**：抽取金额格式化工具函数，统一千分位、小数位数
- [ ] **添加金额输入组件**：封装金额输入组件，统一校验规则
- [ ] **添加表单验证规则库**：统一表单验证规则，避免重复定义
- [ ] **添加权限变化监听**：`v-has-role` 指令添加 `updated` 钩子

### 9.4 长期（2-3 月）

- [ ] **引入 Decimal.js**：彻底解决浮点数精度问题
- [ ] **添加前端安全扫描**：集成 ESLint 安全插件
- [ ] **添加文件上传病毒扫描**：集成 ClamAV 等病毒扫描服务
- [ ] **添加前端监控**：监控金额计算异常、表单验证失败

---

## 十、附录：最佳实践示例

### 10.1 正确的金额计算（使用整数）

```typescript
// 将元转换为分（整数）进行计算
function yuanToFen(yuan: number): number {
  return Math.round(yuan * 100)
}

// 将分转换为元（字符串）
function fenToYuan(fen: number): string {
  return (fen / 100).toFixed(2)
}

// 金额相加
function addAmount(a: number, b: number): number {
  return yuanToFen(a) + yuanToFen(b)
}

// 使用示例
const total = addAmount(0.1, 0.2)  // 30 分 = 0.30 元
console.log(fenToYuan(total))  // "0.30"
```

### 10.2 修复后的 decimalsReplenish

```typescript
export function decimalsReplenish(value: number | string): string {
  // 转换为数字
  const num = typeof value === 'string' ? Number(value) : value
  
  // 处理 NaN 和无效值
  if (Number.isNaN(num) || num === null || num === undefined) {
    return '0.00'
  }
  
  // 处理 0
  if (num === 0) {
    return '0.00'
  }
  
  // 保留两位小数
  const fixed = num.toFixed(2)
  
  // 分割整数和小数部分
  const [intPart, floatPart] = fixed.split('.')
  
  // 添加千分位分隔符
  const intFormatted = intPart.replace(/(\d)(?=(?:\d{3})+$)/g, '$1,')
  
  return `${intFormatted}.${floatPart}`
}
```

### 10.3 修复后的 textBlurPrice

```typescript
const textBlurPrice = () => {
  const raw = formData.value.rechargeAmount
  const num = Number(raw)
  
  // 处理 NaN 和负数
  if (Number.isNaN(num) || num < 0) {
    formData.value.rechargeAmount = 0
    return
  }
  
  // 处理上限
  const MAX_AMOUNT = 1000000  // 100 万
  if (num > MAX_AMOUNT) {
    formData.value.rechargeAmount = MAX_AMOUNT
    MessagePlugin.warning(`充值金额不能超过 ${MAX_AMOUNT} 元`)
    return
  }
}
```

### 10.4 修复后的退款按钮状态

```vue
<a
  class="font-bt"
  :class="canRefund(row) ? '' : 'disabled'"
  @click="handleRefund(row)"
  >退款</a
>

<script setup>
const canRefund = (row) => {
  // 已支付且无退款记录
  if (row.status === 1 && !row.refundRecordVo?.refundStatus) {
    return true
  }
  // 已支付且退款失败（可再次退款）
  if (row.status === 1 && row.refundRecordVo?.refundStatus === 3) {
    return true
  }
  // 已完成且无退款记录
  if (row.status === 2 && !row.refundRecordVo?.refundStatus) {
    return true
  }
  return false
}
</script>
```

### 10.5 修复后的 v-has-role 指令

```typescript
export const hasRole = {
  install: (app: any) => {
    app.directive('v-has-role', {
      mounted(el: any, binding: any) {
        checkPermission(el, binding)
      },
      updated(el: any, binding: any) {
        checkPermission(el, binding)
      }
    })
  }
}

function checkPermission(el: any, binding: any) {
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
    // 使用 display: none 替代移除 DOM
    el.style.display = 'none'
    // 或者禁用按钮
    // el.disabled = true
    // el.classList.add('disabled')
  } else {
    el.style.display = ''
  }
}
```

---

_本轮审查方式：前端金额计算精度审计（decimalsReplenish、Number()、toFixed）+ 表单验证规则审计（validate.ts 12 个函数）+ 金额输入控件安全审计（t-input-number）+ 按钮级权限指令审计（v-has-role）+ 文件上传安全审计（t-upload 10+ 处）+ XSS 防护审计（v-html 1 处）+ 退款按钮前端校验一致性审计。_
