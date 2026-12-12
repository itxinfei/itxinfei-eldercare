<!-- 菜品管理页 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <!-- 搜索区域 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="菜品名称">
          <t-input v-model="pagination.dishName" placeholder="请输入菜品名称" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="分类">
          <t-select v-model="pagination.category" placeholder="请选择分类" clearable class="wt-140">
            <t-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
            <t-button theme="primary" variant="outline" @click="handleAdd">新增菜品</t-button>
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
    <t-dialog v-model:visible="dialogVisible" :header="dialogTitle" :footer="false" width="480px" :on-close="handleClose">
      <t-form ref="formRef" :data="formData" :rules="rules" :label-width="90" @submit="onSubmit">
        <t-form-item label="菜品名称" name="dishName">
          <t-input v-model="formData.dishName" placeholder="请输入菜品名称" :maxlength="100" show-limit-number />
        </t-form-item>
        <t-form-item label="分类" name="category">
          <t-select v-model="formData.category" placeholder="请选择分类" class="wt-200">
            <t-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="单价(元)" name="price">
          <t-input-number v-model="formData.price" :min="0" :step="0.5" theme="column" placeholder="请输入单价" />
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
      :body="`确定删除菜品【${deleteTitle}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    ></t-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getDishPage, dishInsert, dishUpdate, dishDelete, dishDetail } from '@/api/dining'

// ------定义变量------
const listData = ref<any[]>([])
const dataLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteTitle = ref('')
const dialogTitle = ref('新增菜品')
const formRef = ref<any>(null)
const pagination = ref<Object | any>({
  pageNum: 1,
  pageSize: 10,
  total: 0,
  dishName: '',
  category: ''
})
const formData = ref<Object | any>({
  id: undefined,
  dishName: '',
  category: '',
  price: 0,
  status: 1
})
const categoryOptions = [
  { label: '早餐', value: '早' },
  { label: '午餐', value: '午' },
  { label: '晚餐', value: '晚' },
  { label: '加餐', value: '加餐' }
]
const rules = {
  dishName: [{ required: true, message: '请输入菜品名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
  price: [{ required: true, message: '请输入单价', trigger: 'blur' }]
}
const columns = [
  { colKey: 'id', title: 'ID', width: 80 },
  { colKey: 'dishName', title: '菜品名称', ellipsis: true },
  { colKey: 'category', title: '分类', width: 100 },
  { colKey: 'price', title: '单价(元)', width: 100 },
  { colKey: 'status', title: '状态', width: 90, slot: 'status' },
  { colKey: 'createTime', title: '创建时间', width: 180 },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]

// ------定义方法------
const loadList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getDishPage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      dishName: pagination.value.dishName,
      category: pagination.value.category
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
  pagination.value.dishName = ''
  pagination.value.category = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.value.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.value.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleAdd = () => {
  dialogTitle.value = '新增菜品'
  formData.value = { id: undefined, dishName: '', category: '', price: 0, status: 1 }
  dialogVisible.value = true
}

const handleEdit = async (row: any) => {
  dialogTitle.value = '编辑菜品'
  const res: any = await dishDetail(row.id)
  formData.value = res?.data || { ...row }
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
    if (formData.value.id) {
      await dishUpdate(formData.value.id, formData.value)
    } else {
      await dishInsert(formData.value)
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
  deleteTitle.value = row.dishName
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  await dishDelete(deleteId.value)
  MessagePlugin.success('删除成功')
  deleteVisible.value = false
  loadList()
}

onMounted(() => {
  loadList()
})
</script>

<style scoped lang="less">
.search-box {
  padding: 16px 16px 0;
}

.wt-140 {
  width: 140px;
}

.wt-200 {
  width: 200px;
}
</style>
