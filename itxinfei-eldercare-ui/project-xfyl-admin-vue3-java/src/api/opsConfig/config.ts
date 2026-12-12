// 系统参数接口（FR-3.21.02 / 14.5.91，后端 /config）
import { request } from '@/utils/request'

// 分页列表
export function getConfigPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/config/page',
    params
  })
}

// 详情
export function getConfigInfo(id: number | string) {
  return request.get({
    url: `/config/${id}`
  })
}

// 按 key 读取参数值（运行时）
export function getConfigValue(key: string) {
  return request.get({
    url: '/config/value',
    params: { key }
  })
}

// 新增
export function addConfig(data: Record<string, unknown>) {
  return request.post({
    url: '/config',
    data
  })
}

// 修改
export function editConfig(data: Record<string, unknown>) {
  return request.put({
    url: '/config',
    data
  })
}

// 删除（逻辑删除，ids 以逗号分隔）
export function removeConfig(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/config/${idText}`
  })
}
