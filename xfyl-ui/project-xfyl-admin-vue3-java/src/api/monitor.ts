import { request } from '@/utils/request'

// ---------- 系统监控（原有） ----------
// Redis 监控
export function getRedisMonitor() {
  return request.get({
    url: '/monitor/redis'
  })
}

// 服务器监控（CPU/内存/磁盘/JVM）
export function getServerMonitor() {
  return request.get({
    url: '/monitor/server'
  })
}

// 在线用户监控
export function getOnlineUsers() {
  return request.get({
    url: '/monitor/online-users'
  })
}

// ---------- 安全监测事件（FR-3.30.04 / 14.5.115） ----------
/** 事件上报（IoT 平台/模拟端点；窗口内重复上报幂等返回既有事件） */
export function reportSafetyEvent(data: Record<string, unknown>) {
  return request.post({
    url: '/safety-event/report',
    data
  })
}

export function getSafetyEventPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/safety-event/page',
    params
  })
}

export function getSafetyEventInfo(id: number | string) {
  return request.get({
    url: `/safety-event/${id}`
  })
}

/** 处置：action=1 转人 / action=2 解除 */
export function handleSafetyEvent(id: number | string, data: Record<string, unknown>) {
  return request.post({
    url: `/safety-event/${id}/handle`,
    data
  })
}

// ---------- 配备校验（FR-3.30.05 / 14.5.119） ----------
/** 当前各等级阈值（来自运营规则配置 staffing.threshold.*，可后台修改） */
export function getStaffingThresholds() {
  return request.get({
    url: '/staffing/thresholds'
  })
}

/** 配备校验（不足则生成缺口预警并留痕） */
export function checkStaffing(data: Record<string, unknown>) {
  return request.post({
    url: '/staffing/check',
    data
  })
}

export function getStaffingAlertPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/staffing/alert/page',
    params
  })
}

/** 豁免留痕（原因必填） */
export function exemptStaffingAlert(id: number | string, data: Record<string, unknown>) {
  return request.post({
    url: `/staffing/alert/${id}/exempt`,
    data
  })
}
