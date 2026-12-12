<!-- 物资与仓库 · 入库单（FR-3.19.02 / 14.5.88；采购 → 质检 → 成本核算，口径待 Q-168） -->
<template>
  <div class="ops-scope min-h bg-wt material-inbound">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">入库单</div>
        <div class="ops-page-desc">采购入库登记 → 质检通过后库存增加并落成本快照</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增入库</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="单号">
          <t-input v-model="query.inboundNo" placeholder="入库单号" clearable class="wt-180" @enter="handleSearch" />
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
      <template #totalAmount="{ row }">
        <span class="ops-num">{{ row.totalAmount ?? '0.00' }}</span>
      </template>
      <template #createTime="{ row }">
        <span class="ops-num">{{ row.createTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link v-if="row.status === 0" theme="success" @click="handleQuality(row)">质检</t-link>
          <t-link v-if="row.status !== 1" theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无入库单</div>
          <div class="ops-empty-desc">点击右上角「新增入库」登记采购到货</div>
        </div>
      </template>
    </t-table>

    <!-- 新增抽屉 -->
    <t-drawer :visible="addVisible" :header="false" :footer="false" size="640px" placement="right" @close="addVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">新增入库</div>
        <div class="drawer-sub">保存后为「待质检」；质检通过才计入库存</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="入库仓库" name="warehouseId">
          <t-select v-model="form.warehouseId" placeholder="请选择仓库" filterable class="wt-320" @change="form.locationId = undefined">
            <t-option v-for="item in warehouseOptions" :key="item.id" :label="item.warehouseName" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="入库库位" name="locationId">
          <t-select v-model="form.locationId" placeholder="请先选择仓库，再选择库位" filterable class="wt-320">
            <t-option v-for="item in filteredLocations" :key="item.id" :label="`${item.locationCode}（${item.warehouseName}）`" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="供应商" name="supplierId">
          <t-select v-model="form.supplierId" placeholder="请选择供应商" clearable filterable class="wt-320">
            <t-option v-for="item in supplierOptions" :key="item.id" :label="item.supplierName" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 3 }" placeholder="选填" class="wt-320" />
        </t-form-item>

        <div class="sub-title">入库明细</div>
        <div v-for="(item, idx) in form.items" :key="idx" class="item-row">
          <t-select
            v-model="item.materialId"
            placeholder="物资"
            filterable
            class="wt-220"
            @change="(val: any) => onMaterialChange(item, val)"
          >
            <t-option v-for="m in materialOptions" :key="m.id" :label="`${m.materialCode} ${m.materialName}`" :value="m.id" />
          </t-select>
          <t-input-number v-model="item.quantity" :min="1" theme="normal" class="wt-110" placeholder="数量" />
          <t-input-number v-model="item.unitPrice" :min="0" :decimalPlaces="2" theme="normal" class="wt-130" placeholder="成本单价" />
          <span class="ops-num amount">¥{{ itemAmount(item) }}</span>
          <t-link theme="danger" @click="removeItem(idx)">移除</t-link>
        </div>
        <t-button theme="default" variant="dashed" class="wt-160" @click="addItem">+ 添加明细</t-button>

        <div class="drawer-footer">
          <t-button theme="default" @click="addVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存（待质检）</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 详情 / 质检抽屉 -->
    <t-drawer :visible="detailVisible" :header="false" :footer="false" size="640px" placement="right" @close="detailVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">入库单详情 · {{ detail.inboundNo }}</div>
        <div class="drawer-sub">
          {{ detail.warehouseName }} / {{ detail.locationCode }} · 供应商：{{ detail.supplierName || '--' }}
        </div>
      </div>
      <div class="meta-grid">
        <div class="meta-item">
          <span class="meta-label">状态</span>
          <t-tag :theme="STATUS_THEME[detail.status] || 'default'" variant="light">{{ STATUS_LABEL[detail.status] ?? '--' }}</t-tag>
        </div>
        <div class="meta-item">
          <span class="meta-label">成本合计</span>
          <span class="ops-num">¥{{ detail.totalAmount ?? '0.00' }}</span>
        </div>
        <div class="meta-item">
          <span class="meta-label">质检时间</span>
          <span class="ops-num">{{ detail.qualityTime || '--' }}</span>
        </div>
        <div class="meta-item">
          <span class="meta-label">质检备注</span>
          <span>{{ detail.qualityRemark || '--' }}</span>
        </div>
      </div>
      <t-table :data="detail.items || []" :columns="ITEM_COLUMNS" row-key="id" size="small">
        <template #amount="{ row }">
          <span class="ops-num">¥{{ row.amount }}</span>
        </template>
      </t-table>
      <div v-if="detail.status === 0" class="drawer-footer">
        <t-button theme="default" @click="openQuality(1)">质检通过</t-button>
        <t-button theme="danger" variant="outline" @click="openQuality(2)">质检驳回</t-button>
      </div>
    </t-drawer>

    <!-- 质检弹窗 -->
    <t-dialog v-model:visible="qualityVisible" header="入库质检" :confirm-btn="{ content: '确认', theme: 'primary' }" @confirm="submitQuality">
      <t-form :data="qualityForm" :label-width="80">
        <t-form-item label="质检结果">
          <t-tag :theme="qualityForm.qualityResult === 1 ? 'success' : 'danger'" variant="light">
            {{ qualityForm.qualityResult === 1 ? '通过（库存增加）' : '驳回（不入库存）' }}
          </t-tag>
        </t-form-item>
        <t-form-item label="备注" :required="qualityForm.qualityResult === 2">
          <t-textarea v-model="qualityForm.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="驳回时必填" class="wt-300" />
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除入库单【${deleteName}】吗？质检通过的单据不允许删除。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addInbound,
  getInboundInfo,
  getInboundPage,
  getLocationEnabledList,
  getWarehouseEnabledList,
  qualityCheckInbound,
  removeInbound
} from '@/api/stock'
import { getMaterialEnabledList, getSupplierEnabledList } from '@/api/material'

