<!-- 物资与仓库 · 供应商（FR-3.19.01 / 14.5.87，表 supplier_suggested，口径待业务确认） -->
<template>
  <div class="ops-scope min-h bg-wt material-supplier">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">供应商</div>
        <div class="ops-page-desc">物资采购来源维护，供物资档案绑定；名称不可重复</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增供应商</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="名称">
          <t-input
            v-model="query.supplierName"
            placeholder="请输入供应商名称"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-140">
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
          <div class="ops-empty-title">暂无供应商</div>
          <div class="ops-empty-desc">点击右上角「新增供应商」开始维护</div>
        </div>
      </template>
    </t-table>

    <!-- 新增 / 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="460px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑供应商' : '新增供应商' }}</div>
        <div class="drawer-sub">名称唯一；停用的供应商不能绑定到新物资</div>
      </div>

      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="名称" name="supplierName">
          <t-input v-model="form.supplierName" placeholder="如 国药控股 XX 分公司" class="wt-300" />
        </t-form-item>
        <t-form-item label="联系人" name="contact">
          <t-input v-model="form.contact" placeholder="姓名 + 电话" class="wt-300" />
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
      :body="`确定删除供应商【${deleteName}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addSupplier,
  editSupplier,
  getSupplierPage,
  removeSupplier
} from '@/api/material'

const STATUS_OPTIONS = [
  { value: 1, label: '启用' },
  { value: 0, label: '停用' }
]

const COLUMNS = [
  { colKey: 'supplierName', title: '供应商名称', width: 260 },
  { colKey: 'contact', title: '联系人', width: 200 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const query = reactive<Record<string, any>>({
  supplierName: '',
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
  supplierName: '',
  contact: '',
  status: 1,
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  supplierName: [{ required: true, message: '请输入供应商名称', trigger: 'change' }]
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getSupplierPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      supplierName: query.supplierName || undefined,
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
  query.supplierName = ''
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
  form.supplierName = ''
  form.contact = ''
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
  form.supplierName = row.supplierName
  form.contact = row.contact || ''
  form.status = row.status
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
      supplierName: form.supplierName,
      contact: form.contact || undefined,
      status: form.status,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await editSupplier(payload)
      MessagePlugin.success('已保存')
    } else {
      await addSupplier(payload)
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
  deleteName.value = row.supplierName
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeSupplier([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(loadList)
</script>

<style lang="less" scoped></style>
