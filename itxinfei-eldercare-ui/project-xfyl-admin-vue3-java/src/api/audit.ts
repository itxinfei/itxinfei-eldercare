// 审计与日志接口（FR-3.22.01 / FR-3.22.02，后端 /operation-log、/login-log）
// 仅查询：日志追加只读，无新增/修改/删除入口（防篡改口径，Q-178/Q-180 待确认）
import { request } from '@/utils/request'

// ---------- 操作日志 ----------
export function getOperationLogPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/operation-log/page',
    params
  })
}

export function getOperationLogInfo(id: number | string) {
  return request.get({
    url: `/operation-log/${id}`
  })
}

// ---------- 登录日志 ----------
export function getLoginLogPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/login-log/page',
    params
  })
}

export function getLoginLogInfo(id: number | string) {
  return request.get({
    url: `/login-log/${id}`
  })
}
