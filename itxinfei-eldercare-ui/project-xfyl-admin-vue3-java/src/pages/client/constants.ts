// 列宽按内容区预算（≈990px @1280 视口）：80+140+140+100+120+210+160=950
export const COLUMNS = [
  {
    title: '序号',
    align: 'left',
    width: 80,
    minWidth: 80,
    colKey: 'rowIndex'
  },
  {
    title: '客户昵称',
    width: 140,
    minWidth: 140,
    colKey: 'name'
  },
  {
    title: '客户手机号',
    width: 140,
    minWidth: 140,
    colKey: 'phone'
  },
  {
    title: '是否签约',
    width: 100,
    minWidth: 100,
    colKey: 'isSign'
  },
  {
    title: '下单次数(次)',
    width: 120,
    minWidth: 120,
    colKey: 'orderCount'
  },
  {
    title: '绑定老人姓名',
    width: 210,
    minWidth: 210,
    ellipsis: true,
    colKey: 'elderNames'
  },
  {
    title: '首次登录时间',
    width: 160,
    minWidth: 160,
    colKey: 'createTime'
  }
]
