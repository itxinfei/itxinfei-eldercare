<!-- 物资与仓库 · 物资分类（FR-3.19.01 / 14.5.87，表 material_category_suggested，口径待业务确认） -->
<template>
  <div class="ops-scope min-h bg-wt material-category">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">物资分类</div>
        <div class="ops-page-desc">两级分类维护，供物资档案绑定使用</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增分类</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="分类名">
          <t-input
            v-model="query.categoryName"
            placeholder="请输入分类名"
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
      <template #parentId="{ row }">
        <span>{{ parentName(row.parentId) }}</span>
      </template>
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
          <div class="ops-empty-title">暂无分类</div>
          <div class="ops-empty-desc">点击右上角「新增分类」，先建一级分类再建二级分类</div>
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
        <div class="drawer-title">{{ form.id ? '编辑分类' : '新增分类' }}</div>
        <div class="drawer-sub">分类仅支持两级，二级分类挂在某个一级分类下</div>
      </div>

      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="分类名" name="categoryName">
          <t-input v-model="form.categoryName" placeholder="如 医疗耗材 / 药品" class="wt-300" />
        </t-form-item>
        <t-form-item label="上级分类" name="parentId">
          <t-select v-model="form.parentId" placeholder="不选则为一级分类" clearable class="wt-300">
            <t-option
              v-for="item in topOptions"
              :key="item.id"
              :label="item.categoryName"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="form.status">
            <t-radio :value="1">启用</t-radio>
            <t-radio :value="0">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="排序" name="sortNo">
          <t-input-number v-model="form.sortNo" :min="0" theme="normal" class="wt-300" />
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
      :body="`确定删除分类【${deleteName}】吗？存在子分类时无法删除。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addMaterialCategory,
  editMaterialCategory,
  getMaterialCategoryPage,
  removeMaterialCategory
} from '@/api/material'

const STATUS_OPTIONS = [
  { value: 1, label: '启用' },
  { value: 0, label: '停用' }
]

const COLUMNS = [
  { colKey: 'categoryName', title: '分类名', width: 220 },
  { colKey: 'parentId', title: '上级分类', width: 200 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'sortNo', title: '排序', width: 80 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const query = reactive<Record<string, any>>({
  categoryName: '',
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
  categoryName: '',
  parentId: undefined,
  status: 1,
  sortNo: 0,
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const rules = {
  categoryName: [{ required: true, message: '请输入分类名', trigger: 'change' }]
}

// 一级分类（用于上级下拉与展示）
const topOptions = computed(() => list.value.filter((i: any) => Number(i.parentId) === 0))

const parentName = (parentId: number | string) => {
  if (!parentId || Number(parentId) === 0) return '顶级'
  const hit = list.value.find((i: any) => String(i.id) === String(parentId))
  return hit?.categoryName || '--'
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getMaterialCategoryPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      categoryName: query.categoryName || undefined,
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
  query.categoryName = ''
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
  form.categoryName = ''
  form.parentId = undefined
  form.status = 1
  form.sortNo = 0
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = (row: any) => {
  resetForm()
  form.id = row.id
  form.categoryName = row.categoryName
  // 一级分类不允许挂到别的分类下
  form.parentId = Number(row.parentId) === 0 ? undefined : row.parentId
  form.status = row.status
  form.sortNo = row.sortNo ?? 0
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
      categoryName: form.categoryName,
      parentId: form.parentId || 0,
      status: form.status,
      sortNo: form.sortNo ?? 0,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await editMaterialCategory(payload)
      MessagePlugin.success('已保存')
    } else {
      await addMaterialCategory(payload)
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
  deleteName.value = row.categoryName
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeMaterialCategory([deleteId.value])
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
