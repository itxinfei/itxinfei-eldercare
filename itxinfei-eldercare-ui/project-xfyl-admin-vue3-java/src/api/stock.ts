// 物资与仓库 · 仓库/库位/入库/出库/库存接口（FR-3.19.02 / FR-3.19.03）
import { request } from '@/utils/request'

// ---------- 仓库 ----------
export function getWarehousePage(params?: Record<string, unknown>) {
  return request.get({ url: '/warehouse/page', params })
}

export function getWarehouseList(params?: Record<string, unknown>) {
  return request.get({ url: '/warehouse/list', params })
}

export function getWarehouseEnabledList() {
  return request.get({ url: '/warehouse/enabled-list' })
}

export function addWarehouse(data: Record<string, unknown>) {
  return request.post({ url: '/warehouse', data })
}

export function editWarehouse(data: Record<string, unknown>) {
  return request.put({ url: '/warehouse', data })
}

export function removeWarehouse(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({ url: `/warehouse/${idText}` })
}

// ---------- 库位 ----------
export function getLocationPage(params?: Record<string, unknown>) {
  return request.get({ url: '/location/page', params })
}

export function getLocationList(params?: Record<string, unknown>) {
  return request.get({ url: '/location/list', params })
}

export function getLocationEnabledList() {
  return request.get({ url: '/location/enabled-list' })
}

export function addLocation(data: Record<string, unknown>) {
  return request.post({ url: '/location', data })
}

export function editLocation(data: Record<string, unknown>) {
  return request.put({ url: '/location', data })
}

export function removeLocation(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({ url: `/location/${idText}` })
}

// ---------- 入库单 ----------
export function getInboundPage(params?: Record<string, unknown>) {
  return request.get({ url: '/inbound/page', params })
}

export function getInboundInfo(id: number | string) {
  return request.get({ url: `/inbound/${id}` })
}

export function addInbound(data: Record<string, unknown>) {
  return request.post({ url: '/inbound', data })
}

export function qualityCheckInbound(id: number | string, data: { qualityResult: number; remark?: string }) {
  return request.post({ url: `/inbound/${id}/quality-check`, data })
}

export function removeInbound(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({ url: `/inbound/${idText}` })
}

// ---------- 出库单 ----------
export function getOutboundPage(params?: Record<string, unknown>) {
  return request.get({ url: '/outbound/page', params })
}

export function getOutboundInfo(id: number | string) {
  return request.get({ url: `/outbound/${id}` })
}

export function addOutbound(data: Record<string, unknown>) {
  return request.post({ url: '/outbound', data })
}

export function approveOutbound(id: number | string, data: { pass: boolean; rejectReason?: string }) {
  return request.post({ url: `/outbound/${id}/approve`, data })
}

export function removeOutbound(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({ url: `/outbound/${idText}` })
}

// ---------- 库存查询（FR-3.19.03） ----------
export function getStockPage(params?: Record<string, unknown>) {
  return request.get({ url: '/stock/page', params })
}

export function getStockWarning(params?: Record<string, unknown>) {
  return request.get({ url: '/stock/warning', params })
}

export function getStockStatistics() {
  return request.get({ url: '/stock/statistics' })
}
