# 第三十二轮审查结果（前端性能优化深度审查 + 前端无障碍与国际化审查 + uniapp小程序端深度审查）

> 本轮重点：路由懒加载与代码分割审计、图片懒加载与骨架屏审计、无障碍（a11y）与国际化（i18n）审查、uniapp小程序端Vuex Store设计、请求拦截器、健康数据模块、工具函数规范。

---

## 一、前端性能优化深度审查

### 1.1 路由懒加载与代码分割审计

#### 1.1.1 路由懒加载统计

**审查范围**：`src/router/modules/`（7 个路由文件）

| 文件 | 路由数量 | 懒加载数量 | 懒加载率 | 评分 |
|---|---|---|---|---|
| `base.ts` | 1 | 1 | 100% | ⭐⭐⭐⭐⭐ |
| `components.ts` | 50+ | 50+ | 100% | ⭐⭐⭐⭐⭐ |
| `ai.ts` | 2 | 2 | 100% | ⭐⭐⭐⭐⭐ |
| `video.ts` | 1 | 1 | 100% | ⭐⭐⭐⭐⭐ |
| `dining.ts` | 3 | 3 | 100% | ⭐⭐⭐⭐⭐ |
| `monitor.ts` | 1 | 1 | 100% | ⭐⭐⭐⭐⭐ |
| `others.ts` | 0（全部注释） | 0 | — | ⭐⭐⭐⭐⭐（死代码已清理） |

**结论**：✅ **路由懒加载率 100%**，所有路由均使用 `() => import()` 动态导入。

#### 1.1.2 路由配置问题

**问题 1**：`others.ts` 全部路由已注释（死代码）

```typescript
// others.ts 全部内容已注释
// export default [
//   {
//     path: '/defaults',
//     ...
//   }
// ]
```

**建议**：删除 `others.ts` 文件或清空导出，避免后续维护时产生困惑。

**问题 2**：`components.ts` 第 300 行路由被注释

```typescript
// component: () => import('@/pages/order/order/index.vue'),
```

**影响**：路由功能已禁用，但代码残留。

**问题 3**：重复路由定义

| 路径 | 出现次数 | 文件 |
|---|---|---|
| `@/pages/enterQuit/enter/index.vue` | 2 次 | `components.ts:60,69` |
| `@/pages/enterQuit/quit/index.vue` | 2 次 | `components.ts:87,96` |
| `@/pages/liveIn/bed/houseType/index.vue` | 3 次 | `components.ts:158,169,552` |
| `@/pages/liveIn/contract/index.vue` | 2 次 | `components.ts:129,139` |
| `@/pages/financing/bill/index.vue` | 4 次 | `components.ts:347,354,371,378` |
| `@/pages/synergy/backlog/index.vue` | 2 次 | `components.ts:502,511` |

**分析**：部分路由通过 `parent` 字段实现多级菜单，属于正常设计。但需确认是否有冗余。

### 1.2 图片懒加载与骨架屏审计

#### 1.2.1 图片懒加载

**审计结果**：❌ **无图片懒加载**

| 图片使用方式 | 文件数 | 建议 |
|---|---|---|
| `<img src="...">` | 0 | — |
| `<img loading="lazy">` | 0 | 添加 `loading="lazy"` |
| `<t-image>` | 0 | — |
| `v-lazy` / `IntersectionObserver` | 0 | 引入 vue-lazyload |

**uniapp 端图片统计**：

| 图片使用方式 | 文件数 | 建议 |
|---|---|---|
| `<image src="...">` | 20+ | 添加 `lazy-load` 属性 |
| `<image lazy-load>` | 0 | uniapp 原生支持 `lazy-load` |

**建议**：
- **管理端**：为 `<img>` 添加 `loading="lazy"` 或使用 `vue-lazyload` 插件
- **uniapp 端**：为 `<image>` 添加 `lazy-load` 属性

#### 1.2.2 骨架屏

