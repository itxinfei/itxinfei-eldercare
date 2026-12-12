export const COLUMNS = [
  // 列宽预算：内容区在 1280 视口下约 993px，下列合计 989px，留余量给 t-table 均分；
  // 从属字段（床位号 / 充值方式 / 创建时间）并入双行主副信息，不压缩为横向滚动
  {
    title: '序号',
    align: 'left',
    width: 64,
    minWidth: 64,
    colKey: 'rowIndex'
  },
  {
    title: '预缴款编号',
    width: 165,
    minWidth: 165,
    colKey: 'prepaidRechargeNo'
  },
  {
    title: '老人信息',
    width: 160,
    minWidth: 160,
    colKey: 'elderInfo'
  },
  {
    title: '金额/方式',
    width: 150,
    minWidth: 150,
    colKey: 'amountMethod'
  },
  {
    title: '充值凭证',
    width: 100,
    minWidth: 100,
    colKey: 'rechargeVoucher'
  },
  {
    title: '充值备注',
    width: 160,
    minWidth: 160,
    ellipsis: true,
    colKey: 'remark'
  },
  {
    title: '创建人/时间',
    width: 190,
    minWidth: 190,
    colKey: 'creatorTime'
  }
]
