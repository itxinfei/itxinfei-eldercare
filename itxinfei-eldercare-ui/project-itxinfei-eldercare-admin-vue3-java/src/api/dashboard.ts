import { request } from '@/utils/request'

// 看板统计数据（收益/退款/入退/服务 今日/周/月）
export function getDashboardStatistics() {
  return request.get({
    url: '/dashboard/statistics'
  })
}
