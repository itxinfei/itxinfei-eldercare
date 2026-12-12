// 员工人事数据接口（FR-3.24.01 / 14.5.100 + FR-3.24.02 / 14.5.101）
// 后端：/staff、/shift、/performance、/training；口径为规划级建议值（Q-196～Q-201 待业务确认）
import { request } from '@/utils/request'

// ---------- 通用字典 ----------
/** 按类型取启用字典数据（运营配置中心） */
export function getDictData(dictType: string) {
  return request.get({
    url: '/dict/data/list',
    params: { dictType }
  })
}

// ---------- 员工档案 ----------
export function getStaffPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/staff/page',
    params
  })
}

export function getStaffInfo(id: number | string) {
  return request.get({
    url: `/staff/${id}`
  })
}

/** 员工下拉（默认仅在职） */
export function getStaffList(params?: Record<string, unknown>) {
  return request.get({
    url: '/staff/list',
    params
  })
}

export function saveStaff(data: Record<string, unknown>) {
  return request.post({ url: '/staff', data })
}

export function updateStaff(data: Record<string, unknown>) {
  return request.put({ url: '/staff', data })
}

export function removeStaff(ids: Array<number | string>) {
  return request.delete({ url: `/staff/${ids.join(',')}` })
}

// ---------- 排班 ----------
export function getShiftPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/shift/page',
    params
  })
}

export function getShiftInfo(id: number | string) {
  return request.get({
    url: `/shift/${id}`
  })
}

export function saveShift(data: Record<string, unknown>) {
  return request.post({ url: '/shift', data })
}

export function updateShift(data: Record<string, unknown>) {
  return request.put({ url: '/shift', data })
}

export function publishShift(id: number | string) {
  return request.put({ url: `/shift/${id}/publish` })
}

export function revokeShift(id: number | string) {
  return request.put({ url: `/shift/${id}/revoke` })
}

export function removeShift(ids: Array<number | string>) {
  return request.delete({ url: `/shift/${ids.join(',')}` })
}

// ---------- 绩效 ----------
export function getPerformancePage(params?: Record<string, unknown>) {
  return request.get({
    url: '/performance/page',
    params
  })
}

export function getPerformanceInfo(id: number | string) {
  return request.get({
    url: `/performance/${id}`
  })
}

/** 当前权重与评级阈值 */
export function getPerformanceRules() {
  return request.get({ url: '/performance/rules' })
}

export function savePerformance(data: Record<string, unknown>) {
  return request.post({ url: '/performance', data })
}

export function updatePerformance(data: Record<string, unknown>) {
  return request.put({ url: '/performance', data })
}

export function confirmPerformance(id: number | string) {
  return request.put({ url: `/performance/${id}/confirm` })
}

// ---------- 培训计划 ----------
export function getTrainingPlanPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/training/plan/page',
    params
  })
}

export function getTrainingPlanInfo(id: number | string) {
  return request.get({
    url: `/training/plan/${id}`
  })
}

export function saveTrainingPlan(data: Record<string, unknown>) {
  return request.post({ url: '/training/plan', data })
}

export function updateTrainingPlan(data: Record<string, unknown>) {
  return request.put({ url: '/training/plan', data })
}

export function finishTrainingPlan(id: number | string) {
  return request.put({ url: `/training/plan/${id}/finish` })
}

export function removeTrainingPlan(ids: Array<number | string>) {
  return request.delete({ url: `/training/plan/${ids.join(',')}` })
}

// ---------- 参训记录 ----------
export function getTrainingRecordPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/training/record/page',
    params
  })
}

export function getTrainingRecordInfo(id: number | string) {
  return request.get({
    url: `/training/record/${id}`
  })
}

export function saveTrainingRecord(data: Record<string, unknown>) {
  return request.post({ url: '/training/record', data })
}

export function updateTrainingRecord(data: Record<string, unknown>) {
  return request.put({ url: '/training/record', data })
}

export function removeTrainingRecord(ids: Array<number | string>) {
  return request.delete({ url: `/training/record/${ids.join(',')}` })
}
