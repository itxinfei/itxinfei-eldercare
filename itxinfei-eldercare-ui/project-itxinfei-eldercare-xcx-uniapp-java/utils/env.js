
// 测试环境
// 修改点：原硬编码 http://localhost:9995/customer，真机/生产无法访问（localhost 仅在开发者工具本机可达，
// http 协议也不在小程序合法域名内）。
// 修复策略：
//   1) 部署/真机联调时，在登录前（如 App.vue onLaunch）调用 setBaseUrl('https://你的域名/customer') 写入本地存储；
//   2) 或直接修改下方 DEFAULT_BASE_URL 并重新构建。
// 无论哪种方式，都需在小程序后台配置 request 合法域名（https）。
const DEFAULT_BASE_URL = 'https://your-domain.com/customer' // 部署占位：务必替换为真实 https 域名

let baseUrlValue = DEFAULT_BASE_URL
try {
  const override = uni.getStorageSync('ZZYL_BASE_URL')
  if (override) baseUrlValue = override
} catch (e) {
  // 忽略读取异常，使用默认值
}

/**
 * 动态设置接口 baseUrl 并持久化（写入入口：替代改代码重新构建）。
 * 典型调用：App.vue onLaunch 时读取远端配置/登录页扫码配置后调用。
 *
 * @param {string} url 完整接口前缀，如 'https://api.example.com/customer'
 */
export function setBaseUrl(url) {
  if (!url || typeof url !== 'string') return
  baseUrlValue = url
  try {
    uni.setStorageSync('ZZYL_BASE_URL', url)
  } catch (e) {
    // 存储失败不阻断本次请求（内存值已更新）
  }
}

export const baseUrl = baseUrlValue

//不需要跳转到登录页面的接口
export const notToLoginApiUrl = [
]
