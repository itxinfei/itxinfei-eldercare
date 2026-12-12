// 运营规则配置常量（对齐 docs/运营配置中心_DESIGN.md 与原型）
// 高风险清单与后端 OpsRuleConfigServiceImpl.HIGH_RISK 保持一致
export const HIGH_RISK_RULES = [
  'bill.prorate.bed',
  'bill.overdue.days',
  'refund.max.count',
  'bill.data.scope'
]

// 规则类型（后端 ruleType 取值）
export const RULE_TYPE_OPTIONS = [
  { label: '价格', value: 'price' },
  { label: '折扣', value: 'discount' },
  { label: '等级映射', value: 'level-map' },
  { label: '审批', value: 'approval' },
  { label: '数据范围', value: 'data-scope' },
  { label: '限额', value: 'limit' }
]

// 生效范围（后端 effectiveScope 取值）
export const SCOPE_OPTIONS = [
  { label: '全局', value: 'global' },
  { label: '本机构', value: 'dept' },
  { label: '老人', value: 'elder' }
]

// 状态（后端 status：0 启用 / 1 停用）
export const STATUS_OPTIONS = [
  { label: '启用', value: '0' },
  { label: '停用', value: '1' }
]

export const RULE_TYPE_LABEL: Record<string, string> = RULE_TYPE_OPTIONS.reduce(
  (acc, item) => {
    acc[item.value] = item.label
    return acc
  },
  {} as Record<string, string>
)

export const SCOPE_LABEL: Record<string, string> = SCOPE_OPTIONS.reduce(
  (acc, item) => {
    acc[item.value] = item.label
    return acc
  },
  {} as Record<string, string>
)

// 规则类型标签主题
export const RULE_TYPE_THEME: Record<string, string> = {
  price: 'primary',
  discount: 'primary',
  'level-map': 'default',
  approval: 'warning',
  'data-scope': 'success',
  limit: 'danger'
}

// 生效范围标签主题
export const SCOPE_THEME: Record<string, string> = {
  global: 'primary',
  dept: 'warning',
  elder: 'default'
}

export const COLUMNS = [
  { colKey: 'ruleName', title: '规则名', minWidth: 150, ellipsis: true },
  { colKey: 'ruleCode', title: '规则键', minWidth: 190, ellipsis: true },
  { colKey: 'ruleType', title: '规则类型', width: 110, slot: 'ruleType' },
  { colKey: 'ruleValue', title: '当前值', minWidth: 200, slot: 'ruleValue' },
  {
    colKey: 'effectiveScope',
    title: '生效范围',
    width: 100,
    slot: 'effectiveScope'
  },
  { colKey: 'status', title: '状态', width: 90, slot: 'status' },
  { colKey: 'updateTime', title: '更新时间', width: 160, slot: 'updateTime' },
  { colKey: 'op', title: '操作', width: 160, slot: 'op', fixed: 'right' }
]
