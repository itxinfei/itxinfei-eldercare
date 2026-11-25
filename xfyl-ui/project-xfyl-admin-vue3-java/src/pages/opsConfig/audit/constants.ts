// 配置变更审计常量（对齐 docs/运营配置中心_DESIGN.md 与原型）
export const COLUMNS = [
  { colKey: 'operateTime', title: '时间', width: 160, slot: 'operateTime' },
  { colKey: 'operator', title: '操作人', width: 100, slot: 'operator' },
  { colKey: 'ruleCode', title: '规则键', minWidth: 180, slot: 'ruleCode' },
  { colKey: 'ruleType', title: '规则类型', width: 100, slot: 'ruleType' },
  {
    colKey: 'beforeValue',
    title: '变更前',
    minWidth: 150,
    slot: 'beforeValue'
  },
  { colKey: 'afterValue', title: '变更后', minWidth: 150, slot: 'afterValue' },
  {
    colKey: 'effectiveScope',
    title: '生效范围',
    width: 90,
    slot: 'effectiveScope'
  },
  { colKey: 'reason', title: '变更原因', minWidth: 160, slot: 'reason' },
  { colKey: 'op', title: '操作', width: 80, slot: 'op', fixed: 'right' }
]
