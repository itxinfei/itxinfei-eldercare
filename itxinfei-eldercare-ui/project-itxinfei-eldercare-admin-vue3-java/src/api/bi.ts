// 对话式 BI 数据接口（FR-3.26.01 / 14.5 FR-3.26）
// 后端：/ai/bi；仅预定义指标域只读聚合，不支持任意 SQL；流式走 SSE（fetch 读取）
import { request } from '@/utils/request'

/** 指标域 */
export interface BiMetric {
  code: string
  name: string
  keywords: string
  example: string
}

/** 会话 */
export interface BiSession {
  id: number
  userId?: number
  userName?: string
  title: string
  status: string
  statusName?: string
  createTime?: string
}

/** 回答 */
export function getBiSessionPage(params?: Record<string, unknown>) {
  return request.get({ url: '/ai/bi/session/page', params })
}

/** 新建会话 */
export function saveBiSession(data: Record<string, unknown>) {
  return request.post({ url: '/ai/bi/session', data })
}

/** 结束会话 */
export function finishBiSession(id: number | string) {
  return request.put({ url: `/ai/bi/session/finish/${id}` })
}

/** 删除会话（级联回答） */
export function removeBiSession(ids: Array<number | string>) {
  return request.delete({ url: `/ai/bi/session/${ids.join(',')}` })
}

/** 会话内回答列表 */
export function getBiAnswerList(sessionId: number | string) {
  return request.get({ url: '/ai/bi/answer/list', params: { sessionId } })
}

/** 白名单指标域列表 */
export function getBiMetrics() {
  return request.get({ url: '/ai/bi/metrics' })
}

/** 非流式提问 */
export function askBi(data: { sessionId?: number; question: string; stream?: number }) {
  return request.post({ url: '/ai/bi/ask', data })
}

/**
 * 流式提问（SSE）。逐片段回调；完成后 resolve，出错 reject。
 * 说明：axios 对 SSE 支持不佳，这里用 fetch 直接读取 text/event-stream。
 */
export async function streamBi(
  data: { sessionId?: number; question: string; stream?: number },
  onChunk: (text: string) => void,
): Promise<void> {
  const user = JSON.parse(localStorage.getItem('user') || '{}')
  const resp = await fetch('/api/ai/bi/stream', {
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