**审计结果**：❌ **无骨架屏组件**

| 骨架屏使用 | 文件数 | 建议 |
|---|---|---|
| `<t-skeleton>` | 0 | 引入 TDesign `t-skeleton` |
| 自定义骨架屏 | 0 | 创建 `Skeleton.vue` 组件 |

**建议**：为列表页、详情页添加骨架屏，提升加载体验。

### 1.3 构建性能审计

#### 1.3.1 依赖分析

**`package.json` 依赖统计**：

| 类别 | 依赖 | 版本 | 评分 |
|---|---|---|---|
| 框架 | vue | ^3.2.31 | ⭐⭐⭐⭐ |
| UI 库 | tdesign-vue-next | ^0.25.0 | ⭐⭐⭐⭐ |
| 状态管理 | pinia | ^2.0.11 | ⭐⭐⭐⭐⭐ |
| 路由 | vue-router | ~4.1.5 | ⭐⭐⭐⭐ |
| HTTP 客户端 | axios | ^1.1.3 | ⭐⭐⭐⭐⭐ |
| 图表 | echarts | ^5.4.1 | ⭐⭐⭐⭐ |
| 工具库 | lodash | ^4.17.21 | ⭐⭐⭐⭐ |
| 工具库 | moment | ^2.29.4 | ⭐⭐（与 dayjs 重复） |
| 日期 | dayjs | ^1.10.6 | ⭐⭐⭐⭐⭐ |
| 进度条 | nprogress | ^0.2.0 | ⭐⭐⭐⭐ |

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **moment 与 dayjs 重复** | 移除 moment，统一使用 dayjs（体积小 200KB） |
| 2 | **未使用 Tree Shaking** | 配置 `sideEffects` 优化打包体积 |
| 3 | **无代码分割配置** | 配置 `manualChunks` 分离第三方库 |
| 4 | **无 Gzip/Brotli 压缩** | 配置 vite-plugin-compression |

#### 1.3.2 测试脚本

```json
"scripts": {
  "test": "echo \"no test specified,work in process\"",
  "test:coverage": "echo \"no test:coverage specified,work in process\""
}
```

**问题**：测试脚本为空壳，无实际测试执行。

**建议**：
- 引入 Vitest + Vue Test Utils
- 编写核心组件单元测试
- 配置覆盖率报告（istanbul/v8）

---

## 二、前端无障碍（a11y）与国际化（i18n）审查

### 2.1 无障碍（a11y）审计

#### 2.1.1 ARIA 属性统计

**审查范围**：全项目 `.vue` 文件

| ARIA 属性 | 使用次数 | 文件数 |
|---|---|---|
| `aria-label` | 0 | 0 |
| `aria-labelledby` | 0 | 0 |
| `aria-describedby` | 0 | 0 |
| `aria-hidden` | 0 | 0 |
| `role` | 0 | 0 |
| `tabindex` | 0 | 0 |

**结论**：❌ **完全无 ARIA 支持**

#### 2.1.2 无障碍问题清单

| # | 问题 | 文件 | 影响 | 建议 |
|---|---|---|---|---|
| 1 | **图片无 alt 属性** | 多个文件 | 视障用户无法理解图片内容 | 添加 `alt` 属性 |
| 2 | **表单无 label 关联** | 多个 DialogFrom 组件 | 屏幕阅读器无法识别表单 | 添加 `<label for>` |
| 3 | **按钮无 aria-label** | 多个文件 | 图标按钮无文字说明 | 添加 `aria-label` |
| 4 | **无键盘导航支持** | 全局 | 无法使用键盘操作 | 添加 `tabindex` 和键盘事件 |
| 5 | **无焦点管理** | 全局 | 弹窗打开时焦点未锁定 | 添加 `focus-trap` |
| 6 | **颜色对比度不足** | 全局 | 色盲用户无法识别 | 检查 WCAG 2.1 AA 标准 |
| 7 | **无跳过导航链接** | 全局 | 键盘用户需逐个跳过 | 添加 "Skip to content" 链接 |

