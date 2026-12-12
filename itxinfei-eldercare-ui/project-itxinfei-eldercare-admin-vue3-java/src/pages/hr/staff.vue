<!-- 员工人事 · 员工档案（FR-3.24.01 / 14.5.100，表 staff_suggested，口径待 Q-196/Q-197 确认） -->
<template>
  <div class="ops-scope min-h bg-wt hr-staff">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">员工档案</div>
        <div class="ops-page-desc">独立员工档案，可绑定 sys_user 账号；手机号/证件列表脱敏、详情明文</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增员工</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input
            v-model="query.keyword"
            placeholder="姓名 / 工号 / 手机号"
            clearable
            class="wt-200"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="在职状态">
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
    <t-table
      :data="list"
      :columns="COLUMNS"
      :loading="loading"
      row-key="id"
      size="small"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #name="{ row }">
        <span class="ops-link" @click="handleDetail(row)">{{ row.name }}</span>
      </template>
      <template #positionCode="{ row }">{{ row.positionName || '--' }}</template>
      <template #deptNo="{ row }">{{ row.deptName || '--' }}</template>
      <template #phone="{ row }"><span class="ops-num">{{ row.phone || '--' }}</span></template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ row.statusName || row.status }}
        </t-tag>
      </template>
      <template #entryDate="{ row }"><span class="ops-num">{{ row.entryDate || '--' }}</span></template>
      <template #createTime="{ row }"><span class="ops-num">{{ row.createTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无员工</div>
          <div class="ops-empty-desc">点击右上角「新增员工」建立第一份员工档案</div>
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
        <div class="drawer-title">{{ form.id ? '编辑员工' : '新增员工' }}</div>
        <div class="drawer-sub">工号留空由系统生成；带 * 为必填</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="姓名" name="name">
          <t-input v-model="form.name" placeholder="请输入姓名" class="wt-340" />
        </t-form-item>
        <t-form-item label="工号" name="staffNo">
          <t-input v-model="form.staffNo" placeholder="留空自动生成" class="wt-340" />
        </t-form-item>
        <t-form-item label="性别" name="sex">
          <t-radio-group v-model="form.sex">
            <t-radio value="0">未知</t-radio>
            <t-radio value="1">男</t-radio>
            <t-radio value="2">女</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="手机号" name="phone">
          <t-input v-model="form.phone" placeholder="11 位手机号" class="wt-340" />
        </t-form-item>
        <t-form-item label="身份证号" name="idCard">
          <t-input v-model="form.idCard" placeholder="18 位身份证号" class="wt-340" />
        </t-form-item>
        <t-form-item label="岗位" name="positionCode">
          <t-select v-model="form.positionCode" placeholder="请选择" clearable class="wt-340">
            <t-option v-for="item in POSITION_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="所属部门" name="deptNo">
          <t-select v-model="form.deptNo" placeholder="请选择" clearable filterable class="wt-340">
            <t-option v-for="item in deptOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="护理组" name="teamNo">
          <t-select v-model="form.teamNo" placeholder="请选择（可空）" clearable filterable class="wt-340">
            <t-option v-for="item in deptOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="绑定用户ID" name="userId">
          <t-input-number v-model="form.userId" :min="1" theme="normal" placeholder="选填，填 sys_user.id" class="wt-340" />
        </t-form-item>
        <t-form-item label="入职日期" name="entryDate">
          <t-date-picker v-model="form.entryDate" type="date" clearable class="wt-340" />
        </t-form-item>
        <t-form-item label="在职状态" name="status">
          <t-select v-model="form.status" placeholder="请选择" class="wt-340">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="离职日期" name="leaveDate">
          <t-date-picker v-model="form.leaveDate" type="date" clearable class="wt-340" />
        </t-form-item>
        <t-form-item label="紧急联系人" name="emergencyContact">
          <t-input v-model="form.emergencyContact" placeholder="选填" class="wt-340" />
        </t-form-item>
        <t-form-item label="紧急电话" name="emergencyPhone">
          <t-input v-model="form.emergencyPhone" placeholder="选填" class="wt-340" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-340" />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 详情（明文） -->
    <t-drawer :visible="detailVisible" :header="false" :footer="false" size="460px" placement="right" @close="detailVisible = false">
      <div class="drawer-head">
        <div class="drawer-title">员工详情</div>
        <div class="drawer-sub">敏感字段仅详情可见（列表脱敏）</div>
      </div>
      <t-descriptions v-if="detail" :column="1" bordered size="small">
        <t-descriptions-item label="姓名">{{ detail.name }}</t-descriptions-item>
        <t-descriptions-item label="工号">{{ detail.staffNo }}</t-descriptions-item>
        <t-descriptions-item label="手机号">{{ detail.phone || '--' }}</t-descriptions-item>
        <t-descriptions-item label="身份证号">{{ detail.idCard || '--' }}</t-descriptions-item>
        <t-descriptions-item label="部门">{{ detail.deptName || '--' }}</t-descriptions-item>
        <t-descriptions-item label="护理组">{{ detail.teamName || '--' }}</t-descriptions-item>
        <t-descriptions-item label="岗位">{{ detail.positionName || '--' }}</t-descriptions-item>
        <t-descriptions-item label="在职状态">{{ detail.statusName || '--' }}</t-descriptions-item>
        <t-descriptions-item label="入职日期">{{ detail.entryDate || '--' }}</t-descriptions-item>
        <t-descriptions-item label="绑定用户">{{ detail.userName || '未绑定' }}</t-descriptions-item>
        <t-descriptions-item label="紧急联系人">{{ detail.emergencyContact || '--' }}</t-descriptions-item>
        <t-descriptions-item label="紧急电话">{{ detail.emergencyPhone || '--' }}</t-descriptions-item>
        <t-descriptions-item label="备注">{{ detail.remark || '--' }}</t-descriptions-item>
      </t-descriptions>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除员工【${deleteName}】吗？其排班/绩效/培训记录将保留但不再关联姓名。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getDeptTree } from '@/api/permission'
