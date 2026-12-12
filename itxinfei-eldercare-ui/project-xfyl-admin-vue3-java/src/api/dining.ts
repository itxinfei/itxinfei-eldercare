import { request } from '@/utils/request'
import type { ListResult } from '@/api/model/listModel'

// ==================== 菜品 ====================
// 分页查询菜品
export function getDishPage(params) {
  return request.get<ListResult>({
    url: '/dish/page',
    params
  })
}

// 查询全部启用菜品
export function getDishAllList(params = {}) {
  return request.get<ListResult>({
    url: '/dish/listAll',
    params
  })
}

// 新增菜品
export function dishInsert(params) {
  return request.post({
    url: '/dish',
    data: params
  })
}

// 修改菜品
export function dishUpdate(id, params) {
  return request.put({
    url: `/dish/${id}`,
    data: params
  })
}

// 删除菜品
export function dishDelete(id) {
  return request.delete({
    url: `/dish/${id}`
  })
}

// 菜品详情
export function dishDetail(id) {
  return request.get({
    url: `/dish/${id}`
  })
}

// ==================== 套餐 ====================
// 分页查询套餐
export function getMealPackagePage(params) {
  return request.get<ListResult>({
    url: '/mealPackage/page',
    params
  })
}

// 查询全部启用套餐
export function getMealPackageAllList(params = {}) {
  return request.get<ListResult>({
    url: '/mealPackage/listAll',
    params
  })
}

// 新增套餐
export function mealPackageInsert(params) {
  return request.post({
    url: '/mealPackage',
    data: params
  })
}

// 修改套餐
export function mealPackageUpdate(id, params) {
  return request.put({
    url: `/mealPackage/${id}`,
    data: params
  })
}

// 删除套餐
export function mealPackageDelete(id) {
  return request.delete({
    url: `/mealPackage/${id}`
  })
}

// 套餐详情
export function mealPackageDetail(id) {
  return request.get({
    url: `/mealPackage/${id}`
  })
}

// ==================== 点餐 ====================
// 分页查询点餐记录
export function getDiningOrderPage(params) {
  return request.get<ListResult>({
    url: '/diningOrder/page',
    params
  })
}

// 新增点餐记录
export function diningOrderInsert(params) {
  return request.post({
    url: '/diningOrder',
    data: params
  })
}

// 更新点餐状态
export function diningOrderUpdateStatus(id, status) {
  return request.put({
    url: `/diningOrder/${id}/status/${status}`
  })
}

// 删除点餐记录
export function diningOrderDelete(id) {
  return request.delete({
    url: `/diningOrder/${id}`
  })
}

// 点餐记录详情
export function diningOrderDetail(id) {
  return request.get({
    url: `/diningOrder/${id}`
  })
}