#### 2.1.3 无障碍优秀示例

**文件**：`intelligence/equipment/details.vue`（部分图片有 alt）

```vue
<!-- ✅ 有 alt 属性的图片 -->
<image src="../../static/logo.png" alt="中州养老 Logo"></image>
```

**建议**：将此规范推广至全项目。

### 2.2 国际化（i18n）审计

#### 2.2.1 i18n 支持统计

**审查结果**：❌ **完全无 i18n 支持**

| i18n 特性 | 状态 | 说明 |
|---|---|---|
| `vue-i18n` | ❌ 未安装 | 未在 `package.json` 中 |
| `useI18n()` | ❌ 未使用 | 0 处使用 |
| `$t()` | ❌ 未使用 | 0 处使用 |
| 语言包 | ❌ 不存在 | 无 `locales/` 目录 |

#### 2.2.2 硬编码中文文本统计

**问题**：全项目硬编码中文文本，无法支持多语言。

| 类别 | 硬编码示例 | 数量 |
|---|---|---|
| 路由标题 | `title: '工作台'` | 50+ |
| 按钮文本 | `新增`、`编辑`、`删除` | 100+ |
| 提示文案 | `操作成功`、`删除失败` | 50+ |
| 表单标签 | `姓名`、`手机号` | 200+ |
| 表格列标题 | `订单号`、`创建时间` | 100+ |

**建议**：
- 安装 `vue-i18n` 插件
- 创建 `src/locales/zh-CN.ts` 和 `src/locales/en-US.ts`
- 替换所有硬编码文本为 `$t('key')`

---

## 三、uniapp 小程序端深度审查

### 3.1 页面结构审计

#### 3.1.1 页面统计

| 类型 | 数量 | 路径 |
|---|---|---|
| 主包页面 | 8 个 | `pages/` |
| 子包页面 | 13 个 | `subPages/` |
| 总页面数 | 21 个 | — |

**主包页面清单**：

| 页面 | 路径 | 功能 |
|---|---|---|
| 首页 | `pages/index/index` | 中州养老首页 |
| 家人 | `pages/family/index` | 家人列表 |
| 绑定家人 | `pages/family/binding` | 绑定老人 |
| AI 助手 | `pages/family/assistant` | 智能问答 |
| 全部服务 | `pages/service/index` | 服务列表 |
| 服务详情 | `pages/service/details` | 服务详情 |
| 确认订单 | `pages/service/orderVerify` | 订单确认 |
| 登录 | `pages/login/index` | 微信登录 |
| 我的 | `pages/my/index` | 个人中心 |

**子包页面清单**：

| 页面 | 路径 | 功能 |
|---|---|---|
| 健康数据 | `subPages/healthy/index` | 健康指标 |
| 物模型详情 | `subPages/wuDataDetail/index` | 设备数据详情 |
| 参观预约 | `subPages/appointment/index` | 预约登记 |
| 我的预约 | `subPages/appointment/list/index` | 预约列表 |
| 养老院介绍 | `subPages/introduce/index` | 机构介绍 |
| 我的账单 | `subPages/bill/index` | 账单列表 |
| 我的合同 | `subPages/contract/index` | 合同列表 |
| 我的订单 | `subPages/order/index` | 订单列表 |
| 订单取消 | `subPages/order/cancel` | 取消原因 |
| 订单详情 | `subPages/order/details` | 订单详情 |
| 支付订单 | `subPages/pay/index` | 微信支付 |
| 支付成功 | `subPages/success/index` | 支付结果 |
| 搜索 | `subPages/search/index` | 服务搜索 |

#### 3.1.2 子包配置审计

**`pages.json` 子包配置**：

```json
"subPackages": [{
  "root": "subPages",
  "pages": [
    // 13 个子包页面
  ]
}]
```

