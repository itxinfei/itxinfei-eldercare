// 分级巡查数据接口（14.5 FR-3.30.06）
// 后端：/patrol；口径：计划绑老人、逾期只记录 + 待办可见（不发外部消息）、频次走运营配置中心
import { request } from '@/utils/request'

/** 计划状态 */
export const PLAN_STATUS_OPTIONS = [
  { value: '0', label: '待执行' },
  { value: '1', label: '已执行' },
  { value: '2', label: '逾期' },
  { value: '3', label: '已处理' }
]

/** 班次 */
export const SHIFT_OPTIONS = [
  { value: 'DAY', label: '白班' },
  { value: 'NIGHT', label: '夜班' }
]

/** 逾期状态 */
export const OVERDUE_STATUS_OPTIONS = [
  { value: '0', label: '待处理' },
  { value: '1', label: '已处理' }
]

export interface PatrolPlanItem {
  id: number
  elderId?: number
  elderName?: string
  bedNumber?: string
  shiftDate?: string
  shiftCode?: string
  dutyStaffName?: string
  levelName?: string
  patrolTime?: string
  intervalHours?: number
  nightRequired?: string
  status?: string
  remark?: string
  createTime?: string
  records?: PatrolRecordItem[]
}

export interface PatrolRecordItem {
  id: number
  planId?: number
  operatorName?: string
  executeTime?: string
  evidence?: string
  retentionYears?: number
}

export interface PatrolGenerateResult {
  generated: number
  duplicated: number
  skipped: number
  warnings?: string[]
}

export interface PatrolOverdueItem {
  id: number
  planId?: number
  elderName?: string
  bedNumber?: string
  levelName?: string
  planTime?: string
  overdueTime?: string
  ownerName?: string
  status?: string
  handleOperatorName?: string
  handleTime?: string
  handleRemark?: string
}

/** 计划分页 */
export function getPatrolPlanPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/patrol/plan/page',
    params
  })
}

/** 计划详情（含执行留痕） */
export function getPatrolPlanInfo(id: number | string) {
  return request.get({
    url: `/patrol/plan/${id}`
  })
}

/** 生成巡查计划（幂等；shiftCode 不传 = 白班 + 夜班） */
export function generatePatrolPlan(data: { shiftDate: string; shiftCode?: string }) {
  return request.post({
    url: '/patrol/plan/generate',
    data
  })
}

/** 执行巡查并留痕 */
export function savePatrolRecord(data: { planId: number | string; evidence?: string; remark?: string }) {
  return request.post({
    url: '/patrol/record',
    data
  })
}

/** 逾期明细分页 */
export function getPatrolOverduePage(params?: Record<string, unknown>) {
  return request.get({
    url: '/patrol/overdue/page',
    params
  })
}

/** 逾期明细详情 */
export function getPatrolOverdueInfo(id: number | string) {
  return request.get({
    url: `/patrol/overdue/${id}`
  })
}

/** 扫描到期未执行计划（幂等；shiftDate 不传 = 全部班次日期）
 *  注：请求层在 POST 无 data 时会把 params 当 body，故这里直接拼到 url query。 */
export function scanPatrolOverdue(shiftDate?: string) {
  const suffix = shiftDate ? `?shiftDate=${encodeURIComponent(shiftDate)}` : ''
  return request.post({
    url: `/patrol/overdue/scan${suffix}`
  })
}

/** 处理逾期（原因必填） */
export function handlePatrolOverdue(id: number | string, handleRemark: string) {
  return request.post({
    url: `/patrol/overdue/handle/${id}`,
    data: { handleRemark }
  })
}
