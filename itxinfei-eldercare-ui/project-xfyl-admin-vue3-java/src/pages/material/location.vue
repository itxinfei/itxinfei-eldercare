<!-- 物资与仓库 · 库位（FR-3.19.02 / 14.5.88，表 location_suggested，编码规则待 Q-169） -->
<template>
  <div class="ops-scope min-h bg-wt material-location">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">库位</div>
        <div class="ops-page-desc">库位挂在仓库下；库存按「物资 + 库位」记账（建议值待 Q-169）</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增库位</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="编码">
          <t-input v-model="query.locationCode" placeholder="如 A-01-02" clearable class="wt-180" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="仓库">
          <t-select v-model="query.warehouseId" placeholder="全部" clearable filterable class="wt-180">
            <t-option v-for="item in warehouseOptions" :key="item.id" :label="item.warehouseName" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-140">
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
      <template #warehouseId="{ row }">{{ row.warehouseName || '--' }}</template>
      <template #status="{ row }">
        <t-tag :theme="row.status === 1 ? 'success' : 'default'" variant="light">
          {{ row.status === 1 ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #createTime="{ row }">
        <span class="ops-num">{{ row.createTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无库位</div>
          <div class="ops-empty-desc">先建仓库，再在仓库下建库位</div>
        </div>
      </template>
    </t-table>

    <!-- 新增 / 编辑抽屉 -->
    <t-drawer :visible="drawerVisible" :header="false" :footer="false" size="460px" placement="right" @close="drawerVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑库位' : '新增库位' }}</div>
        <div class="drawer-sub">编码唯一；所属仓库需处于启用状态</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="编码" name="locationCode">
          <t-input v-model="form.locationCode" placeholder="如 A-01-02" class="wt-300" />
        </t-form-item>
        <t-form-item label="所属仓库" name="warehouseId">
          <t-select v-model="form.warehouseId" placeholder="请选择仓库" filterable class="wt-300">
            <t-option v-for="item in warehouseOptions" :key="item.id" :label="item.warehouseName" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="form.status">
            <t-radio :value="1">启用</t-radio>
            <t-radio :value="0">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-300" />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除库位【${deleteName}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addLocation,
  editLocation,
  getLocationPage,
  getWarehouseEnabledList,
  removeLocation
} from '@/api/stock'

const STATUS_OPTIONS = [
  { value: 1, label: '启用' },
  { value: 0, label: '停用' }
]

const COLUMNS = [
  { colKey: 'locationCode', title: '库位编码', width: 180 },
  { colKey: 'warehouseId', title: '所属仓库', width: 220 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const warehouseOptions = ref<any[]>([])

const query = reactive<Record<string, any>>({ locationCode: '', warehouseId: undefined, status: undefined })
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const drawerVisible = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  locationCode: '',
  warehouseId: undefined,
  status: 1,
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  locationCode: [{ required: true, message: '请输入库位编码', trigger: 'change' }],
  warehouseId: [{ required: true, message: '请选择所属仓库', trigger: 'change' }]
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getLocationPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      locationCode: query.locationCode || undefined,
      warehouseId: query.warehouseId || undefined,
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
  query.locationCode = ''
  query.warehouseId = undefined
  query.status = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.locationCode = ''
  form.warehouseId = undefined
  form.status = 1
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = (row: any) => {
  resetForm()
  form.id = row.id
  form.locationCode = row.locationCode
  form.warehouseId = row.warehouseId
  form.status = row.status
  form.remark = row.remark || ''
  drawerVisible.value = true
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) return
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      locationCode: form.locationCode,
      warehouseId: form.warehouseId,
      status: form.status,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await editLocation(payload)
      MessagePlugin.success('已保存')
    } else {
      await addLocation(payload)
      MessagePlugin.success('已新增')
    }
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.locationCode
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) return
  try {
    await removeLocation([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(async () => {
  try {
    const res: any = await getWarehouseEnabledList()
    warehouseOptions.value = res?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取仓库列表失败')
  }
  loadList()
})
</script>

<style lang="less" scoped></style>