import { getDictData, getStaffInfo, getStaffPage, removeStaff, saveStaff, updateStaff } from '@/api/hr'

const STATUS_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const POSITION_OPTIONS = ref<Array<{ value: string; label: string }>>([])

const STATUS_THEME: Record<string, string> = {
  '1': 'success',
  '2': 'warning',
  '3': 'danger',
  '4': 'default'
}

const COLUMNS = [
  { colKey: 'name', title: '姓名', width: 100 },
  { colKey: 'staffNo', title: '工号', width: 150 },
  { colKey: 'sex', title: '性别', width: 70 },
  { colKey: 'phone', title: '手机号', width: 130 },
  { colKey: 'positionCode', title: '岗位', width: 100 },
  { colKey: 'deptNo', title: '部门', width: 140 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'entryDate', title: '入职日期', width: 110 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const SEX_LABEL: Record<string, string> = { '0': '未知', '1': '男', '2': '女' }

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const formRef = ref<any>(null)
const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')
const detailVisible = ref(false)
const detail = ref<any>(null)

const deptOptions = ref<Array<{ value: string; label: string }>>([])

const query = reactive<Record<string, any>>({
  keyword: '',
  status: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const form = reactive<Record<string, any>>({
  id: undefined,
  name: '',
  staffNo: '',
  sex: '0',
  phone: '',
  idCard: '',
  positionCode: undefined,
  deptNo: undefined,
  teamNo: undefined,
  userId: undefined,
  entryDate: undefined,
  status: '1',
  leaveDate: undefined,
  emergencyContact: '',
  emergencyPhone: '',
  remark: ''
})

const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'change' }]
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
    const [statusRes, positionRes, deptRes]: any[] = await Promise.all([
      getDictData('staff_status'),
      getDictData('hr_position'),
      getDeptTree()
    ])
    ;(STATUS_OPTIONS as any).value = (statusRes?.data || []).map((d: any) => ({
      value: d.dictValue,
      label: d.dictLabel
    }))
    ;(POSITION_OPTIONS as any).value = (positionRes?.data || []).map((d: any) => ({
      value: d.dictValue,
      label: d.dictLabel
    }))
    deptOptions.value = flatDepts(deptRes?.data?.items || [])
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '基础数据加载失败')
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getStaffPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      status: query.status
    })
    const data = res?.data || {}
    list.value = (data?.records || []).map((row: any) => ({
      ...row,
      sex: SEX_LABEL[row.sex] || '未知'
    }))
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
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.name = ''
  form.staffNo = ''
  form.sex = '0'
  form.phone = ''
  form.idCard = ''
  form.positionCode = undefined
  form.deptNo = undefined
  form.teamNo = undefined
  form.userId = undefined
  form.entryDate = undefined
  form.status = '1'
  form.leaveDate = undefined
  form.emergencyContact = ''
  form.emergencyPhone = ''
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  resetForm()
  // 取明细明文，避免把列表里的脱敏串回写覆盖真实手机号/证件
  try {
    const res: any = await getStaffInfo(row.id)
    const data = res?.data || {}
    form.id = data.id
    form.name = data.name
    form.staffNo = data.staffNo || ''
    form.sex = data.sex || '0'
    form.phone = data.phone || ''
    form.idCard = data.idCard || ''
    form.positionCode = data.positionCode || undefined
    form.deptNo = data.deptNo || undefined
    form.teamNo = data.teamNo || undefined
    form.userId = data.userId || undefined
    form.entryDate = data.entryDate || undefined
    form.status = data.status || '1'
    form.leaveDate = data.leaveDate || undefined
    form.emergencyContact = data.emergencyContact || ''
    form.emergencyPhone = data.emergencyPhone || ''
    form.remark = data.remark || ''
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取员工明细失败')
  }
}

const handleDetail = async (row: any) => {
  try {
    const res: any = await getStaffInfo(row.id)
    detail.value = res?.data || null
    detailVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取员工明细失败')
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
      name: form.name,
      staffNo: form.staffNo || undefined,
      sex: form.sex,
      phone: form.phone || undefined,
      idCard: form.idCard || undefined,
      positionCode: form.positionCode || undefined,
      deptNo: form.deptNo || undefined,
      teamNo: form.teamNo || undefined,
      userId: form.userId || undefined,
      entryDate: form.entryDate || undefined,
      status: form.status,
      leaveDate: form.leaveDate || undefined,
      emergencyContact: form.emergencyContact || undefined,
      emergencyPhone: form.emergencyPhone || undefined,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await updateStaff(payload)
      MessagePlugin.success('已保存')
    } else {
      await saveStaff(payload)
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
  deleteName.value = row.name
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeStaff([deleteId.value])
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
