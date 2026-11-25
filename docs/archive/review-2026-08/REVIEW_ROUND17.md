# 第十七轮审查结果（uniapp 小程序端深度 + Vuex Store 设计 + 请求拦截器 + 健康数据模块 + 工具函数规范）

> 本轮重点：uniapp 小程序端完整架构深度审查、Vuex Store 模块设计、请求拦截器与错误处理、健康数据模块假数据、工具函数与校验规范、pages.json 配置正确性。

---

## 一、uniapp 应用架构（✅ 良好）

### 1.1 应用入口

**文件**：`main.js`

```javascript
import { createApp } from 'vue'
import App from './App.vue'
import store from './store'
import NavBar from '@/components/Navbar/index.vue'
import NetFail from '@/components/NetFail/index.vue'
import UniFooter from '@/components/Foot/index.vue';

const app = createApp(App)
app.use(store)
app.mount('#app')

// 全局注册组件
app.component('nav-bar', NavBar);
app.component('uni-footer', UniFooter);
app.component('net-fail', NetFail);
```

**设计亮点**：
- ✅ Vue 3 Composition API（`<script setup>`）
- ✅ Vuex 状态管理
- ✅ 全局组件注册（NavBar/NetFail/UniFooter）

### 1.2 目录结构

| 目录 | 用途 | 评分 |
|---|---|---|
| `pages/` | 主包页面（首页/家人/服务/登录/我的） | ⭐⭐⭐⭐ |
| `subPages/` | 子包页面（健康/账单/订单/合同等） | ⭐⭐⭐⭐⭐ |
| `components/` | 公共组件 | ⭐⭐⭐⭐⭐ |
| `store/` | Vuex 状态管理 | ⭐⭐⭐⭐ |
| `utils/` | 工具函数 | ⭐⭐⭐⭐⭐ |
| `static/` | 静态资源 | ⭐⭐⭐⭐ |

### 1.3 页面清单

**主包页面**：

| 页面 | 路径 | 功能 |
|---|---|---|
| 首页 | `pages/index/index` | Banner + 快速菜单 + 热门房型 |
| 家人列表 | `pages/family/index` | 绑定老人列表 |
| 绑定家人 | `pages/family/binding` | 老人绑定操作 |
| AI 助手 | `pages/family/assistant` | 智能对话 |
| 全部服务 | `pages/service/index` | 服务下单 |
| 服务详情 | `pages/service/details` | 服务详情展示 |
| 确认订单 | `pages/service/orderVerify` | 下单确认 |
| 登录 | `pages/login/index` | 微信手机号登录 |
| 我的 | `pages/my/index` | 个人中心 |

**子包页面**：

| 页面 | 路径 | 功能 |
|---|---|---|
| 健康数据 | `subPages/healthy/index` | 心率/血压/血氧 |
| 物模型详情 | `subPages/wuDataDetail/index` | 设备数据详情 |
| 参观预约 | `subPages/appointment/index` | 预约登记 |
| 我的预约 | `subPages/appointment/list/index` | 预约列表 |
| 养老院介绍 | `subPages/introduce/index` | 机构介绍 |
| 我的账单 | `subPages/bill/index` | 账单列表 |
| 我的合同 | `subPages/contract/index` | 合同查看 |
| 我的订单 | `subPages/order/index` | 订单列表 |
| 订单取消 | `subPages/order/cancel` | 取消原因 |
| 订单详情 | `subPages/order/details` | 订单详情 |
| 支付订单 | `subPages/pay/index` | 微信支付 |
| 支付成功 | `subPages/success/index` | 支付结果 |
| 搜索 | `subPages/search/index` | 服务搜索 |

---

## 二、pages.json 配置问题（🆕 新发现，P2）

### 2.1 组件误注册为页面

**问题**：以下组件被错误地注册在 `pages.json` 的 `pages` 数组中：

```json
// 主包 pages 数组中
{
  "path": "components/Foot/index",  // ← 这是组件，不是页面！
  "style": { "navigationBarTitleText": "" }
},
{
  "path": "components/uni-phone/index",  // ← 这是组件，不是页面！
  "style": { "navigationBarTitleText": "" }
}

// 子包 subPages 数组中
{
  "path": "appointment/components/PickerView",  // ← 组件
  "style": { "navigationBarTitleText": "" }
},
{
  "path": "appointment/components/des",  // ← 组件
  "style": { "navigationBarTitleText": "" }
}
```

