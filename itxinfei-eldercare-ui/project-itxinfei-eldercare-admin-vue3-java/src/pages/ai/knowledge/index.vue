<!-- 知识库管理页 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <!-- 搜索区域 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="知识标题">
          <t-input v-model="pagination.title" placeholder="请输入标题" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="分类">
          <t-select v-model="pagination.category" placeholder="请选择分类" clearable class="wt-160">
            <t-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
            <t-button theme="primary" variant="outline" @click="handleAdd">新增知识</t-button>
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
    <t-dialog
      v-model:visible="dialogVisible"
      :header="dialogTitle"
      :footer="false"
      width="640px"
      :on-close="handleClose"
    >
      <t-form ref="formRef" :data="formData" :rules="rules" :label-width="90" @submit="onSubmit">
        <t-form-item label="知识标题" name="title">
          <t-input v-model="formData.title" placeholder="请输入知识标题" :maxlength="100" show-limit-number />
        </t-form-item>
        <t-form-item label="分类" name="category">
          <t-select v-model="formData.category" placeholder="请选择分类" class="wt-200">
            <t-option v-for="item in categoryOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="检索关键词" name="keywords">
          <t-input
            v-model="formData.keywords"
            placeholder="多个关键词用英文逗号分隔，如：入住,办理入住"
            :maxlength="200"
          />
        </t-form-item>
        <t-form-item label="知识内容" name="content">
          <t-textarea
            v-model="formData.content"
            placeholder="请输入知识内容"
            :maxlength="4000"
            show-limit-number
            :autosize="{ minRows: 5, maxRows: 8 }"
          />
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
      :body="`确定删除知识【${deleteTitle}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    ></t-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getKnowledgePage,
  knowledgeInsert,
  knowledgeUpdate,
  knowledgeDelete,
  knowledgeDetail
} from '@/api/ai'

// ------定义变量------
const listData = ref<any[]>([])
const dataLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteTitle = ref('')
const dialogTitle = ref('新增知识')
const formRef = ref<any>(null)
const pagination = ref<Object | any>({
  pageNum: 1,
  pageSize: 10,
  total: 0,
  title: '',
  category: ''
})
const formData = ref<Object | any>({
  id: undefined,
  title: '',
  category: '',
  keywords: '',
  content: '',
  status: 1
})
const categoryOptions = [
  { label: '入住', value: '入住' },
  { label: '费用', value: '费用' },
  { label: '护理', value: '护理' },
  { label: '退住', value: '退住' }
]
const rules = {
  title: [{ required: true, message: '请输入知识标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入知识内容', trigger: 'blur' }]
}
const columns = [
  { colKey: 'id', title: 'ID', width: 80 },
  { colKey: 'title', title: '知识标题', ellipsis: true },
  { colKey: 'category', title: '分类', width: 100 },
  { colKey: 'keywords', title: '检索关键词', ellipsis: true, width: 180 },
  { colKey: 'status', title: '状态', width: 90, slot: 'status' },
  { colKey: 'createTime', title: '创建时间', width: 180 },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]

// ------定义方法------
// 加载列表
const loadList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getKnowledgePage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      title: pagination.value.title,
      category: pagination.value.category
    })
    const data = res?.data || {}
    listData.value = data?.records || []
    pagination.value.total = data?.total || 0
  } finally {
    dataLoading.value = false
  }
}

// 查询
const handleSearch = () => {
  pagination.value.pageNum = 1
  loadList()
}

// 重置
const handleReset = () => {
  pagination.value.title = ''
  pagination.value.category = ''
  handleSearch()
}

// 分页
const handlePageChange = (pageInfo: any) => {
  pagination.value.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.value.pageSize = pageInfo.pageSize || 10
  loadList()
}

// 新增
const handleAdd = () => {
  dialogTitle.value = '新增知识'
  formData.value = { id: undefined, title: '', category: '', keywords: '', content: '', status: 1 }
  dialogVisible.value = true
}

// 编辑
const handleEdit = async (row: any) => {
  dialogTitle.value = '编辑知识'
  const res: any = await knowledgeDetail(row.id)
  formData.value = res?.data || { ...row }
  dialogVisible.value = true
}

// 关闭弹窗
const handleClose = () => {
  dialogVisible.value = false
}

// 提交
const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    if (formData.value.id) {
      await knowledgeUpdate(formData.value.id, formData.value)
    } else {
      await knowledgeInsert(formData.value)
    }
    MessagePlugin.success('保存成功')
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

// 删除确认
const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteTitle.value = row.title
  deleteVisible.value = true
}

// 执行删除
const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  await knowledgeDelete(deleteId.value)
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

.wt-160 {
  width: 160px;
}

.wt-200 {
  width: 200px;
}
</style>
