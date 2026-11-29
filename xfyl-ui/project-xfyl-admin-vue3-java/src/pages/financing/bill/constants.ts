export const COLUMNS = [
  // 列宽预算：内容区在 1280 视口下约 993px（扣除 208 侧栏与页面内边距），
  // 下列 8 列合计 963px，留余量给 t-table 均分；超预算时先合并从属字段为双行，不压缩文字
  {
    title: '序号',
    align: 'left',
    width: 64,
    minWidth: 64,
    colKey: 'rowIndex'
  },
  {
    title: '账单编号',
    width: 145,
    minWidth: 145,
    colKey: 'billNo'
  },
  {
    title: '类型/月份',
    width: 100,
    minWidth: 100,
    colKey: 'billTypeMonth'
  },
  {
    title: '老人信息',
    width: 170,
    minWidth: 170,
    colKey: 'elderInfo'
  },
  {
    title: '金额（元）',
    width: 112,
    minWidth: 112,
    colKey: 'amountPair'
  },
  {
    title: '截止/创建',
    width: 165,
    minWidth: 165,
    colKey: 'timePair'
  },
  {
    title: '交易状态',
    width: 92,
    minWidth: 92,
    colKey: 'transactionStatus'
  },
  {
    title: '操作',
    align: 'left',
    width: 115,
    minWidth: 115,
    colKey: 'op'
  }
]