**风险**：
- 小程序包体积增大（组件被当作页面打包）
- 可能导致路由混乱
- 小程序审核可能被拒绝（页面路径不规范）

**修复建议**：从 `pages.json` 中移除这些组件路径，仅保留在 `components/` 目录下通过 `import` 引入

### 2.2 tabBar 被注释

```javascript
// "tabBar": {
//   "borderStyle": "black",
//   "color": "#000000",
//   "selectedColor": "#E94739",
//   "list": [...]
// }
```

**现状**：底部导航通过自定义 `UniFooter` 组件实现（非原生 tabBar）

**评估**：
- ✅ 自定义 footer 灵活性高
- ⚠️ 失去原生 tabBar 的切换动画和性能优化

---

## 三、Vuex Store 设计（⚠️ 发现 Bug）

### 3.1 Store 结构

**文件**：`store/index.js`

```javascript
import { createStore } from 'vuex'
import global from './modules/global'
import user from './modules/user'

export default createStore({
  ...global,
  modules: { user }
})
```

### 3.2 全局模块（global.js）

| State | 用途 |
|---|---|
| `footStatus` | 底部导航激活状态 |
| `router` | 登录后跳转路由 |

### 3.3 用户模块（user.js）

| State | 用途 |
|---|---|
| `appointmentType` | 预约类型（参观/探访） |
| `appStatus` | 预约 Tab 切换状态 |
| `token` | 登录令牌 |
| `nickName` | 昵称 |
| `orderStatus` | 订单选中状态 |
| `goodsData` | 服务商品数据 |
| `historyData` | 搜索历史 |
| `isOrderType` | 订单是否提交成功 |
| `backLink` | 返回链接 |

### 3.4 🐛 严重 Bug：Mutation 重复定义

**文件**：`store/modules/user.js:42-48`

```javascript
mutations: {
  // ...
  // 设置token
  setToken(state, provider) {
    state.token = provider;
  },
  // 设置昵称
  setToken(state, provider) {  // ← 重复定义！应该是 setNickName
    state.nickName = provider;
  },
  // ...
}
```

**问题**：
- `setToken` 被定义了两次
- JavaScript 对象中重复键会被后面的值覆盖
- 最终 `setToken` 实际设置的是 `nickName`，而不是 `token`
- 登录时调用 `setToken(res.data.token)` 会导致 token 未正确保存

**影响**：
- 登录后 token 实际为 null
- 后续请求可能因无 token 被拦截
- 但登录接口同时使用 `uni.setStorageSync('token', ...)` 直接存储，所以部分功能可用

**修复建议**：

```javascript
mutations: {
  // 设置token
  setToken(state, provider) {
    state.token = provider;
  },
  // 设置昵称
  setNickName(state, provider) {  // ← 改为 setNickName
    state.nickName = provider;
  },
  // ...
}
```

---

## 四、请求拦截器与错误处理（✅ 良好）

### 4.1 请求封装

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
        reject({ data: { msg: err.data } })
      }
    })
  })
  return requestRes
}
```

**设计亮点**：
- ✅ 自动添加 token 到 header
- ✅ 统一处理 401/500 错误
- ✅ 401 时清理登录态并跳转登录

### 4.2 错误处理

```javascript
const handleError = (error, reject, url) => {
  var errorCode = error.data.code;
  if (errorCode == 401) {
    uni.removeStorageSync('token');
    uni.removeStorageSync('nickName')
    if (!notToLoginApiUrl.includes(url)) {
      uni.reLaunch({ url: '/pages/login/index' });
    }
  } else if (errorCode == 500) {
    uni.showToast({
      title: (error.data && error.data.msg) ? error.data.msg : '服务器异常，请稍后重试',
      icon: 'none',
      duration: 3000
    });
  } else {
    uni.showToast({
      title: (error.data && error.data.msg) ? error.data.msg : '请求失败',
      icon: 'none',
      duration: 2000
    });
  }
}
```

### 4.3 页面级拦截器

**文件**：`utils/interceptor.js`

```javascript
const whiteList = [
  '/pages/login/index',
  '/pages/index/index',
  '/pages/my/index'
]

