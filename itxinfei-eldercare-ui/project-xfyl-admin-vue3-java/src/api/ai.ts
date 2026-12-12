import { request } from '@/utils/request'
import type { ListResult } from '@/api/model/listModel'

// 智能对话
export function aiChat(params: { question: string; sessionId?: string }) {
  return request.post({
    url: '/ai/chat',
    data: params
  })
}

// 分页查询知识条目
export function getKnowledgePage(params) {
  return request.get<ListResult>({
    url: '/ai/knowledge/page',
    params
  })
}

// 新增知识条目
export function knowledgeInsert(params) {
  return request.post({
    url: '/ai/knowledge',
    data: params
  })
}

// 修改知识条目
export function knowledgeUpdate(id, params) {
  return request.put({
    url: `/ai/knowledge/${id}`,
    data: params
  })
}

// 删除知识条目
export function knowledgeDelete(id) {
  return request.delete({
    url: `/ai/knowledge/${id}`
  })
}

// 查询知识条目详情
export function knowledgeDetail(id) {
  return request.get({
    url: `/ai/knowledge/${id}`
  })
}
