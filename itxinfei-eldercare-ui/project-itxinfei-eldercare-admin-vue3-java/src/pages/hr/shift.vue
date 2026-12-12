<!-- 员工人事 · 排班管理（FR-3.24.02 / 14.5.101，表 shift_suggested；建议值待 Q-198 确认） -->
<template>
  <div class="ops-scope min-h bg-wt hr-shift">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">排班管理</div>
        <div class="ops-page-desc">一人一日一班；状态：草稿 / 已发布 / 已撤回（Q-198 口径待业务确认）</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增排班</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="员工姓名" clearable class="wt-180" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="班次日期">
          <t-date-range-picker
            v-model="dateRange"
            :placeholder="['开始日期', '结束日期']"
            clearable
            @change="onDateChange"
          />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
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
    <t-table
      :data="list"
      :columns="COLUMNS"
      :loading="loading"
      row-key="id"
      size="small"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #staffId="{ row }">{{ row.staffName || '--' }}</template>
      <template #shiftDate="{ row }"><span class="ops-num">{{ row.shiftDate || '--' }}</span></template>
      <template #shiftCode="{ row }">
        <t-tag :theme="row.shiftCode === 'NIGHT' ? 'warning' : 'success'" variant="light">
          {{ row.shiftCode === 'NIGHT' ? '夜班' : row.shiftCode === 'DAY' ? '白班' : (row.shiftCode || '--') }}
        </t-tag>
      </template>
      <template #deptNo="{ row }">{{ row.deptName || '--' }}</template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">{{ STATUS_LABEL[row.status] || row.status }}</t-tag>
      </template>
      <template #publishTime="{ row }"><span class="ops-num">{{ row.publishTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link v-if="row.status === '0'" theme="success" @click="handlePublish(row)">发布</t-link>
          <t-link v-if="row.status === '1'" theme="warning" @click="handleRevoke(row)">撤回</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无排班</div>
          <div class="ops-empty-desc">点击右上角「新增排班」为员工的某天安排班次</div>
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
        <div class="drawer-title">{{ form.id ? '编辑排班' : '新增排班' }}</div>
        <div class="drawer-sub">同一员工同一天只允许一条班次记录</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="员工" name="staffId">
          <t-select v-model="form.staffId" placeholder="请选择员工" filterable class="wt-320">
            <t-option v-for="item in staffOptions" :key="item.value" :label="`${item.label}（${item.staffNo || ''}）`" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="班次日期" name="shiftDate">
          <t-date-picker v-model="form.shiftDate" type="date" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="班次" name="shiftCode">
          <t-radio-group v-model="form.shiftCode">
            <t-radio value="DAY">白班</t-radio>
            <t-radio value="NIGHT">夜班</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="部门" name="deptNo">
          <t-select v-model="form.deptNo" placeholder="留空则取员工所在部门" clearable filterable class="wt-320">
            <t-option v-for="item in deptOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-320" />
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
      :body="`确定删除 ${deleteName} 的这条排班吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getDeptTree } from '@/api/permission'
import {
  getDictData,
  getShiftInfo,
  getShiftPage,
  getStaffList,
  publishShift,
  removeShift,
  revokeShift,
  saveShift,
  updateShift
} from '@/api/hr'

const STATUS_OPTIONS = [
  { value: '0', label: '草稿' },
  { value: '1', label: '已发布' },
  { value: '2', label: '已撤回' }
]
const STATUS_LABEL: Record<string, string> = { '0': '草稿', '1': '已发布', '2': '已撤回' }
const STATUS_THEME: Record<string, string> = { '0': 'default', '1': 'success', '2': 'warning' }

const COLUMNS = [
  { colKey: 'staffId', title: '员工', width: 120 },
  { colKey: 'shiftDate', title: '班次日期', width: 130 },
  { colKey: 'shiftCode', title: '班次', width: 100 },
  { colKey: 'deptNo', title: '部门', width: 140 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'publishTime', title: '发布时间', width: 170 },
  { colKey: 'remark', title: '备注', minWidth: 140 },
  { colKey: 'op', title: '操作', width: 190, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const formRef = ref<any>(null)
const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const staffOptions = ref<Array<{ value: number | string; label: string; staffNo: string }>>([])
const deptOptions = ref<Array<{ value: string; label: string }>>([])

const query = reactive<Record<string, any>>({
  keyword: '',
  status: undefined
})
const dateRange = ref<string[]>([])

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const form = reactive<Record<string, any>>({
  id: undefined,
  staffId: undefined,
  shiftDate: undefined,
  shiftCode: 'DAY',
  deptNo: undefined,
  remark: ''
})

const rules = {
  staffId: [{ required: true, message: '请选择员工', trigger: 'change' }],
  shiftDate: [{ required: true, message: '请选择班次日期', trigger: 'change' }],
  shiftCode: [{ required: true, message: '请选择班次', trigger: 'change' }]
}

const flatDepts = (nodes: any[], depth = 0): Array<{ value: string; label: string }> => {
  const result: Array<{ value: string; label: string }> = []
  ;(nodes || []).forEach((node: any) => {
    result.push({ value: node.deptNo, label: `${'　'.repeat(depth)}${node.deptName}` })
    if (node.children?.length) {
      result.push(...flatDepts(node.children, depth + 1))
    }
  })
  return result
}

const loadOptions = async () => {
  try {
    const [staffRes, deptRes]: any[] = await Promise.all([getStaffList(), getDeptTree()])
    ;(staffOptions as any).value = (staffRes?.data || []).map((s: any) => ({
      value: s.id,
      label: s.name,
      staffNo: s.staffNo || ''
    }))
    deptOptions.value = flatDepts(deptRes?.data?.items || [])
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '基础数据加载失败')
  }
}

const onDateChange = () => {
  // 日期范围变化后随查询按钮提交，避免筛选抖动
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getShiftPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      status: query.status,
      shiftDateStart: dateRange.value?.[0] || undefined,
      shiftDateEnd: dateRange.value?.[1] || undefined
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
  query.keyword = ''
  query.status = undefined
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.staffId = undefined
  form.shiftDate = undefined
  form.shiftCode = 'DAY'
  form.deptNo = undefined
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  resetForm()
  try {
    const res: any = await getShiftInfo(row.id)
    const data = res?.data || {}
    form.id = data.id
    form.staffId = data.staffId
    form.shiftDate = data.shiftDate || undefined
    form.shiftCode = data.shiftCode || 'DAY'
    form.deptNo = data.deptNo || undefined
    form.remark = data.remark || ''
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取排班明细失败')
  }
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      staffId: form.staffId,
      shiftDate: form.shiftDate,
      shiftCode: form.shiftCode,
      deptNo: form.deptNo || undefined,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await updateShift(payload)
      MessagePlugin.success('已保存')
    } else {
      await saveShift(payload)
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

const handlePublish = async (row: any) => {
  try {
    await publishShift(row.id)
    MessagePlugin.success('已发布')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '发布失败')
  }
}

const handleRevoke = async (row: any) => {
  try {
    await revokeShift(row.id)
    MessagePlugin.success('已撤回')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '撤回失败')
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.staffName ? `${row.staffName} ${row.shiftDate}` : ''
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeShift([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(() => {
  loadOptions()
  loadList()
})
</script>

<style lang="less" scoped></style>