**设计亮点**：
- ✅ 主包与子包分离，减少主包体积
- ✅ 子包按需加载，提升启动速度

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **子包无独立配置** | 为高频子包配置 `preloadRule` 预加载 |
| 2 | **组件误注册为页面** | `pages.json` 中 `PickerView` 和 `des` 是组件，应移除 |

### 3.2 Vuex Store 设计审计

#### 3.2.1 Store 结构

```
store/
├── index.js          # 入口
├── modules/
│   ├── global.js     # 全局模块（footer 状态、路由）
│   └── user.js       # 用户模块（token、昵称、订单状态）
```

#### 3.2.2 全局模块（global.js）

```javascript
export default {
  state: {
    footStatus: 0,  // 公用 footer 激活状态码
    router: null,   // 登录后跳转路由
  },
  mutations: {
    setFootStatus(state, provider) { state.footStatus = provider; },
    setRouter(state, provider) { state.router = provider; },
  },
  actions: {},
  getters: {}
}
```

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **无命名空间** | 添加 `namespaced: true` |
| 2 | **无 actions** | 添加异步操作（如登录、获取用户信息） |
| 3 | **无 getters** | 添加计算属性（如 `isLoggedIn`） |

#### 3.2.3 用户模块（user.js）

```javascript
export default {
  namespaced: true,
  state() {
    return {
      appointmentType: null,  // 预约类型
      appStatus: 0,           // 预约 Table 切换状态
      token: null,            // token
      nickName: null,         // 昵称
      orderStatus: null,      // 订单选中状态
      goodsData: {},          // 服务商品
      historyData: [],        // 搜索历史
      isOrderType: false,     // 订单是否提交成功
      backLink: '',           // 返回链接
    }
  },
  mutations: {
    setAppointmentType(state, provider) { state.appointmentType = provider; },
    setGoodsData(state, provider) { state.goodsData = provider; },
    setOrderStatus(state, provider) { state.orderStatus = provider; },
    setAppStatus(state, provider) { state.appStatus = provider; },
    setHistoryData(state, provider) { state.historyData = provider },
    setToken(state, provider) { state.token = provider; },  // ← 设置 token
    setToken(state, provider) { state.nickName = provider; }, // ← 设置昵称（重复！）
    setOrderType(state, provider) { state.isOrderType = provider; },
    setBackLike(state, provider) { state.backLink = provider; },
  },
  actions: {
    async loginOut() {
      uni.clearStorageSync();
      this.token = null
      this.nickName = null
    }
  },
  getters: {}
}
```

**🐛 发现 Bug**：`setToken` 重复定义

| # | 问题 | 行号 | 影响 | 建议 |
|---|---|---|---|---|
| 🐛 | `setToken` mutation 重复定义 | `user.js:42-48` | token 设置后立即被昵称覆盖，导致登录态丢失 | 第二个改为 `setNickName` |

**修复**：

```javascript
// 修复前（❌ 错误）
setToken(state, provider) { state.token = provider; },
setToken(state, provider) { state.nickName = provider; },

// 修复后（✅ 正确）
setToken(state, provider) { state.token = provider; },
setNickName(state, provider) { state.nickName = provider; },
```

**其他问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **状态字段过多（10 个）** | 拆分为多个模块（appointment、order、user） |
| 2 | **无类型定义** | 添加 JSDoc 或迁移至 TypeScript |
| 3 | **loginOut action 无效** | `this.token` 无法直接修改，应使用 `commit` |
| 4 | **无持久化** | 使用 `uni.setStorageSync` 持久化 token |

### 3.3 请求拦截器审计

#### 3.3.1 请求封装分析

**文件**：`utils/request.js`

