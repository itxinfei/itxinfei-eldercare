<!-- 物资与仓库 · 出库单（FR-3.19.02 / 14.5.88；申请 → 审批 → 库存扣减，口径待 Q-168） -->
<template>
  <div class="ops-scope min-h bg-wt material-outbound">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">出库单</div>
        <div class="ops-page-desc">领用申请 → 审批通过后按仓库 + 库位扣减实时库存</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增出库</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="单号">
          <t-input v-model="query.outboundNo" placeholder="出库单号" clearable class="wt-180" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-160">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </div>

    <!-- 表格 -->
    <t-table :data="list" :columns="COLUMNS" :loading="loading" row-key="id" size="small" :pagination="pagination" @page-change="handlePageChange">
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ STATUS_LABEL[row.status] ?? '--' }}
        </t-tag>
      </template>
      <template #warehouseId="{ row }">{{ row.warehouseName }} / {{ row.locationCode }}</template>
      <template #usagePurpose="{ row }">{{ row.usagePurpose || '--' }}</template>
      <template #createTime="{ row }">
        <span class="ops-num">{{ row.createTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link v-if="row.status === 0" theme="success" @click="openApprove(row, true)">审批通过</t-link>
          <t-link v-if="row.status === 0" theme="danger" @click="openApprove(row, false)">驳回</t-link>
          <t-link v-if="row.status !== 1" theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无出库单</div>
          <div class="ops-empty-desc">点击右上角「新增出库」登记领用</div>
        </div>
      </template>
    </t-table>

    <!-- 新增抽屉 -->
    <t-drawer :visible="addVisible" :header="false" :footer="false" size="640px" placement="right" @close="addVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">新增出库</div>
        <div class="drawer-sub">保存后为「待审批」；审批通过才扣减库存</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="出库仓库" name="warehouseId">
          <t-select v-model="form.warehouseId" placeholder="请选择仓库" filterable class="wt-320" @change="form.locationId = undefined">
            <t-option v-for="item in warehouseOptions" :key="item.id" :label="item.warehouseName" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="出库库位" name="locationId">
          <t-select v-model="form.locationId" placeholder="请先选择仓库，再选择库位" filterable class="wt-320">
            <t-option v-for="item in filteredLocations" :key="item.id" :label="`${item.locationCode}（${item.warehouseName}）`" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="领用部门" name="department">
          <t-input v-model="form.department" placeholder="如：护理部" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="领用人" name="recipient">
          <t-input v-model="form.recipient" placeholder="领用人姓名" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="用途" name="usagePurpose">
          <t-input v-model="form.usagePurpose" placeholder="必填，如：楼层日常补充" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 3 }" placeholder="选填" class="wt-320" />
        </t-form-item>

        <div class="sub-title">出库明细</div>
        <div v-for="(item, idx) in form.items" :key="idx" class="item-row">
          <t-select
            v-model="item.materialId"
            placeholder="物资"
            filterable
            class="wt-240"
            @change="(val: any) => onMaterialChange(item, val)"
          >
            <t-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
          </t-select>
          <span class="stock-hint">可用 {{ stockHint(item.materialId) }}</span>
          <t-input-number v-model="item.quantity" :min="1" theme="normal" class="wt-110" placeholder="数量" />
          <t-link theme="danger" @click="removeItem(idx)">移除</t-link>
        </div>
        <t-button theme="default" variant="dashed" class="wt-160" @click="addItem">+ 添加明细</t-button>

        <div class="drawer-footer">
          <t-button theme="default" @click="addVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存（待审批）</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 详情抽屉 -->
    <t-drawer :visible="detailVisible" :header="false" :footer="false" size="640px" placement="right" @close="detailVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">出库单详情 · {{ detail.outboundNo }}</div>
        <div class="drawer-sub">
          {{ detail.warehouseName }} / {{ detail.locationCode }} · {{ detail.department }} · 领用人：{{ detail.recipient }}
        </div>
      </div>
      <div class="meta-grid">
        <div class="meta-item">
          <span class="meta-label">状态</span>
          <t-tag :theme="STATUS_THEME[detail.status] || 'default'" variant="light">{{ STATUS_LABEL[detail.status] ?? '--' }}</t-tag>
        </div>
        <div class="meta-item">
          <span class="meta-label">用途</span>
          <span>{{ detail.usagePurpose || '--' }}</span>
        </div>
        <div class="meta-item">
          <span class="meta-label">审批人</span>
          <span>{{ detail.approver || '--' }}</span>
        </div>
        <div class="meta-item">
          <span class="meta-label">审批时间</span>
          <span class="ops-num">{{ detail.approveTime || '--' }}</span>
        </div>
        <div class="meta-item wide">
          <span class="meta-label">驳回原因</span>
          <span>{{ detail.rejectReason || '--' }}</span>
        </div>
      </div>
      <t-table :data="detail.items || []" :columns="ITEM_COLUMNS" row-key="id" size="small" />
      <div v-if="detail.status === 0" class="drawer-footer">
        <t-button theme="default" @click="openApprove(detail, true)">审批通过</t-button>
        <t-button theme="danger" variant="outline" @click="openApprove(detail, false)">驳回</t-button>
      </div>
    </t-drawer>

    <!-- 审批弹窗 -->
    <t-dialog v-model:visible="approveVisible" header="出库审批" :confirm-btn="{ content: approveForm.pass ? '确认通过' : '确认驳回', theme: approveForm.pass ? 'primary' : 'danger' }" @confirm="submitApprove">
      <t-form :data="approveForm" :label-width="80">
        <t-form-item label="审批结果">
          <t-tag :theme="approveForm.pass ? 'success' : 'danger'" variant="light">
            {{ approveForm.pass ? '通过（扣减库存）' : '驳回（不扣减）' }}
          </t-tag>
        </t-form-item>
        <t-form-item v-if="!approveForm.pass" label="驳回原因" required>
          <t-textarea v-model="approveForm.rejectReason" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="驳回时必填" class="wt-300" />
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除出库单【${deleteName}】吗？已出库的单据不允许删除。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addOutbound,
  getLocationEnabledList,
  getOutboundInfo,
  getOutboundPage,
  getWarehouseEnabledList,
  removeOutbound,
  approveOutbound,
  getStockPage
} from '@/api/stock'
import { getMaterialEnabledList } from '@/api/material'