function hasPermission(url) {
  const token = uni.getStorageSync('token')
  if (whiteList.indexOf(url) !== -1 || token !== '') {
    return true
  }
  return false
}

uni.addInterceptor('navigateTo', {
  invoke(e) {
    if (!hasPermission(e.url)) {
      uni.reLaunch({ url: '/pages/login/index' })
      return false
    }
    return true
  }
})
```

**问题**：
- ⚠️ `interceptor.js` 在 `main.js` 中被注释掉未启用
- ⚠️ `notToLoginApiUrl` 为空数组（白名单未配置）

### 4.4 环境配置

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
  uni.setStorageSync('ZZYL_BASE_URL', url)
}

export const baseUrl = baseUrlValue
```

**问题**：
- ⚠️ 默认值为占位符 `https://your-domain.com/customer`
- ✅ 支持运行时动态配置 `setBaseUrl()`

---

## 五、API 层 URL 参数编码（🆕 新发现，P2）

### 5.1 问题代码

**文件**：`pages/api/order.js:19-23`

```javascript
// 取消
export const cancelOrder = (params) =>
  request({
    url: `/orders/${params.orderId}/cancel?reason=` + params.reason,  // ← 未编码
    method: 'post'
  })
```

**风险**：
- `reason` 包含特殊字符（`&`、`#`、`?`、中文）时破坏 URL 结构
- 参数截断或解析错误

**修复建议**：

```javascript
export const cancelOrder = (params) =>
  request({
    url: `/orders/${params.orderId}/cancel`,
    data: { reason: params.reason }  // ← 使用 data 传参
  })
```

---

## 六、健康数据模块（🆕 新发现，P2）

### 6.1 假数据问题

**文件**：`subPages/healthy/index.vue:73-77`

```vue
<view class="normal unNormal">血压偏高</view>
<view class="data">
  <text>140/87</text>  <!-- ← 写死的假数据 -->
  <view class="unit">mmHg</view>
</view>
```

**问题**：
- 血压数据为写死的假数据 `140/87`
- 所有老人显示的血压值相同
- 注释说明"血压真数据其他假数据"，但实际只有心率是真实数据

**影响**：
- 用户可能被误导（血压偏高提示）
- 健康数据功能失去意义

**修复建议**：
1. 对接血压设备数据
2. 或明确标注"演示数据"
3. 或隐藏无数据的指标

---

## 七、工具函数规范（✅ 良好）

### 7.1 时间格式化工具

**文件**：`utils/index.js`

| 函数 | 用途 | 评分 |
|---|---|---|
| `addZero(s)` | 补零 | ⭐⭐⭐⭐⭐ |
| `getNow(val)` | yyyy.mm.dd | ⭐⭐⭐⭐⭐ |
| `getTime(val)` | hh:mm | ⭐⭐⭐⭐⭐ |
| `getAllTime(val)` | yyyy.mm.dd hh:mm:ss | ⭐⭐⭐⭐⭐ |
| `timeToSec(time)` | 时分转分钟 | ⭐⭐⭐⭐ |

### 7.2 校验工具

**文件**：`utils/validate.js`

| 函数 | 用途 | 评分 |
|---|---|---|
| `validatePhone(rule, value, data, callback)` | 手机号校验 | ⭐⭐⭐⭐⭐ |
| `isPhone(value)` | 手机号判断 | ⭐⭐⭐⭐⭐ |
| `validateIdentityCard(value)` | 身份证校验 | ⭐⭐⭐⭐⭐ |
| `timeCountdown(obj)` | 倒计时 | ⭐⭐⭐⭐⭐ |

---

## 八、登录流程分析（✅ 良好）

### 8.1 微信手机号登录

**文件**：`pages/login/index.vue:73-113`

```javascript
const decryptPhoneNumber = e => {
  wx.login({  // ← 之前记录应改为 uni.login
    success(res) {
      if (e.detail.errMsg === 'getPhoneNumber:ok' && e.target.errMsg === 'getPhoneNumber:ok') {
        uni.getUserInfo({
          success(val) {
            login({
              code: res.code,
              phoneCode: e.detail.code,
              nickName: val.userInfo.nickName
            }).then(res => {
              if (res.code === 200) {
                uni.setStorageSync('token', res.data.token);
                uni.setStorageSync('nickName', res.data.nickName);
                if (router.value) {
                  uni.redirectTo({ url: '/' + router.value });
                }
              }
            })
          }
        })
      }
    }
  });
};
```

