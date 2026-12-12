<!-- 餐饮套餐管理页 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <!-- 搜索区域 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="套餐名称">
          <t-input v-model="pagination.packageName" placeholder="请输入套餐名称" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
            <t-button theme="primary" variant="outline" @click="handleAdd">新增套餐</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </div>
    <!-- 表格 -->
    <t-table
      :data="listData"
      :columns="columns"
      :loading="dataLoading"
      row-key="id"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #status="{ row }">
        <t-tag :theme="row.status === 1 ? 'success' : 'default'" variant="light">
          {{ row.status === 1 ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #op="{ row }">
        <t-space>
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
    </t-table>
    <!-- 新增/编辑弹窗 -->
    <t-dialog v-model:visible="dialogVisible" :header="dialogTitle" :footer="false" width="560px" :on-close="handleClose">
      <t-form ref="formRef" :data="formData" :rules="rules" :label-width="90" @submit="onSubmit">
        <t-form-item label="套餐名称" name="packageName">
          <t-input v-model="formData.packageName" placeholder="请输入套餐名称" :maxlength="100" show-limit-number />
        </t-form-item>
        <t-form-item label="套餐售价(元)" name="price">
          <t-input-number v-model="formData.price" :min="0" :step="0.5" theme="column" placeholder="请输入售价" />
        </t-form-item>
        <t-form-item label="包含菜品" name="dishIds">
          <t-select
            v-model="formData.dishIds"
            placeholder="请选择包含菜品（可多选）"
            multiple
            filterable
            :options="dishOptions"
            class="wt-300"
          ></t-select>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="formData.status">
            <t-radio :value="1">启用</t-radio>
            <t-radio :value="0">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
            <t-button theme="default" @click="handleClose">取消</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </t-dialog>
    <!-- 删除确认弹窗 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除套餐【${deleteTitle}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    ></t-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getMealPackagePage,
  mealPackageInsert,
  mealPackageUpdate,
  mealPackageDelete,
  mealPackageDetail,
  getDishAllList
} from '@/api/dining'

// ------定义变量------
const listData = ref<any[]>([])
const dishList = ref<any[]>([])
const dataLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteTitle = ref('')
const dialogTitle = ref('新增套餐')
const formRef = ref<any>(null)
const pagination = ref<Object | any>({
  pageNum: 1,
  pageSize: 10,
  total: 0,
  packageName: ''
})
const formData = ref<Object | any>({
  id: undefined,
  packageName: '',
  price: 0,
  dishIds: [],
  status: 1
})
const rules = {
  packageName: [{ required: true, message: '请输入套餐名称', trigger: 'blur' }],
  price: [{ required: true, message: '请输入售价', trigger: 'blur' }]
}
const columns = [
  { colKey: 'id', title: 'ID', width: 80 },
  { colKey: 'packageName', title: '套餐名称', ellipsis: true },
  { colKey: 'price', title: '售价(元)', width: 110 },
  { colKey: 'dishIds', title: '包含菜品ID', ellipsis: true, width: 200 },
  { colKey: 'status', title: '状态', width: 90, slot: 'status' },
  { colKey: 'createTime', title: '创建时间', width: 180 },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]
// 菜品下拉选项
const dishOptions = computed(() => {
  return dishList.value.map((item: any) => ({
    label: `${item.dishName}（${item.price}元）`,
    value: String(item.id)
  }))
})

// ------定义方法------
const loadDishList = async () => {
  const res: any = await getDishAllList()
  dishList.value = res?.data || []
}

const loadList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getMealPackagePage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      packageName: pagination.value.packageName
    })
    const data = res?.data || {}
    listData.value = data?.records || []
    pagination.value.total = data?.total || 0
  } finally {
    dataLoading.value = false
  }
}

const handleSearch = () => {
  pagination.value.pageNum = 1
  loadList()
}

const handleReset = () => {
  pagination.value.packageName = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.value.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.value.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleAdd = () => {
  dialogTitle.value = '新增套餐'
  formData.value = { id: undefined, packageName: '', price: 0, dishIds: [], status: 1 }
  dialogVisible.value = true
}

const handleEdit = async (row: any) => {
  dialogTitle.value = '编辑套餐'
  const res: any = await mealPackageDetail(row.id)
  const detail = res?.data || { ...row }
  // dishIds 逗号分隔字符串转数组
  formData.value = {
    ...detail,
    dishIds: detail.dishIds ? String(detail.dishIds).split(',').filter(Boolean) : []
  }
  dialogVisible.value = true
}

const handleClose = () => {
  dialogVisible.value = false
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const params = {
      ...formData.value,
      dishIds: Array.isArray(formData.value.dishIds) ? formData.value.dishIds.join(',') : formData.value.dishIds
    }
    if (formData.value.id) {
      await mealPackageUpdate(formData.value.id, params)
    } else {
      await mealPackageInsert(params)
    }
    MessagePlugin.success('保存成功')
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteTitle.value = row.packageName
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  await mealPackageDelete(deleteId.value)
  MessagePlugin.success('删除成功')
  deleteVisible.value = false
  loadList()
}

onMounted(() => {
  loadList()
  loadDishList()
})
</script>

<style scoped lang="less">
.search-box {
  padding: 16px 16px 0;
}

.wt-300 {
  width: 300px;
}
</style>