```javascript
export function request({ url = '', params = {}, method = 'GET' }) {
  const token = uni.getStorageSync('token')
  let header = {
    'Access-Control-Allow-Origin': '*',
    'Content-Type': 'application/json;charset=UTF-8',
    'authorization': token
  }
  
  const requestRes = new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + url,
      data: params,
      header: header,
      method: method,
      success: (res) => {
        const { data } = res
        if (data.code == 0 || data.code == 200) {
          resolve(res.data)
        } else {
          handleError(res, reject, url)
          reject(res.data)
        }
      },
      fail: (err) => {
        const error = { data: { msg: err.data } }
        reject(error)
      }
    })
  })
  return requestRes
}
```

**设计亮点**：
- ✅ Token 自动注入
- ✅ 401 处理（清 token、跳登录）
- ✅ 500 处理（统一错误提示）
- ✅ 其他错误处理（Toast 提示）

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **Access-Control-Allow-Origin 无效** | 移除（这是响应头，不是请求头） |
| 2 | **无请求超时配置** | 添加 `timeout: 10000` |
| 3 | **无请求重试机制** | 网络错误时自动重试 |
| 4 | **handleError 定义在 Promise 外** | 移至 Promise 内或顶部 |
| 5 | **code 判断不一致** | 管理端用 200，uniapp 端用 0 和 200 |

#### 3.3.2 环境配置分析

**文件**：`utils/env.js`

```javascript
const DEFAULT_BASE_URL = 'https://your-domain.com/customer' // 部署占位

let baseUrlValue = DEFAULT_BASE_URL
try {
  const override = uni.getStorageSync('ZZYL_BASE_URL')
  if (override) baseUrlValue = override
} catch (e) {}

export function setBaseUrl(url) {
  if (!url || typeof url !== 'string') return
  baseUrlValue = url
  try {
    uni.setStorageSync('ZZYL_BASE_URL', url)
  } catch (e) {}
}

export const baseUrl = baseUrlValue

export const notToLoginApiUrl = []
```

**设计亮点**：
- ✅ 动态 `setBaseUrl` 支持运行时配置
- ✅ 持久化到本地存储
- ✅ 部署占位符提醒

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **notToLoginApiUrl 为空数组** | 添加不需要登录的接口（如首页、服务列表） |
| 2 | **无多环境配置** | 添加 development/test/production 环境切换 |

### 3.4 健康数据模块审计

#### 3.4.1 健康数据页面分析

**文件**：`subPages/healthy/index.vue`

```vue
<view class="wuDataItem" @click="handleDisabled">
  <view class="label">血压</view>
  <view class="normal unNormal">血压偏高</view>
  <view class="data">
    <text>140/87</text>  <!-- ← 假数据 -->
    <text class="unit">mmHg</text>
  </view>
</view>
<view class="wuDataItem" @click="handleDisabled">
  <view class="label">血氧</view>
  <view class="normal">正常</view>
  <view class="data">
    <text>98</text>  <!-- ← 假数据 -->
    <text class="unit">％</text>
  </view>
</view>
<view class="wuDataItem" @click="handleDisabled">
  <view class="label">体温</view>
  <view class="normal unNormal">低温</view>
  <view class="data">
    <text>35.4</text>  <!-- ← 假数据 -->
    <text class="unit">℃</text>
  </view>
</view>
```

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **血压、血氧、体温为假数据** | 对接设备数据或标注"演示数据" |
| 2 | **未开发功能使用 `handleDisabled`** | 移除或完成开发 |
| 3 | **心率数据来自设备** | ✅ 真数据，对接正确 |

#### 3.4.2 设备数据对接分析

**API 调用**：

```javascript
import { deviceDetail } from '@/pages/api/family.js';

onMounted(() => {
  deviceDetail({
    deviceName: deviceName.value,
    productKey: productKey.value,
  }).then((res) => {
    heartRate.value.updateTime = Number(
      res.data.list.propertyStatusInfo[0].time
    );
    heartRate.value.dataValue = res.data.list.propertyStatusInfo[0].value;
  });
});
```