const STATUS_OPTIONS = [
  { value: 0, label: '待审批' },
  { value: 1, label: '已出库' },
  { value: 2, label: '已驳回' }
]
const STATUS_LABEL: Record<number, string> = { 0: '待审批', 1: '已出库', 2: '已驳回' }
const STATUS_THEME: Record<number, string> = { 0: 'warning', 1: 'success', 2: 'danger' }

const COLUMNS = [
  { colKey: 'outboundNo', title: '出库单号', width: 190 },
  { colKey: 'warehouseId', title: '仓库 / 库位', width: 200 },
  { colKey: 'department', title: '领用部门', width: 140 },
  { colKey: 'recipient', title: '领用人', width: 100 },
  { colKey: 'status', title: '状态', width: 100 },
  { colKey: 'usagePurpose', title: '用途', width: 180, ellipsis: true },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 220, fixed: 'right' }
]
const ITEM_COLUMNS = [
  { colKey: 'materialCode', title: '物资编码', width: 120 },
  { colKey: 'materialName', title: '物资名称', width: 200 },
  { colKey: 'quantity', title: '数量', width: 90 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const warehouseOptions = ref<any[]>([])
const locationOptions = ref<any[]>([])
const materialOptions = ref<any[]>([])
const stockMap = ref<Record<string, number>>({})

const query = reactive<Record<string, any>>({ outboundNo: '', status: undefined })
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const addVisible = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  warehouseId: undefined,
  locationId: undefined,
  department: '',
  recipient: '',
  usagePurpose: '',
  remark: '',
  items: [] as Array<Record<string, any>>
})

const detailVisible = ref(false)
const detail = reactive<Record<string, any>>({ items: [] })

