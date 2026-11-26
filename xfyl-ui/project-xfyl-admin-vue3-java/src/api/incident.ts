// 事故管理数据接口（FR-3.25.01 / 14.5.98 + FR-3.25.02 / 14.5.99）
// 后端：/incident；口径为规划级建议值（Q-191～Q-195 待业务确认）
import { request } from '@/utils/request'

// 注：GET 空参（undefined/null/空串）由 Axios 拦截器统一剔除，此处直接透传。

/** 事故分页列表 */
export function getIncidentPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/incident/page',
    params
  })
}

/** 事故详情（含处理留痕、责任认定与整改措施） */
export function getIncidentInfo(id: number | string) {
  return request.get({
    url: `/incident/${id}`
  })
}

/** 登记事故（同一老人同一时间同一类型幂等） */
export function saveIncident(data: Record<string, unknown>) {
  return request.post({
    url: '/incident',
    data
  })
}

/** 修改基础信息（仅「已登记」状态允许） */
export function updateIncident(data: Record<string, unknown>) {
  return request.put({
    url: '/incident',
    data
  })
}

/** 删除事故及关联记录 */
export function removeIncident(ids: Array<number | string>) {
  return request.delete({
    url: `/incident/${ids.join(',')}`
  })
}

// ---------- 处理流程节点 ----------
export function reportIncident(id: number | string, opinion?: string) {
  return request.post({
    url: `/incident/${id}/report`,
    data: { opinion }
  })
}

export function handleIncident(id: number | string, opinion?: string) {
  return request.post({
    url: `/incident/${id}/handle`,
    data: { opinion }
  })
}

export function reviewIncident(id: number | string, opinion?: string) {
  return request.post({
    url: `/incident/${id}/review`,
    data: { opinion }
  })
}

export function closeIncident(id: number | string, opinion?: string) {
  return request.post({
    url: `/incident/${id}/close`,
    data: { opinion }
  })
}

// ---------- 责任追踪 ----------
/** 责任认定（仅已结案事故，返回认定ID） */
export function saveAccountability(data: Record<string, unknown>) {
  return request.post({
    url: '/incident/accountability',
    data
  })
}

/** 登记整改措施 */
export function saveRectification(data: Record<string, unknown>) {
  return request.post({
    url: '/incident/rectification',
    data
  })
}

/** 更新整改措施 / 状态 */
export function updateRectification(data: Record<string, unknown>) {
  return request.put({
    url: '/incident/rectification',
    data
  })
}

/** 闭环确认（须无未完成整改） */
export function closeIncidentLoop(id: number | string) {
  return request.put({
    url: `/incident/${id}/closeLoop`
  })
}
