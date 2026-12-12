// 物资主数据接口（FR-3.19.01 / 14.5.87，后端 /material-category、/supplier、/material）
import { request } from '@/utils/request'

// ---------- 物资分类 ----------
export function getMaterialCategoryPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/material-category/page',
    params
  })
}

export function getMaterialCategoryList(params?: Record<string, unknown>) {
  return request.get({
    url: '/material-category/list',
    params
  })
}

export function getMaterialCategoryInfo(id: number | string) {
  return request.get({
    url: `/material-category/${id}`
  })
}

export function addMaterialCategory(data: Record<string, unknown>) {
  return request.post({
    url: '/material-category',
    data
  })
}

export function editMaterialCategory(data: Record<string, unknown>) {
  return request.put({
    url: '/material-category',
    data
  })
}

export function removeMaterialCategory(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/material-category/${idText}`
  })
}

// ---------- 供应商 ----------
export function getSupplierPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/supplier/page',
    params
  })
}

export function getSupplierList(params?: Record<string, unknown>) {
  return request.get({
    url: '/supplier/list',
    params
  })
}

export function getSupplierEnabledList() {
  return request.get({
    url: '/supplier/enabled-list'
  })
}

export function getSupplierInfo(id: number | string) {
  return request.get({
    url: `/supplier/${id}`
  })
}

export function addSupplier(data: Record<string, unknown>) {
  return request.post({
    url: '/supplier',
    data
  })
}

export function editSupplier(data: Record<string, unknown>) {
  return request.put({
    url: '/supplier',
    data
  })
}

export function removeSupplier(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/supplier/${idText}`
  })
}

// ---------- 物资档案 ----------
export function getMaterialPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/material/page',
    params
  })
}

export function getMaterialList(params?: Record<string, unknown>) {
  return request.get({
    url: '/material/list',
    params
  })
}

export function getMaterialEnabledList() {
  return request.get({
    url: '/material/enabled-list'
  })
}

export function getMaterialInfo(id: number | string) {
  return request.get({
    url: `/material/${id}`
  })
}

export function addMaterial(data: Record<string, unknown>) {
  return request.post({
    url: '/material',
    data
  })
}

export function editMaterial(data: Record<string, unknown>) {
  return request.put({
    url: '/material',
    data
  })
}

export function removeMaterial(ids: Array<number | string> | string) {
  const idText = Array.isArray(ids) ? ids.join(',') : ids
  return request.delete({
    url: `/material/${idText}`
  })
}