**流程**：
1. 用户点击"微信快速登录"
2. 调用 `wx.login()` 获取临时 code
3. 调用 `uni.getUserInfo()` 获取用户信息
4. 调用后端 `login` 接口，传入 code + phoneCode + nickName
5. 后端返回 token，存储到本地
6. 跳转回原页面

**已知问题**：
- ⚠️ `wx.login` 应改为 `uni.login`（之前已记录为 P2）
- ⚠️ 嵌套回调可读性差（可改为 async/await）

---

## 九、总结

| 级别 | 问题 | 文件 | 状态 |
|---|---|---|---|
| 🐛 BUG | `setToken` mutation 重复定义，导致 token 未正确保存 | `store/modules/user.js:42-48` | 🆕 新发现 |
| P2 | pages.json 组件误注册为页面（4 处） | `pages.json:110-126,165-201` | 🆕 新发现 |
| P2 | 健康数据假数据（血压写死 140/87） | `subPages/healthy/index.vue:73-77` | 🆕 新发现 |
| P2 | order.js cancelOrder URL 参数未编码 | `pages/api/order.js:21` | 🆕 新发现 |
| P2 | login.vue wx.login 应改为 uni.login | `pages/login/index.vue:75` | 复查确认 |
| — | 请求封装设计良好 | `utils/request.js` | ✅ |
| — | 错误处理完善（401/500） | `utils/request.js:64-89` | ✅ |
| — | 工具函数规范 | `utils/index.js` / `validate.js` | ✅ |
| — | 环境配置支持动态切换 | `utils/env.js` | ✅ |
| — | 页面结构清晰，子包拆分合理 | `pages/` + `subPages/` | ✅ |

---

## 十、十七轮审查累计汇总

### 严重级别分布

| 级别 | 数量 | 关键项 |
|---|---|---|
| **P0** | 0 | 无 |
| **P1** | 3 | smartBed WebSocket 泄漏、request 重试失效、JWT 密钥待验证 |
| **P2** | 54 | 前端 mock/wx.login、后端重复代码、BigDecimal 弃用、明文密钥、Dashboard 假数据、取消订单事务、测试缺失、URL 未编码（20+ 处）、组件重复、错误处理不一致、redis keys、CheckIn 校验、WS 广播、死代码、异常堆栈泄露、状态码不一致、日志重复、无 composables、RoomService N+1、老人状态魔法数字、请假时间冲突、事务 rollbackFor、cancelOrder 补偿、setBucketAcl、new BigDecimal(0)、枚举风格不一致、orderCancel 参数编码、定时任务框架混用、前端组件重复、错误处理模式不一致、try/finally 无 catch、表单无校验、dish_ids 违反 1NF、elder_name 冗余、设备数据 Hash 无 TTL、前端字典结构不一致、SQL 日志生产环境开启、事件监听器泄漏、checkin/appointment URL 参数未编码、uniapp pages.json 组件误注册、健康数据假数据、order.js URL 参数未编码 |
| 🐛 BUG | 1 | uniapp store setToken mutation 重复定义 |

### 已修复验证（8 项）

- ✅ 退款幂等校验
- ✅ 订单 IDOR 防护
- ✅ 护理任务状态机
- ✅ MiddleChart 图表内存泄漏
- ✅ 管理端权限闭环（permission.ts）
- ✅ PageHelper 分页泄漏
- ✅ 账单取消状态校验
- ✅ 退住清算负数截断保护

### uniapp 小程序端评估

| 维度 | 评分 | 说明 |
|---|---|---|
| **页面结构** | ⭐⭐⭐⭐⭐ | 主包+子包拆分合理 |
| **状态管理** | ⭐⭐⭐ | Store 设计清晰，但有 mutation 重复定义 Bug |
| **请求封装** | ⭐⭐⭐⭐⭐ | 统一错误处理、token 注入 |
| **工具函数** | ⭐⭐⭐⭐⭐ | 时间/校验/金额格式化完善 |
| **配置管理** | ⭐⭐⭐⭐ | 支持动态 baseUrl |

---

_本轮审查方式：main agent 直接读取 uniapp 源码 + Grep 批量扫描 pages.json/Store/API/工具函数。_
