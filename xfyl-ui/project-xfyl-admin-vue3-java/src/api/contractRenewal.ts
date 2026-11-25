// 合同模板 / 合同续签（FR-3.20.01 / FR-3.20.02，后端 /contractTemplate、/contractRenewal）
// 口径拍板：不动 contract 表；续签单状态 0 待确认 / 1 已确认 / 2 已关闭
import { request } from '@/utils/request'

// ---------- 合同模板 ----------
export function getContractTemplatePage(params?: Record<string, unknown>) {
  return request.get({
    url: '/contractTemplate/page',
    params
  })
}

export function getContractTemplateList(params?: Record<string, unknown>) {
  return request.get({
    url: '/contractTemplate/list',
    params
  })
}

export function getContractTemplateEnabledList() {
  return request.get({
    url: '/contractTemplate/enabled-list'
  })
}

export function getContractTemplateInfo(id: number | string) {
  return request.get({
    url: `/contractTemplate/${id}`
  })
}

export function addContractTemplate(data: Record<string, unknown>) {
  return request.post({
    url: '/contractTemplate',
    data
  })
}

export function editContractTemplate(data: Record<string, unknown>) {
  return request.put({
    url: '/contractTemplate',
    data
  })
}

export function removeContractTemplate(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/contractTemplate/${idText}`
  })
}

export function publishContractTemplate(id: number | string) {
  return request.post({
    url: `/contractTemplate/${id}/publish`
  })
}

export function disableContractTemplate(id: number | string) {
  return request.post({
    url: `/contractTemplate/${id}/disable`
  })
}

export function enableContractTemplate(id: number | string) {
  return request.post({
    url: `/contractTemplate/${id}/enable`
  })
}

// ---------- 合同续签 ----------
export function getContractRenewalPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/contractRenewal/page',
    params
  })
}

export function getContractRenewalPending(params?: Record<string, unknown>) {
  return request.get({
    url: '/contractRenewal/pending',
    params
  })
}

export function getContractRenewalInfo(id: number | string) {
  return request.get({
    url: `/contractRenewal/${id}`
  })
}

export function scanContractRenewal() {
  return request.post({
    url: '/contractRenewal/scan'
  })
}

/** 确认 / 关闭：pass=true→已确认；pass=false→已关闭（remark 必填） */
export function confirmContractRenewal(id: number | string, pass: boolean, remark?: string) {
  let url = `/contractRenewal/${id}/confirm?pass=${pass}`
  if (remark) {
    url += `&remark=${encodeURIComponent(remark)}`
  }
  return request.post({ url })
}

export function removeContractRenewal(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/contractRenewal/${idText}`
  })
}