const STATUS_OPTIONS = [
  { value: 0, label: '待质检' },
  { value: 1, label: '质检通过' },
  { value: 2, label: '质检驳回' }
]
const STATUS_LABEL: Record<number, string> = { 0: '待质检', 1: '质检通过', 2: '质检驳回' }
const STATUS_THEME: Record<number, string> = { 0: 'warning', 1: 'success', 2: 'danger' }

const COLUMNS = [
  { colKey: 'inboundNo', title: '入库单号', width: 190 },
  { colKey: 'warehouseId', title: '仓库 / 库位', width: 200 },
  { colKey: 'supplierId', title: '供应商', width: 180 },
  { colKey: 'status', title: '状态', width: 100 },
  { colKey: 'totalAmount', title: '成本合计', width: 110 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 190, fixed: 'right' }
]
const ITEM_COLUMNS = [
  { colKey: 'materialCode', title: '物资编码', width: 120 },
  { colKey: 'materialName', title: '物资名称', width: 180 },
  { colKey: 'quantity', title: '数量', width: 90 },
  { colKey: 'unitPrice', title: '成本单价', width: 110 },
  { colKey: 'amount', title: '金额', width: 110 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const warehouseOptions = ref<any[]>([])
const locationOptions = ref<any[]>([])
const supplierOptions = ref<any[]>([])
const materialOptions = ref<any[]>([])

const query = reactive<Record<string, any>>({ inboundNo: '', status: undefined })
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const addVisible = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  warehouseId: undefined,
  locationId: undefined,
  supplierId: undefined,
  remark: '',
  items: [] as Array<Record<string, any>>
})

const detailVisible = ref(false)
const detail = reactive<Record<string, any>>({ items: [] })

const qualityVisible = ref(false)
const qualityForm = reactive<{ id: number | string | null; qualityResult: number; remark: string }>({
  id: null,
  qualityResult: 1,
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  warehouseId: [{ required: true, message: '请选择入库仓库', trigger: 'change' }],
  locationId: [{ required: true, message: '请选择入库库位', trigger: 'change' }]
}

// 仅展示当前所选仓库下的库位
const filteredLocations = computed(() =>
  locationOptions.value.filter((i: any) => !form.warehouseId || String(i.warehouseId) === String(form.warehouseId))
)

const itemAmount = (item: Record<string, any>) => {
  const qty = Number(item.quantity || 0)
  const price = Number(item.unitPrice || 0)
  return (qty * price).toFixed(2)
}

const onMaterialChange = (item: Record<string, any>, val: any) => {
  const hit = materialOptions.value.find((m: any) => m.id === val)
  if (hit && item.unitPrice == null) {
    item.unitPrice = hit.unitPrice ?? 0
  }
}

const addItem = () => {
  form.items.push({ materialId: undefined, quantity: 1, unitPrice: undefined })
}
const removeItem = (idx: number | string) => {
  form.items.splice(idx, 1)
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getInboundPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      inboundNo: query.inboundNo || undefined,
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
  query.inboundNo = ''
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
  form.supplierId = undefined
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
    MessagePlugin.error('请至少添加一条入库明细')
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
    await addInbound({
      warehouseId: form.warehouseId,
      locationId: form.locationId,
      supplierId: form.supplierId || undefined,
      remark: form.remark || undefined,
      items: form.items.map((i: any) => ({
        materialId: i.materialId,
        quantity: i.quantity,
        unitPrice: i.unitPrice ?? 0
      }))
    })
    MessagePlugin.success('已保存 · 待质检')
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
    const res: any = await getInboundInfo(row.id)
    Object.assign(detail, res?.data || {}, { items: res?.data?.items || [] })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
  }
}

const handleQuality = async (row: any) => {
  // 先加载详情，再默认打开「质检通过」确认框
  detailVisible.value = true
  try {
    const res: any = await getInboundInfo(row.id)
    Object.assign(detail, res?.data || {}, { items: res?.data?.items || [] })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
    return
  }
  openQuality(1)
}

const openQuality = (result: number) => {
  qualityForm.id = detail.id
  qualityForm.qualityResult = result
  qualityForm.remark = ''
  qualityVisible.value = true
}

const submitQuality = async () => {
  if (qualityForm.qualityResult === 2 && !qualityForm.remark.trim()) {
    MessagePlugin.error('质检驳回请填写原因')
    return
  }
  try {
    await qualityCheckInbound(qualityForm.id!, {
      qualityResult: qualityForm.qualityResult,
      remark: qualityForm.remark || undefined
    })
    MessagePlugin.success(qualityForm.qualityResult === 1 ? '质检通过 · 库存已增加' : '已驳回')
    qualityVisible.value = false
    detailVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '质检失败')
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.inboundNo
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) return
  try {
    await removeInbound([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(async () => {
  try {
    const [w, l, s, m] = await Promise.all([
      getWarehouseEnabledList(),
      getLocationEnabledList(),
      getSupplierEnabledList(),
      getMaterialEnabledList()
    ])
    warehouseOptions.value = w?.data || []
    // 详情/表单共用全量启用库位，表单内再按仓库过滤
    locationOptions.value = l?.data || []
    supplierOptions.value = s?.data || []
    materialOptions.value = m?.data || []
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

  .amount {
    min-width: 90px;
    text-align: right;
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

    .meta-label {
      color: var(--color-font2);
    }
  }
}
</style>