const approveVisible = ref(false)
const approveForm = reactive<{ id: number | string | null; pass: boolean; rejectReason: string }>({
  id: null,
  pass: true,
  rejectReason: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  warehouseId: [{ required: true, message: '请选择出库仓库', trigger: 'change' }],
  locationId: [{ required: true, message: '请选择出库库位', trigger: 'change' }],
  usagePurpose: [{ required: true, message: '请填写用途', trigger: 'blur' }]
}

const filteredLocations = computed(() =>
  locationOptions.value.filter((i: any) => !form.warehouseId || String(i.warehouseId) === String(form.warehouseId))
)

const stockHint = (materialId: any) => {
  if (!materialId) return ''
  const hit = stockMap.value[`${materialId}_${form.locationId}`]
  return hit == null ? '' : `${hit}`
}

const onMaterialChange = (_item: Record<string, any>, _val: any) => {
  // 占位：保留扩展点（如自动带出可用库存等）
}

const addItem = () => {
  form.items.push({ materialId: undefined, quantity: 1 })
}
const removeItem = (idx: number | string) => {
  form.items.splice(idx, 1)
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getOutboundPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      outboundNo: query.outboundNo || undefined,
      status: query.status
    })
    const data = res?.data || {}
    list.value = data?.records || []
    pagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pagination.pageNum = 1
  loadList()
}
const handleReset = () => {
  query.outboundNo = ''
  query.status = undefined
  handleSearch()
}
const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.warehouseId = undefined
  form.locationId = undefined
  form.department = ''
  form.recipient = ''
  form.usagePurpose = ''
  form.remark = ''
  form.items = []
  addItem()
}

const handleAdd = () => {
  resetForm()
  addVisible.value = true
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) return
  if (!form.items.length) {
    MessagePlugin.error('请至少添加一条出库明细')
    return
  }
  for (const item of form.items) {
    if (!item.materialId) {
      MessagePlugin.error('请选择明细物资')
      return
    }
  }
  saving.value = true
  try {
    await addOutbound({
      warehouseId: form.warehouseId,
      locationId: form.locationId,
      department: form.department || undefined,
      recipient: form.recipient || undefined,
      usagePurpose: form.usagePurpose,
      remark: form.remark || undefined,
      items: form.items.map((i: any) => ({
        materialId: i.materialId,
        quantity: i.quantity
      }))
    })
    MessagePlugin.success('已保存 · 待审批')
    addVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleDetail = async (row: any) => {
  detailVisible.value = true
  try {
    const res: any = await getOutboundInfo(row.id)
    Object.assign(detail, res?.data || {}, { items: res?.data?.items || [] })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
  }
}

const openApprove = (row: any, pass: boolean) => {
  approveForm.id = row.id
  approveForm.pass = pass
  approveForm.rejectReason = ''
  approveVisible.value = true
}

const submitApprove = async () => {
  if (!approveForm.pass && !approveForm.rejectReason.trim()) {
    MessagePlugin.error('驳回请填写原因')
    return
  }
  try {
    await approveOutbound(approveForm.id ?? '', {
      pass: approveForm.pass,
      rejectReason: approveForm.pass ? undefined : approveForm.rejectReason
    })
    MessagePlugin.success(approveForm.pass ? '审批通过 · 库存已扣减' : '已驳回')
    approveVisible.value = false
    detailVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '审批失败')
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.outboundNo
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) return
  try {
    await removeOutbound([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(async () => {
  try {
    const [w, l, m] = await Promise.all([
      getWarehouseEnabledList(),
      getLocationEnabledList(),
      getMaterialEnabledList()
    ])
    warehouseOptions.value = w?.data || []
    locationOptions.value = l?.data || []
    materialOptions.value = m?.data || []
    // 预载库存用于提示（不影响提交，审批时后端强校验）
    const stockRes: any = await getStockPage({ pageNum: 1, pageSize: 2000 })
    const map: Record<string, number> = {}
    ;(stockRes?.data?.records || []).forEach((row: any) => {
      map[`${row.materialId}_${row.locationId}`] = Number(row.quantity || 0)
    })
    stockMap.value = map
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取基础数据失败')
  }
  loadList()
})
</script>

<style lang="less" scoped>
.sub-title {
  font-weight: 600;
  margin: 8px 0;
}
.item-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;

  .stock-hint {
    color: var(--color-font2);
    font-size: 12px;
  }
}
.meta-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px 16px;
  margin-bottom: 12px;

  .meta-item {
    display: flex;
    align-items: center;
    gap: 8px;

    &.wide {
      grid-column: span 2;
    }
    .meta-label {
      color: var(--color-font2);
    }
  }
}
</style>
