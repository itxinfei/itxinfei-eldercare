// AI 健康报告数据接口（FR-3.26.02 / 14.5 FR-3.26）
// 后端：/health-assessment + /health-report；评估结论 → AI 报告 → 医生复核签署
import { request } from '@/utils/request'

/** 健康评估记录 */
export interface HealthAssessment {
  id: number
  assessmentNo: string
  elderId: number
  elderName?: string
  assessmentDate: string
  scaleCode?: string
  scaleName?: string
  totalScore?: number
  conclusion?: string
  items?: string
  assessorId?: number
  assessorName?: string
  status: string
  statusName?: string
  createTime?: string
}

/** AI 健康报告 */
export interface HealthReport {
  id: number
  reportNo: string
  assessmentId: number
  assessmentNo?: string
  templateId?: string
  elderId?: number
  elderName?: string
  doctorId?: number
  doctorName?: string
  content?: string
  status: string
  statusName?: string
  version?: number
  failReason?: string
  signTime?: string
  model?: string
  elapsedMs?: number
  createTime?: string
}

// ---------- 健康评估 ----------
export function getAssessmentPage(params?: Record<string, unknown>) {
  return request.get({ url: '/health-assessment/page', params })
}

export function saveAssessment(data: Record<string, unknown>) {
  return request.post({ url: '/health-assessment', data })
}

export function updateAssessment(id: number | string, data: Record<string, unknown>) {
  return request.put({ url: `/health-assessment/${id}`, data })
}

/** 删除评估（接口资源仅登记 PUT，故用 put） */
export function removeAssessment(ids: Array<number | string>) {
  return request.put({ url: '/health-assessment/remove', params: { ids: ids.join(',') } })
}

export function getAssessmentInfo(id: number | string) {
  return request.get({ url: `/health-assessment/${id}` })
}

// ---------- AI 健康报告 ----------
export function getReportPage(params?: Record<string, unknown>) {
  return request.get({ url: '/health-report/page', params })
}

export function getReportInfo(id: number | string) {
  return request.get({ url: `/health-report/${id}` })
}

/** 非流式生成（幂等；forceRegenerate=true 时版本 +1） */
export function generateReport(data: { assessmentId: number; templateId?: string; forceRegenerate?: boolean }) {
  return request.post({ url: '/health-report/generate', data })
}

/** 复核签署 */
export function signReport(id: number | string) {
  return request.put({ url: `/health-report/sign/${id}` })
}

/** 删除报告（接口资源仅登记 PUT，故用 put） */
export function removeReport(ids: Array<number | string>) {
  return request.put({ url: '/health-report/remove', params: { ids: ids.join(',') } })
}

/**
 * 流式生成报告（SSE）。逐片段回调；完成后 resolve，出错 reject。
 */
export async function streamReport(
  data: { assessmentId: number; templateId?: string; forceRegenerate?: boolean },
  onChunk: (text: string) => void,
): Promise<void> {
  const user = JSON.parse(localStorage.getItem('user') || '{}')
  const resp = await fetch('/api/health-report/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      authorization: user?.token || ''
    },
    body: JSON.stringify({ ...data, stream: 1 })
  })
  if (!resp.ok || !resp.body) {
    throw new Error(`流式请求失败（${resp.status}）`)
  }
  const reader = resp.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      const text = line.startsWith('data:') ? line.slice(5).trim() : ''
      if (text) {
        onChunk(text)
      }
    }
  }
}
