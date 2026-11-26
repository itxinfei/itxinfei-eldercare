// 能力评估数据接口（14.5 FR-3.30.01 / FR-3.30.02 / FR-3.30.03）
// 后端：/assessment；维度清单、分值域、复评周期、国标映射全部来自运营配置中心，页面不硬编码口径
import { request } from '@/utils/request'

/** 维度配置项（字典 assessment_dimension + 规则 assessment.dimensionScoreRange） */
export interface DimensionConfig {
  dimensionCode: string
  dimensionName: string
  minScore: number
  maxScore: number
  nationalCode?: string
}

// 注：GET 空参（undefined/null/空串）由 Axios 拦截器统一剔除，此处直接透传。

/** 评估台账分页 */
export function getAssessmentPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/assessment/page',
    params
  })
}

/** 评估详情（主表 + 维度取值 + 版本快照） */
export function getAssessmentInfo(id: number | string) {
  return request.get({
    url: `/assessment/${id}`
  })
}

/** 版本快照列表（只读） */
export function getAssessmentVersions(assessmentId: number | string) {
  return request.get({
    url: '/assessment/version/list',
    params: { assessmentId }
  })
}

/** 维度配置（渲染评估表单用） */
export function getDimensionConfig() {
  return request.get({
    url: '/assessment/dimension-config'
  })
}

/** 保存草稿（新增） */
export function saveAssessment(data: Record<string, unknown>) {
  return request.post({
    url: '/assessment/save',
    data
  })
}

/** 修改草稿（仅草稿态） */
export function updateAssessment(data: Record<string, unknown>) {
  return request.put({
    url: '/assessment/update',
    data
  })
}

/** 提交评估（校验必填维度齐全 + 分值域 + 总分，生成版本快照） */
export function submitAssessment(id: number | string) {
  return request.post({
    url: `/assessment/submit/${id}`
  })
}

/** 确认评估（按配置周期生成复评计划） */
export function confirmAssessment(id: number | string) {
  return request.post({
    url: `/assessment/confirm/${id}`
  })
}

/** 删除评估（仅草稿态） */
export function removeAssessment(id: number | string) {
  return request.delete({
    url: `/assessment/${id}`
  })
}

/** 复评计划分页（逾期实时计算） */
export function getReviewPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/assessment/review/page',
    params
  })
}

/** 完成复评 */
export function finishReview(id: number | string) {
  return request.post({
    url: `/assessment/review/finish/${id}`
  })
}

/** 取消复评计划（原因必填，走 query 与后端 @RequestParam 对应） */
export function cancelReview(id: number | string, remark: string) {
  return request.post({
    url: `/assessment/review/cancel/${id}?remark=${encodeURIComponent(remark)}`
  })
}

// ==================== FR-3.30.03 结论联动 ====================

/** 联动建议状态：0待联动/1已建议/2已确认/3已告知 */
export const LINK_STATUS_OPTIONS = [
  { value: '0', label: '待联动' },
  { value: '1', label: '已建议' },
  { value: '2', label: '已确认' },
  { value: '3', label: '已告知' }
]

/** 联动建议留痕行 */
export interface AssessmentLinkItem {
  id: number
  assessmentId: number
  elderId?: number
  elderName?: string
  assessmentNo?: string
  versionNo?: number
  levelName?: string
  totalScore?: number
  /** 护理计划建议项 JSON 数组串（[{item,freq}]） */
  planItems?: string
  patrolFreq?: string
  status?: string
  confirmOperatorName?: string
  confirmTime?: string
  /** 告知授权校验状态：0未校验/1已授权/2未授权 */
  consentStatus?: string
  notifyOperatorName?: string
  notifyTime?: string
  /** 当前有效版本：1有效/0历史 */
  activeFlag?: string
  remark?: string
  createTime?: string
}

/** 联动链留痕追溯（含历史版本，当前有效排最前） */
export function getAssessmentTrace(id: number | string) {
  return request.get({
    url: `/assessment/${id}/trace`
  })
}

/** 生成联动建议（按 assessmentId 幂等） */
export function linkAssessmentPlan(id: number | string) {
  return request.post({
    url: `/assessment/${id}/link-plan`
  })
}

/** 确认联动建议（仅置状态留痕） */
export function confirmAssessmentLink(id: number | string) {
  return request.post({
    url: `/assessment/${id}/link-confirm`
  })
}

/** 重新联动（旧记录置历史，不静默覆盖） */
export function rebuildAssessmentLink(id: number | string) {
  return request.post({
    url: `/assessment/${id}/link-rebuild`
  })
}

/** 标记已告知（校验单独同意授权，仅置状态位） */
export function notifyAssessmentLink(id: number | string) {
  return request.post({
    url: `/assessment/${id}/notify`
  })
}
