export const COLUMNS = [
  // 列宽预算：内容区在 1280 视口下约 993px，下列合计 754px，留余量给 t-table 均分
  {
    title: '序号',
    align: 'left',
    width: 64,
    minWidth: 64,
    colKey: 'rowIndex'
  },
  {
    title: '老人姓名',
    width: 160,
    minWidth: 160,
    colKey: 'elderVo.name'
  },
  {
    title: '床位号',
    width: 120,
    minWidth: 120,
    colKey: 'bedVo.bedNumber'
  },
  {
    title: '欠款金额（元）',
    width: 150,
    minWidth: 150,
    colKey: 'total'
  },
  {
    title: '支付截止时间',
    width: 190,
    minWidth: 190,
    colKey: 'paymentDeadline'
  },
  {
    align: 'left',
    width: 70,
    minWidth: 70,
    colKey: 'op',
    title: '操作'
  }
]
export const COLUMNS2 = [
  {
    title: '序号',
    align: 'left',
    width: 80,
    minWidth: 80,
    colKey: 'rowIndex'
  },
  {
    title: '账单编号',
    minWidth: 200,
    colKey: 'billNo'
  },
  {
    title: '账单月份',
    width: 150,
    colKey: 'billMonth'
  },
  {
    title: '支付截止时间',
    width: 180,
    colKey: 'paymentDeadline'
  },
  {
    title: '应付金额（元）',
    width: 135,
    colKey: 'payableAmount'
  }
]
