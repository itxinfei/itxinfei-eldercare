<!-- 物资与仓库 · 物资档案（FR-3.19.01 / 14.5.87，表 material_suggested，口径待业务确认；安全库存预警阈值见 Q-171） -->
<template>
  <div class="ops-scope min-h bg-wt material-index">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">物资档案</div>
        <div class="ops-page-desc">
          编码唯一；编辑走乐观锁（version），他人先保存后需刷新再改
        </div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增物资</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="编码">
          <t-input
            v-model="query.materialCode"
            placeholder="物资编码"
            clearable
            class="wt-160"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="名称">
          <t-input
            v-model="query.materialName"
            placeholder="物资名称"
            clearable
            class="wt-160"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="分类">
          <t-select v-model="query.categoryId" placeholder="全部" clearable filterable class="wt-160">
            <t-option
              v-for="item in categoryOptions"
              :key="item.id"
              :label="item.categoryName"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option
              v-for="item in STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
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
    <t-table
      :data="list"
      :columns="COLUMNS"
      :loading="loading"
      row-key="id"
      size="small"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #categoryId="{ row }">{{ categoryName(row.categoryId) }}</template>
      <template #supplierId="{ row }">{{ supplierName(row.supplierId) }}</template>
      <template #unitPrice="{ row }">
        <span class="ops-num">{{ row.unitPrice ?? '--' }}</span>
      </template>
      <template #status="{ row }">
        <t-tag :theme="row.status === 1 ? 'success' : 'default'" variant="light">
          {{ row.status === 1 ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #version="{ row }">
        <span class="ops-num">v{{ row.version ?? 1 }}</span>
      </template>
      <template #updateTime="{ row }">
        <span class="ops-num">{{ row.updateTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无物资</div>
          <div class="ops-empty-desc">先维护物资分类与供应商，再新增物资档案</div>
        </div>
      </template>
    </t-table>

    <!-- 新增 / 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="520px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑物资' : '新增物资' }}</div>
        <div class="drawer-sub">
          编码不可与已有物资重复；关联的分类 / 供应商需处于启用状态
        </div>
      </div>

      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="物资编码" name="materialCode">
          <t-input v-model="form.materialCode" placeholder="如 WZ-0001" class="wt-300" />
        </t-form-item>
        <t-form-item label="物资名称" name="materialName">
          <t-input v-model="form.materialName" placeholder="如 一次性医用口罩" class="wt-300" />
        </t-form-item>
        <t-form-item label="物资分类" name="categoryId">
          <t-select v-model="form.categoryId" placeholder="请选择分类" filterable class="wt-300">
            <t-option
              v-for="item in categoryOptions"
              :key="item.id"
              :label="item.categoryName"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="供应商" name="supplierId">
          <t-select v-model="form.supplierId" placeholder="请选择供应商" filterable class="wt-300">
            <t-option
              v-for="item in supplierOptions"
              :key="item.id"
              :label="item.supplierName"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="单位" name="unit">
          <t-input v-model="form.unit" placeholder="如 盒 / 个 / kg" class="wt-300" />
        </t-form-item>
        <t-form-item label="单价" name="unitPrice">
          <t-input-number
            v-model="form.unitPrice"
            :min="0"
            :decimalPlaces="2"
            theme="normal"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item label="安全库存" name="safetyStock">
          <t-input-number
            v-model="form.safetyStock"
            :min="0"
            theme="normal"
            class="wt-300"
          />
          <div class="field-help">低于该值在库存预警中提示（FR-3.19.03，阈值口径待业务确认）</div>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="form.status">
            <t-radio :value="1">启用</t-radio>
            <t-radio :value="0">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea
            v-model="form.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-300"
          />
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
      :body="`确定删除物资【${deleteName}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addMaterial,
  editMaterial,
  getMaterialCategoryList,
  getMaterialPage,
  getSupplierEnabledList,
  removeMaterial
} from '@/api/material'

const STATUS_OPTIONS = [
  { value: 1, label: '启用' },
  { value: 0, label: '停用' }
]

const COLUMNS = [
  { colKey: 'materialCode', title: '物资编码', width: 120 },
  { colKey: 'materialName', title: '物资名称', width: 180 },
  { colKey: 'categoryId', title: '分类', width: 140 },
  { colKey: 'supplierId', title: '供应商', width: 180 },
  { colKey: 'unit', title: '单位', width: 70 },
  { colKey: 'unitPrice', title: '单价', width: 90 },
  { colKey: 'safetyStock', title: '安全库存', width: 90 },
  { colKey: 'status', title: '状态', width: 80 },
  { colKey: 'version', title: '版本', width: 70 },
  { colKey: 'updateTime', title: '更新时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const categoryOptions = ref<any[]>([])
const supplierOptions = ref<any[]>([])

const query = reactive<Record<string, any>>({
  materialCode: '',
  materialName: '',
  categoryId: undefined,
  status: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const drawerVisible = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  materialCode: '',
  materialName: '',
  categoryId: undefined,
  supplierId: undefined,
  unit: '',
  unitPrice: undefined,
  safetyStock: 0,
  status: 1,
  version: undefined,
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  materialCode: [{ required: true, message: '请输入物资编码', trigger: 'change' }],
  materialName: [{ required: true, message: '请输入物资名称', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择物资分类', trigger: 'change' }],
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }]
}

const categoryName = (id: number | string) => {
  const hit = categoryOptions.value.find((i: any) => String(i.id) === String(id))
  return hit?.categoryName || '--'
}

const supplierName = (id: number | string) => {
  const hit = supplierOptions.value.find((i: any) => String(i.id) === String(id))
  return hit?.supplierName || '--'
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getMaterialPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      materialCode: query.materialCode || undefined,
      materialName: query.materialName || undefined,
      categoryId: query.categoryId || undefined,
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
  query.materialCode = ''
  query.materialName = ''
  query.categoryId = undefined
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
  form.materialCode = ''
  form.materialName = ''
  form.categoryId = undefined
  form.supplierId = undefined
  form.unit = ''
  form.unitPrice = undefined
  form.safetyStock = 0
  form.status = 1
  form.version = undefined
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = (row: any) => {
  resetForm()
  form.id = row.id
  form.materialCode = row.materialCode
  form.materialName = row.materialName
  form.categoryId = row.categoryId
  form.supplierId = row.supplierId
  form.unit = row.unit || ''
  form.unitPrice = row.unitPrice
  form.safetyStock = row.safetyStock ?? 0
  form.status = row.status
  form.version = row.version
  form.remark = row.remark || ''
  drawerVisible.value = true
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      materialCode: form.materialCode,
      materialName: form.materialName,
      categoryId: form.categoryId,
      supplierId: form.supplierId,
      unit: form.unit || undefined,
      unitPrice: form.unitPrice,
      safetyStock: form.safetyStock ?? 0,
      status: form.status,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      // 乐观锁：必须回传当前 version，冲突时后端报错提示刷新
      payload.version = form.version
      await editMaterial(payload)
      MessagePlugin.success('已保存')
    } else {
      await addMaterial(payload)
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
  deleteName.value = `${row.materialCode} ${row.materialName}`
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeMaterial([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(async () => {
  try {
    const [catRes, supRes] = await Promise.all([
      getMaterialCategoryList(),
      getSupplierEnabledList()
    ])
    categoryOptions.value = catRes?.data || []
    supplierOptions.value = supRes?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取基础数据失败')
  }
  loadList()
})
</script>

<style lang="less" scoped></style>
