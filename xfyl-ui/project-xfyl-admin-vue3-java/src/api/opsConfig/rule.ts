// 运营规则配置接口（FR-3.21.03 / 14.5.112，后端 /ops/rule）
import { request } from '@/utils/request'

// 条件列表
export function getRuleList(params?: Record<string, unknown>) {
  return request.get({
    url: '/ops/rule/list',
    params
  })
}

// 分页列表
export function getRulePage(params?: Record<string, unknown>) {
  return request.get({
    url: '/ops/rule/page',
    params
  })
}

// 详情
export function getRuleInfo(id: number | string) {
  return request.get({
    url: `/ops/rule/${id}`
  })
}

// 新增
export function addRule(data: Record<string, unknown>) {
  return request.post({
    url: '/ops/rule',
    data
  })
}

// 修改
export function editRule(data: Record<string, unknown>) {
  return request.put({
    url: '/ops/rule',
    data
  })
}

// 删除（逻辑删除，ids 以逗号分隔）
export function removeRule(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/ops/rule/${idText}`
  })
}

// 变更历史
export function getRuleHistory(ruleCode: string) {
  return request.get({
    url: '/ops/rule/history',
    params: { ruleCode }
  })
}
