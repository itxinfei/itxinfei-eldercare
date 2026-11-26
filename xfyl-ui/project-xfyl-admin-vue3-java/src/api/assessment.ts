// 能力评估数据接口（14.5 FR-3.30.01 / FR-3.30.02）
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

/**
 * 清理查询参数中的空值（undefined/null/空串）。
 * 项目 Axios 拦截器会把 GET 参数逐项手工拼进 URL（src/utils/request/Axios.ts），
 * undefined 会被拼成字面量 "undefined" 发给后端，导致 SQL 报 DATE 类型错误、接口 500。
 * 这里统一剔除空值，避免各页面重复踩坑。
 */
function cleanParams(params?: Record<string, unknown>) {
  if (!params) return undefined
  const out: Record<string, unknown> = {}
  Object.keys(params).forEach((key) => {
    const value = params[key]
    if (value !== undefined && value !== null && value !== '') {
      out[key] = value
    }
  })
  return out
}

/** 评估台账分页 */
export function getAssessmentPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/assessment/page',
    params: cleanParams(params)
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
    params: cleanParams(params)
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
