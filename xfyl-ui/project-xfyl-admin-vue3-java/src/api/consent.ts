// 个人信息授权接口（FR-3.28.01 / 14.5.106，后端 /consent）
import { request } from '@/utils/request'

// 授权记录分页（管理端）
export function getConsentPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/consent/page',
    params
  })
}

// 某老人的授权记录列表
export function getConsentList(params?: Record<string, unknown>) {
  return request.get({
    url: '/consent/list',
    params
  })
}

// 某条授权记录的留痕
export function getConsentHistory(consentId: number | string) {
  return request.get({
    url: '/consent/history',
    params: { consentId }
  })
}

// 授权（单独同意）
export function grantConsent(data: Record<string, unknown>) {
  return request.post({
    url: '/consent/grant',
    data
  })
}

// 撤回
export function withdrawConsent(data: Record<string, unknown>) {
  return request.post({
    url: '/consent/withdraw',
    data
  })
}
