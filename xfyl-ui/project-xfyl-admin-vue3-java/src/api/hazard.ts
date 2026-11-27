// 重大事故隐患判定工作流数据接口（14.5 FR-3.30.07）
// 后端：/hazard；红线：系统只留痕 + 提示，不输出「自动判定合规」结论，不替代监管执法
import { request } from '@/utils/request'

/** 要素类型 */
export const ELEMENT_TYPE_OPTIONS = [
  { value: '1', label: '直接判定' },
  { value: '2', label: '综合判定' },
  { value: '3', label: '排除' }
]

/** 核查结果 */
export const CHECK_RESULT_OPTIONS = [
  { value: '1', label: '符合' },
  { value: '2', label: '不符合' },
  { value: '3', label: '不适用' }
]

/** 命中级别 */
export const HIT_LEVEL_OPTIONS = [
  { value: '0', label: '无' },
  { value: '1', label: '疑似重大隐患' },
  { value: '2', label: '综合判定提示' }
]

/** 核查记录状态（F07-1） */
export const RECORD_STATUS_OPTIONS = [
  { value: '0', label: '未核查' },
  { value: '1', label: '核查中' },
  { value: '2', label: '符合' },
  { value: '3', label: '不符合' },
  { value: '4', label: '整改中' },
  { value: '5', label: '已销项' }
]

/** 整改工单状态 */
export const RECTIFY_STATUS_OPTIONS = [
  { value: '0', label: '待整改' },
  { value: '1', label: '整改中' },
  { value: '2', label: '已销项' }
]

export interface HazardElementItem {
  id: number
  elementCode?: string
  elementName?: string
  elementType?: string
  category?: string
  checkCycleDays?: number
  enabled?: string
  sortNo?: number
  sourceBasis?: string
  remark?: string
}

export interface HazardCheckRecordItem {
  id: number
  elementId?: number
  elementCode?: string
  elementName?: string
  elementType?: string
  checkPeriodStart?: string
  checkPeriodEnd?: string
  result?: string
  evidence?: string
  operatorName?: string
  checkTime?: string
  hitLevel?: string
  status?: string
  rectifyDeadline?: string
  remark?: string
  rectifyId?: number
  rectifyStatus?: string
  closeOperatorName?: string
  finishTime?: string
}

/** 要素库分页 */
export function getHazardElementPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/hazard/element/page',
    params
  })
}

/** 要素详情 */
export function getHazardElementInfo(id: number | string) {
  return request.get({
    url: `/hazard/element/${id}`
  })
}

/** 新增/修改要素（id 为空走新增；编码创建后不可改） */
export function saveHazardElement(data: Record<string, unknown>) {
  return request.post({
    url: '/hazard/element/save',
    data
  })
}

/** 提交核查（同要素同周期重复提交由后端拒绝） */
export function submitHazardCheck(data: {
  elementId: number | string
  checkPeriodStart?: string
  result: string
  evidence?: string
  remark?: string
}) {
  return request.post({
    url: '/hazard/check',
    data
  })
}

/** 核查记录分页（含工单信息） */
export function getHazardRecordPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/hazard/record/page',
    params
  })
}

/** 核查记录详情 */
export function getHazardRecordInfo(id: number | string) {
  return request.get({
    url: `/hazard/record/${id}`
  })
}

/** 填报整改措施/期限 */
export function updateHazardRectify(
  id: number | string,
  data: { rectification: string; dueDate?: string; remark?: string }
) {
  return request.post({
    url: `/hazard/rectify/${id}`,
    data
  })
}

/** 销项闭环（0/1 → 2） */
export function closeHazardRectify(id: number | string, closeRemark?: string) {
  const suffix = closeRemark ? `?closeRemark=${encodeURIComponent(closeRemark)}` : ''
  return request.post({
    url: `/hazard/rectify/close/${id}${suffix}`
  })
}