**设计亮点**：
- ✅ 通过 `productKey` 和 `deviceName` 查询设备
- ✅ 解析物模型数据（`propertyStatusInfo`）

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **无错误处理** | 添加 `.catch` 处理设备离线 |
| 2 | **无加载状态** | 添加 loading 指示器 |
| 3 | **无数据为空判断** | 添加空数据占位 |

### 3.5 工具函数规范审计

#### 3.5.1 工具函数清单

**文件**：`utils/index.js`

| 函数 | 功能 | 评分 | 问题 |
|---|---|---|---|
| `addZero` | 补零 | ⭐⭐⭐ | 可用 `String.padStart` 替代 |
| `getTate` | 获取日期 | ⭐⭐ | 逻辑混乱，未使用 |
| `getNow` | 格式化日期 | ⭐⭐⭐ | 可用 `date-fns` 替代 |
| `getNowMonth` | 格式化年月 | ⭐⭐ | 简单替换，无需函数 |
| `getTime` | 获取时分 | ⭐⭐⭐ | 可用 `date-fns` 替代 |
| `getAllTime` | 获取完整时间 | ⭐⭐⭐ | 可用 `date-fns` 替代 |
| `getData` | 获取日期范围 | ⭐⭐ | 硬编码 9999 |
| `timeToSec` | 时分转秒 | ⭐⭐⭐ | 逻辑简单 |
| `getTateTime` | 日期格式转换 | ⭐⭐ | 可用 `date-fns` 替代 |
| `getTateSec` | 日期转时间戳 | ⭐⭐ | 可用 `Date.parse` 替代 |
| `getTSec` | 日期格式转换 | ⭐⭐ | 冗余函数 |
| `getDsec` | 日期转时间戳 | ⭐⭐ | 冗余函数 |
| `tostip` | Toast 提示 | ⭐⭐⭐ | 可用 `uni.showToast` 直接调用 |
| `decimalsReplenish` | 金额格式化 | ⭐⭐⭐⭐ | 逻辑完整 |
| `call` | 拨打电话 | ⭐⭐⭐⭐ | 功能完整 |
| `warnBlank` | 禁止输入空格 | ⭐⭐ | 正则错误 `/s/` 应为 `/\s/` |

#### 3.5.2 工具函数问题

| # | 问题 | 函数 | 建议 |
|---|---|---|---|
| 1 | **正则错误** | `warnBlank` | `/s/` → `/\s/` |
| 2 | **冗余函数** | `getTateSec`、`getTSec`、`getDsec` | 合并为一个函数 |
| 3 | **未使用函数** | `getTate` | 删除或完成实现 |
| 4 | **硬编码** | `getData` 中的 `9999` | 使用常量或配置 |
| 5 | **与 date-fns 重复** | `getNow`、`getTime`、`getAllTime` | 使用 `date-fns` 统一 |

#### 3.5.3 验证函数分析

**文件**：`utils/validate.js`

```javascript
// 手机校验
export function validatePhone(rule, value, data, callback) {
  const reg = /^[1][3-9][0-9]{9}$/
  if (value === '' || value === undefined || value === null) {
    if (rule.required) callback('请输入电话号码')
    else callback()
  } else if (!Number.isInteger(value)) {
    callback('电话号码必须全为数字')
  } else if (value.trim().length < 11) {
    callback('电话号码长度必须是11位')
  } else {
    if (!reg.test(value) && value !== '') callback('请输入正确的电话号码')
    else callback()
  }
}

// 身份证校验
export const validateIdentityCard = (value) => {
  const accountreg = /(^\d{15}$)|(^\d{17}(\d|X|x)$)/g
  if (value === undefined || value === '') return false
  else if (!accountreg.test(value)) return false
  else return true
}
```

**设计亮点**：
- ✅ 手机号正则正确
- ✅ 身份证正则正确
- ✅ 回调模式适配表单验证

**问题**：

