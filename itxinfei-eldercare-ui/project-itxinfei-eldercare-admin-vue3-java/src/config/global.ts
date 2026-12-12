export const prefix = 'itxinfei-eldercare'
// 修改点：原 TOKEN_NAME 与用户状态的实际持久化 key（pinia store id 'user' → localStorage['user']）不符，
// 导致 logout() 与 403 异地登录处理清理的键错误，Token 永不失效（登出/403 安全链路失效）。
// 现统一为 'user'，与各清除逻辑保持一致。
export const TOKEN_NAME = 'user'
