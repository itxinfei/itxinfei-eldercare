export interface PurchaseListResult {
  isEdit: Boolean
  name: String
  isNameEmpty: Boolean
  canUpdate: Boolean
  id?: String | null
  subId?: String | null
  maxSectionIndexOnShelf: any
  sections: Array<PurchaseInfo>
}
export interface PurchaseInfo {
  isEdit: Boolean
  name: String
  id?: String | null
  subId?: String | null
  maxSectionIndexOnShelf?: any
  canUpdate: Boolean
  isNameEmpty: Boolean
  type?: Number | null
  index?: Number | null
}
