// 机构膳食营养配餐数据接口（14.5 FR-3.30.10）
// 后端：/meal；边界：本卡只做后厨配餐与执行留痕，不含 FR-3.10 家属点餐下单
import { request } from '@/utils/request'

/** 计划状态 */
export const PLAN_STATUS_OPTIONS = [
  { value: '0', label: '草稿' },
  { value: '1', label: '已发布' },
  { value: '2', label: '执行中' },
  { value: '3', label: '已完成' },
  { value: '4', label: '异常' }
]

/** 餐次 */
export const MEAL_TIME_OPTIONS = [
  { value: '1', label: '早餐' },
  { value: '2', label: '午餐' },
  { value: '3', label: '晚餐' },
  { value: '4', label: '加餐' }
]

/** 是否 */
export const YES_NO_OPTIONS = [
  { value: '1', label: '是' },
  { value: '0', label: '否' }
]

export interface MealPlanItemRow {
  id?: number
  planId?: number
  mealTime?: string
  mealTimeName?: string
  dish?: string
  nutritionTarget?: string
  sampleRetention?: string
  sortNo?: number
  remark?: string
}

export interface MealPlanItem {
  id: number
  weekStart?: string
  levelName?: string
  mealType?: string
  status?: string
  nutritionTarget?: string
  sampleRetention?: string
  publishOperatorName?: string
  publishTime?: string
  remark?: string
  createTime?: string
  items?: MealPlanItemRow[]
}

export interface MealExecuteRecordItem {
  id: number
  planId?: number
  executeDate?: string
  mealTime?: string
  mealTimeName?: string
  actual?: string
  abnormal?: string
  abnormalDesc?: string
  sampleRetention?: string
  evidence?: string
  operatorName?: string
  executeTime?: string
  remark?: string
  weekStart?: string
  levelName?: string
  mealType?: string
}

export interface MealGenerateResult {
  generated: number
  duplicated: number
  skipped: number
  warnings?: string[]
}

/** 在住老人当前有效等级（生成计划下拉用） */
export function getMealLevelOptions() {
  return request.get({
    url: '/meal/level/options'
  })
}

/** 计划分页 */
export function getMealPlanPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/meal/plan/page',
    params
  })
}
/** 计划详情（含明细） */
export function getMealPlanInfo(id: number | string) {
  return request.get({
    url: `/meal/plan/${id}`
  })
}

/** 生成周配餐计划（幂等；缺膳食类别配置整体拒绝并告警） */
export function generateMealPlan(data: { weekStart: string; levelNames?: string[] }) {
  return request.post({
    url: '/meal/plan/generate',
    data
  })
}

/** 发布计划（0→1） */
export function publishMealPlan(id: number | string) {
  return request.post({
    url: `/meal/plan/publish/${id}`
  })
}

/** 保存计划明细（按餐次全量覆盖，仅草稿可改） */
export function saveMealItems(data: { planId: number | string; items: MealPlanItemRow[] }) {
  return request.post({
    url: '/meal/item/save',
    data
  })
}

/** 执行登记（需计划已发布；追加写） */
export function executeMeal(data: {
  planId: number | string
  itemId?: number | string
  executeDate: string
  mealTime?: string
  actual?: string
  abnormal?: string
  abnormalDesc?: string
  evidence?: string
  remark?: string
}) {
  return request.post({
    url: '/meal/execute',
    data
  })
}

/** 执行记录分页 */
export function getMealRecordPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/meal/record/page',
    params
  })
}

/** 执行记录详情 */
export function getMealRecordInfo(id: number | string) {
  return request.get({
    url: `/meal/record/${id}`
  })
}