| # | 问题 | 建议 |
|---|---|---|
| 1 | **正则带 /g 标志** | `validateIdentityCard` 的 `/g` 会导致 `test` 状态残留 | 移除 `/g` |
| 2 | **手机号校验逻辑冗余** | `!Number.isInteger(value)` 与长度检查重复 | 简化逻辑 |
| 3 | **无邮箱验证** | 添加 `validateEmail` | 补充常用验证 |

---

## 四、总结

### 4.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | 无图片懒加载（管理端 + uniapp 端） | 全局 | 首屏加载慢、流量浪费 |
| ⚠️ P2 | 无骨架屏组件 | 全局 | 加载体验差 |
| ⚠️ P2 | 完全无 ARIA 支持 | 全局 | 视障用户无法使用 |
| ⚠️ P2 | 完全无 i18n 支持 | 全局 | 无法支持多语言 |
| ⚠️ P2 | `others.ts` 全部路由已注释（死代码） | `router/modules/others.ts` | 代码冗余 |
| ⚠️ P2 | moment 与 dayjs 重复依赖 | `package.json` | 打包体积增大 200KB |
| ⚠️ P2 | 测试脚本为空壳 | `package.json` | 无实际测试 |
| ⚠️ P2 | 无代码分割配置 | `vite.config.js` | 首屏加载慢 |
| ⚠️ P2 | uniapp `setToken` mutation 重复定义（🐛 Bug） | `store/modules/user.js:42-48` | token 设置失败、登录态丢失 |
| ⚠️ P2 | uniapp 健康数据假数据（血压/血氧/体温） | `subPages/healthy/index.vue` | 用户误解 |
| ⚠️ P2 | uniapp 工具函数冗余 | `utils/index.js` | 维护困难 |
| ⚠️ P2 | uniapp `warnBlank` 正则错误 | `utils/index.js:172` | 无法正确过滤空格 |
| ⚠️ P2 | uniapp `Access-Control-Allow-Origin` 无效 | `utils/request.js:18` | 请求头污染 |
| ⚠️ P2 | uniapp `notToLoginApiUrl` 为空 | `utils/env.js:38` | 所有接口都需要登录 |
| — | 路由懒加载率 100% | `router/modules/` | ✅ 优秀 |
| — | 子包配置合理 | `pages.json` | ✅ 按需加载 |
| — | 请求拦截器完善 | `utils/request.js` | ✅ Token 注入、错误处理 |
| — | 动态 baseUrl 支持 | `utils/env.js` | ✅ 运行时配置 |
| — | 心率数据对接正确 | `subPages/healthy/index.vue` | ✅ 真数据 |

### 4.2 性能与体验检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **路由懒加载** | ✅ 通过 | 100% 懒加载 |
| **图片懒加载** | ❌ 失败 | 无懒加载 |
| **骨架屏** | ❌ 失败 | 无骨架屏 |
| **代码分割** | ❌ 失败 | 无 manualChunks 配置 |
| **依赖优化** | ⚠️ 部分 | moment 与 dayjs 重复 |
| **测试覆盖** | ❌ 失败 | 测试脚本为空 |
| **无障碍（a11y）** | ❌ 失败 | 无 ARIA 支持 |
| **国际化（i18n）** | ❌ 失败 | 无 i18n 支持 |
| **uniapp Store 设计** | ⚠️ 部分 | setToken 重复 Bug |
| **uniapp 请求封装** | ✅ 通过 | 拦截器完善 |
| **uniapp 健康数据** | ⚠️ 部分 | 部分假数据 |
| **uniapp 工具函数** | ⚠️ 部分 | 冗余函数、正则错误 |

### 4.3 uniapp 端发现 Bug（1 项）

| # | 问题 | 文件 | 影响 | 建议 |
|---|---|---|---|---|
| 🐛 | `setToken` mutation 重复定义 | `store/modules/user.js:42-48` | token 被昵称覆盖，登录态丢失 | 第二个改为 `setNickName` |

---

## 五、优化建议

### 5.1 立即（部署前必须）

