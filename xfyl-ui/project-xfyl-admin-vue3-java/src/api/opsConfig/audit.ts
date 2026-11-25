// 配置变更审计接口（FR-3.21.04 / 14.5.113，后端 /ops/log）
import { request } from '@/utils/request'

// 审计流水分页（只读，普通角色无删除接口）
export function getAuditPage(params?: Record<string, unknown>) {
  return request.get({
    url: '/ops/log/page',
    params
  })
}
