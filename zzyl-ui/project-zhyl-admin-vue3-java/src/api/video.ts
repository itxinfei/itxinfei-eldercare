import { request } from '@/utils/request'
import type { ListResult } from '@/api/model/listModel'

// 分页查询视频设备
export function getVideoDevicePage(params) {
  return request.get<ListResult>({
    url: '/videoDevice/page',
    params
  })
}

// 新增视频设备
export function videoDeviceInsert(params) {
  return request.post({
    url: '/videoDevice',
    data: params
  })
}

// 修改视频设备
export function videoDeviceUpdate(id, params) {
  return request.put({
    url: `/videoDevice/${id}`,
    data: params
  })
}

// 删除视频设备
export function videoDeviceDelete(id) {
  return request.delete({
    url: `/videoDevice/${id}`
  })
}

// 查询视频设备详情
export function videoDeviceDetail(id) {
  return request.get({
    url: `/videoDevice/${id}`
  })
}
