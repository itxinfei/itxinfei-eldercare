// 数据字典接口（FR-3.21.01 / 14.5.90，后端 /dict）
import { request } from '@/utils/request'

// ---------- 字典类型 ----------

// 字典类型分页
export function getDictTypePage(params?: Record<string, unknown>) {
  return request.get({
    url: '/dict/type/page',
    params
  })
}

// 字典类型详情
export function getDictTypeInfo(id: number | string) {
  return request.get({
    url: `/dict/type/${id}`
  })
}

// 新增字典类型
export function addDictType(data: Record<string, unknown>) {
  return request.post({
    url: '/dict/type',
    data
  })
}

// 修改字典类型
export function editDictType(data: Record<string, unknown>) {
  return request.put({
    url: '/dict/type',
    data
  })
}

// 删除字典类型（逻辑删除，ids 以逗号分隔）
export function removeDictType(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/dict/type/${idText}`
  })
}

// ---------- 字典数据 ----------

// 字典数据分页
export function getDictDataPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/dict/data/page',
    params
  })
}

// 字典数据详情
export function getDictDataInfo(id: number | string) {
  return request.get({
    url: `/dict/data/${id}`
  })
}

// 新增字典数据
export function addDictData(data: Record<string, unknown>) {
  return request.post({
    url: '/dict/data',
    data
  })
}

// 修改字典数据
export function editDictData(data: Record<string, unknown>) {
  return request.put({
    url: '/dict/data',
    data
  })
}

// 删除字典数据（逻辑删除，ids 以逗号分隔）
export function removeDictData(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/dict/data/${idText}`
  })
}

// 按类型取启用字典数据（供各模块下拉复用）
export function getDictDataList(dictType: string) {
  return request.get({
    url: '/dict/data/list',
    params: { dictType }
  })
}
