// 营销获客数据接口（FR-3.23.01 / 14.5.96 + FR-3.23.02 / 14.5.97）
// 后端：/lead、/bed-reservation；口径为规划级建议值（Q-187/Q-188/Q-189/Q-190 待业务确认）
import { request } from '@/utils/request'

// ---------- 意向客户 ----------
/** 分页列表（手机号脱敏） */
export function getLeadPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/lead/page',
    params
  })
}

export function getLeadInfo(id: number | string) {
  return request.get({
    url: `/lead/${id}`
  })
}

/** 登记咨询（线索 + 首条咨询 + 标签，单事务）；duplicate=true 时疑似重复 */
export function saveLead(data: Record<string, unknown>) {
  return request.post({
    url: '/lead',
    data
  })
}

/** 跟进（新线索首次跟进自动推进到已联系） */
export function followUpLead(id: number | string, data: Record<string, unknown>) {
  return request.post({
    url: `/lead/${id}/followUp`,
    data
  })
}

/** 标签全量覆盖 */
export function updateLeadTags(id: number | string, data: Record<string, unknown>) {
  return request.put({
    url: `/lead/${id}/tags`,
    data
  })
}

/** 阶段变更（非法迁移返回「阶段状态非法」） */
export function changeLeadStage(id: number | string, data: Record<string, unknown>) {
  return request.put({
    url: `/lead/${id}/stage`,
    data
  })
}

/** 漏斗统计 */
export function getLeadFunnel() {
  return request.get({
    url: '/lead/funnel'
  })
}

/** 字典选项（来源/标签，来自规则配置） */
export function getLeadOptions() {
  return request.get({
    url: '/lead/options'
  })
}

/** 可预定线索（阶段=意向/到访，供床位预定下拉；手机号脱敏） */
export function getBookableLeads() {
  return request.get({
    url: '/lead/bookable'
  })
}

/** 导出线索数据（JSON，手机号脱敏；前端生成 CSV） */
export function getLeadExportData(params?: Record<string, unknown>) {
  return request.get({
    url: '/lead/export',
    params
  })
}

// ---------- 床位预定 ----------
export function getBedReservationPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/bed-reservation/page',
    params
  })
}

/** 提交预定（0 待确认；不改写 bed.status） */
export function saveBedReservation(data: Record<string, unknown>) {
  return request.post({
    url: '/bed-reservation',
    data
  })
}

/** 确认预定（CAS 0→1） */
export function confirmBedReservation(id: number | string) {
  return request.put({
    url: `/bed-reservation/${id}/confirm`
  })
}

/** 取消预定（CAS 0/1→3，释放占用） */
export function cancelBedReservation(id: number | string) {
  return request.put({
    url: `/bed-reservation/${id}/cancel`
  })
}

/** 预定转化统计 */
export function getBedReservationConversion() {
  return request.get({
    url: '/bed-reservation/conversion'
  })
}

/** 可选床位列表（含状态，仅空闲可提交） */
export function getBookableBeds() {
  return request.get({
    url: '/bed-reservation/beds'
  })
}

/** 手动触发过期扫描（定时任务同款逻辑） */
export function scanBedReservationExpired() {
  return request.post({
    url: '/bed-reservation/scanExpired'
  })
}