- [ ] **修复 uniapp `setToken` 重复 Bug**：第二个改为 `setNickName`
- [ ] **修复 `warnBlank` 正则错误**：`/s/` → `/\s/`
- [ ] **移除 `Access-Control-Allow-Origin` 请求头**：这是响应头
- [ ] **配置 `notToLoginApiUrl`**：添加首页、服务列表等公开接口

### 5.2 短期（1-2 周）

- [ ] **添加图片懒加载**：管理端 `loading="lazy"`，uniapp 端 `lazy-load`
- [ ] **添加骨架屏组件**：为列表页、详情页添加加载占位
- [ ] **移除 moment 依赖**：统一使用 dayjs
- [ ] **清理 `others.ts` 死代码**：删除或清空导出
- [ ] **uniapp 健康数据假数据标注**：添加"演示数据"提示或对接设备
- [ ] **uniapp 工具函数去重**：合并冗余函数，使用 date-fns

### 5.3 中期（1-2 月）

- [ ] **添加 ARIA 属性**：图片 alt、表单 label、按钮 aria-label
- [ ] **引入 vue-i18n**：支持多语言
- [ ] **配置代码分割**：`manualChunks` 分离第三方库
- [ ] **补充单元测试**：Vitest + Vue Test Utils
- [ ] **uniapp Store 重构**：拆分模块、添加类型定义

### 5.4 长期（2-3 月）

- [ ] **无障碍全面合规**：WCAG 2.1 AA 标准
- [ ] **国际化完整支持**：中文、英文、繁体
- [ ] **性能监控**：Lighthouse、Web Vitals
- **uniapp TypeScript 迁移**：提升类型安全

---

## 六、附录：uniapp 端最佳实践示例

### 6.1 正确的 Store Mutation 定义

```javascript
// store/modules/user.js
export default {
  namespaced: true,
  state() {
    return {
      token: null,
      nickName: null,
    }
  },
  mutations: {
    setToken(state, provider) {
      state.token = provider;
    },
    setNickName(state, provider) {  // ← 正确命名
      state.nickName = provider;
    },
  },
  actions: {
    async loginOut({ commit }) {
      uni.clearStorageSync();
      commit('setToken', null);
      commit('setNickName', null);
    }
  },
  getters: {
    isLoggedIn: (state) => !!state.token,
  }
}
```

### 6.2 正确的图片懒加载

```vue
<!-- 管理端 -->
<img :src="imageUrl" loading="lazy" alt="描述文字" />

<!-- uniapp 端 -->
<image :src="imageUrl" lazy-load alt="描述文字" />
```

### 6.3 正确的请求头配置

```javascript
// utils/request.js
let header = {
  // 'Access-Control-Allow-Origin': '*',  // ← 移除（响应头）
  'Content-Type': 'application/json;charset=UTF-8',
  'authorization': token
}
```

### 6.4 正确的工具函数

```javascript
// utils/validators.js
export const PHONE_REGEX = /^[1][3-9][0-9]{9}$/;
export const ID_CARD_REGEX = /(^\d{15}$)|(^\d{17}(\d|X|x)$)/;  // ← 无 /g

export const validatePhone = (value) => {
  if (!value) return { valid: false, message: '请输入手机号' };
  if (!PHONE_REGEX.test(value)) return { valid: false, message: '手机号格式错误' };
  return { valid: true };
}

export const validateIdentityCard = (value) => {
  if (!value) return { valid: false, message: '请输入身份证号' };
  if (!ID_CARD_REGEX.test(value)) return { valid: false, message: '身份证号格式错误' };
  return { valid: true };
}
```

---

_本轮审查方式：路由懒加载全量审计（7 个路由文件）+ 图片懒加载扫描（0 处使用）+ ARIA 属性扫描（0 处使用）+ i18n 支持扫描（0 处使用）+ uniapp 全量页面审计（21 个页面）+ uniapp Store 全量审计（2 个模块）+ uniapp 请求拦截器审计 + uniapp 工具函数全量审计（16 个函数）。_
