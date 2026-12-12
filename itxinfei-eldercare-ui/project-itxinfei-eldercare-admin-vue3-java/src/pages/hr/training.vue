<!-- 员工人事 · 培训管理（FR-3.24.04 / 14.5.101，表 training_plan_suggested / training_record_suggested） -->
<template>
  <div class="ops-scope min-h bg-wt hr-training">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">培训管理</div>
        <div class="ops-page-desc">培训计划与参训登记；同一计划同一员工只登记一次</div>
      </div>
      <t-button theme="primary" @click="handleAdd">{{ activeTab === 'plan' ? '新增计划' : '登记参训' }}</t-button>
    </div>

    <t-tabs v-model="activeTab">
      <!-- ================= 培训计划 ================= -->
      <t-tab-panel value="plan" label="培训计划">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="handleSearch">
            <t-form-item label="关键字">
              <t-input v-model="planQuery.keyword" placeholder="培训主题" clearable class="wt-200" @enter="handleSearch" />
            </t-form-item>
            <t-form-item label="状态">
              <t-select v-model="planQuery.status" placeholder="全部" clearable class="wt-120">
                <t-option v-for="item in PLAN_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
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

        <t-table
          :data="planList"
          :columns="PLAN_COLUMNS"
          :loading="planLoading"
          row-key="id"
          size="small"
          :pagination="planPagination"
          @page-change="handlePlanPageChange"
        >
          <template #startDate="{ row }"><span class="ops-num">{{ row.startDate || '--' }}</span></template>
          <template #endDate="{ row }"><span class="ops-num">{{ row.endDate || '--' }}</span></template>
          <template #status="{ row }">
            <t-tag :theme="row.status === 'FINISHED' ? 'success' : 'primary'" variant="light">
              {{ PLAN_STATUS_LABEL[row.status] || row.status }}
            </t-tag>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleEditPlan(row)">编辑</t-link>
              <t-link v-if="row.status !== 'FINISHED'" theme="success" @click="handleFinishPlan(row)">结束</t-link>
              <t-link theme="danger" @click="handleDeletePlan(row)">删除</t-link>
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无培训计划</div>
              <div class="ops-empty-desc">点击右上角「新增计划」创建一期培训</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>

      <!-- ================= 参训记录 ================= -->
      <t-tab-panel value="record" label="参训记录">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="handleSearch">
            <t-form-item label="培训计划">
              <t-select v-model="recordQuery.planId" placeholder="全部" clearable filterable class="wt-240">
                <t-option v-for="item in planOptions" :key="item.value" :label="item.label" :value="item.value" />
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

        <t-table
          :data="recordList"
          :columns="RECORD_COLUMNS"
          :loading="recordLoading"
          row-key="id"
          size="small"
          :pagination="recordPagination"
          @page-change="handleRecordPageChange"
        >
          <template #planId="{ row }">{{ row.planTitle || '--' }}</template>
          <template #staffId="{ row }">{{ row.staffName || '--' }}</template>
          <template #attendance="{ row }">
            <t-tag :theme="row.attendance === 'JOIN' ? 'success' : 'warning'" variant="light">
              {{ row.attendance === 'JOIN' ? '已参加' : row.attendance === 'ABSENT' ? '缺席' : (row.attendance || '--') }}
            </t-tag>
          </template>
          <template #certificateNo="{ row }"><span class="ops-num">{{ row.certificateNo || '--' }}</span></template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleEditRecord(row)">编辑</t-link>
              <t-link theme="danger" @click="handleDeleteRecord(row)">删除</t-link>
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无参训记录</div>
              <div class="ops-empty-desc">点击右上角「登记参训」，把员工加入某个培训计划</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>
    </t-tabs>

    <!-- 计划表单抽屉 -->
    <t-drawer
      :visible="planDrawerVisible"
      :header="false"
      :footer="false"
      size="460px"
      placement="right"
      @close="planDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ planForm.id ? '编辑培训计划' : '新增培训计划' }}</div>
        <div class="drawer-sub">结束后的计划不再允许新登记参训</div>
      </div>
      <t-form ref="planFormRef" :data="planForm" :rules="planRules" :label-width="88" @submit="onSubmitPlan">
        <t-form-item label="培训主题" name="title">
          <t-input v-model="planForm.title" placeholder="如 护理安全月度培训" class="wt-320" />
        </t-form-item>
        <t-form-item label="开始日期" name="startDate">
          <t-date-picker v-model="planForm.startDate" type="date" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="结束日期" name="endDate">
          <t-date-picker v-model="planForm.endDate" type="date" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="讲师" name="teacher">
          <t-input v-model="planForm.teacher" placeholder="选填" class="wt-320" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="planForm.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-320" />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="planDrawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 参训登记抽屉 -->
    <t-drawer
      :visible="recordDrawerVisible"
      :header="false"
      :footer="false"
      size="460px"
      placement="right"
      @close="recordDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ recordForm.id ? '编辑参训记录' : '登记参训' }}</div>
        <div class="drawer-sub">同一计划同一员工仅一条记录；出勤可后补</div>
      </div>
      <t-form ref="recordFormRef" :data="recordForm" :rules="recordRules" :label-width="88" @submit="onSubmitRecord">
        <t-form-item label="培训计划" name="planId">
          <t-select v-model="recordForm.planId" placeholder="请选择计划" filterable class="wt-320" :disabled="!!recordForm.id">
            <t-option v-for="item in planOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="员工" name="staffId">
          <t-select v-model="recordForm.staffId" placeholder="请选择员工" filterable class="wt-320" :disabled="!!recordForm.id">
            <t-option v-for="item in staffOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="出勤情况" name="attendance">
          <t-radio-group v-model="recordForm.attendance">
            <t-radio value="JOIN">已参加</t-radio>
            <t-radio value="ABSENT">缺席</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="证书编号" name="certificateNo">
          <t-input v-model="recordForm.certificateNo" placeholder="选填" class="wt-320" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="recordForm.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-320" />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="recordDrawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除【${deleteName}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  finishTrainingPlan,
  getStaffList,
  getTrainingPlanInfo,
  getTrainingPlanPage,
  getTrainingRecordInfo,
  getTrainingRecordPage,
  removeTrainingPlan,
  removeTrainingRecord,
  saveTrainingPlan,
  saveTrainingRecord,
  updateTrainingPlan,
  updateTrainingRecord
} from '@/api/hr'

const PLAN_STATUS_OPTIONS = [
  { value: 'PLAN', label: '进行中' },
  { value: 'FINISHED', label: '已结束' }
]
const PLAN_STATUS_LABEL: Record<string, string> = { PLAN: '进行中', FINISHED: '已结束' }

const PLAN_COLUMNS = [
  { colKey: 'title', title: '培训主题', minWidth: 200 },
  { colKey: 'startDate', title: '开始日期', width: 120 },
  { colKey: 'endDate', title: '结束日期', width: 120 },
  { colKey: 'teacher', title: '讲师', width: 110 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'remark', title: '备注', minWidth: 140 },
  { colKey: 'op', title: '操作', width: 170, fixed: 'right' }
]

const RECORD_COLUMNS = [
  { colKey: 'planId', title: '培训计划', minWidth: 200 },
  { colKey: 'staffId', title: '员工', width: 120 },
  { colKey: 'attendance', title: '出勤', width: 90 },
  { colKey: 'certificateNo', title: '证书编号', width: 150 },
  { colKey: 'remark', title: '备注', minWidth: 140 },
  { colKey: 'op', title: '操作', width: 140, fixed: 'right' }
]

const activeTab = ref('plan')

const planList = ref<any[]>([])
const planLoading = ref(false)
const planDrawerVisible = ref(false)
const planFormRef = ref<any>(null)
const planOptions = ref<Array<{ value: number | string; label: string }>>([])

const recordList = ref<any[]>([])
const recordLoading = ref(false)
const recordDrawerVisible = ref(false)
const recordFormRef = ref<any>(null)
const staffOptions = ref<Array<{ value: number | string; label: string }>>([])

const saving = ref(false)
const deleteVisible = ref(false)
const deleteName = ref('')
const deleteTarget = ref<{ tab: 'plan' | 'record'; id: number | string } | null>(null)

const planQuery = reactive<Record<string, any>>({ keyword: '', status: undefined })
const planPagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const recordQuery = reactive<Record<string, any>>({ planId: undefined })
const recordPagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const planForm = reactive<Record<string, any>>({
  id: undefined,
  title: '',
  startDate: undefined,
  endDate: undefined,
  teacher: '',
  remark: ''
})

const recordForm = reactive<Record<string, any>>({
  id: undefined,
  planId: undefined,
  staffId: undefined,
  attendance: 'JOIN',
  certificateNo: '',
  remark: ''
})

const planRules = {
  title: [{ required: true, message: '请输入培训主题', trigger: 'change' }]
}
const recordRules = {
  planId: [{ required: true, message: '请选择培训计划', trigger: 'change' }],
  staffId: [{ required: true, message: '请选择员工', trigger: 'change' }]
}

const loadPlanList = async () => {
  planLoading.value = true
  try {
    const res: any = await getTrainingPlanPage({
      pageNum: planPagination.pageNum,
      pageSize: planPagination.pageSize,
      keyword: planQuery.keyword || undefined,
      status: planQuery.status
    })
    const data = res?.data || {}
    planList.value = data?.records || []
    planPagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  } finally {
    planLoading.value = false
  }
}

const loadRecordList = async () => {
  recordLoading.value = true
  try {
    const res: any = await getTrainingRecordPage({
      pageNum: recordPagination.pageNum,
      pageSize: recordPagination.pageSize,
      planId: recordQuery.planId
    })
    const data = res?.data || {}
    recordList.value = data?.records || []
    recordPagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  } finally {
    recordLoading.value = false
  }
}

const handleSearch = () => {
  if (activeTab.value === 'plan') {
    planPagination.pageNum = 1
    loadPlanList()
  } else {
    recordPagination.pageNum = 1
    loadRecordList()
  }
}

const handleReset = () => {
  if (activeTab.value === 'plan') {
    planQuery.keyword = ''
    planQuery.status = undefined
    planPagination.pageNum = 1
    loadPlanList()
  } else {
    recordQuery.planId = undefined
    recordPagination.pageNum = 1
    loadRecordList()
  }
}

const handlePlanPageChange = (pageInfo: any) => {
  planPagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  planPagination.pageSize = pageInfo.pageSize || 20
  loadPlanList()
}

const handleRecordPageChange = (pageInfo: any) => {
  recordPagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  recordPagination.pageSize = pageInfo.pageSize || 20
  loadRecordList()
}

// ---------- 计划 ----------
const resetPlanForm = () => {
  planForm.id = undefined
  planForm.title = ''
  planForm.startDate = undefined
  planForm.endDate = undefined
  planForm.teacher = ''
  planForm.remark = ''
}

const handleEditPlan = async (row: any) => {
  resetPlanForm()
  try {
    const res: any = await getTrainingPlanInfo(row.id)
    const data = res?.data || {}
    planForm.id = data.id
    planForm.title = data.title || ''
    planForm.startDate = data.startDate || undefined
    planForm.endDate = data.endDate || undefined
    planForm.teacher = data.teacher || ''
    planForm.remark = data.remark || ''
    planDrawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取计划明细失败')
  }
}

const onSubmitPlan = async () => {
  const validate = await planFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      title: planForm.title,
      startDate: planForm.startDate || undefined,
      endDate: planForm.endDate || undefined,
      teacher: planForm.teacher || undefined,
      remark: planForm.remark || undefined
    }
    if (planForm.id) {
      payload.id = planForm.id
      await updateTrainingPlan(payload)
      MessagePlugin.success('已保存')
    } else {
      await saveTrainingPlan(payload)
      MessagePlugin.success('已新增')
    }
    planDrawerVisible.value = false
    loadPlanList()
    loadPlanOptions()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleFinishPlan = async (row: any) => {
  try {
    await finishTrainingPlan(row.id)
    MessagePlugin.success('已结束')
    loadPlanList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
  }
}

const handleDeletePlan = (row: any) => {
  deleteTarget.value = { tab: 'plan', id: row.id }
  deleteName.value = row.title
  deleteVisible.value = true
}

// ---------- 参训记录 ----------
const resetRecordForm = () => {
  recordForm.id = undefined
  recordForm.planId = undefined
  recordForm.staffId = undefined
  recordForm.attendance = 'JOIN'
  recordForm.certificateNo = ''
  recordForm.remark = ''
}

const handleEditRecord = async (row: any) => {
  resetRecordForm()
  try {
    const res: any = await getTrainingRecordInfo(row.id)
    const data = res?.data || {}
    recordForm.id = data.id
    recordForm.planId = data.planId
    recordForm.staffId = data.staffId
    recordForm.attendance = data.attendance || 'JOIN'
    recordForm.certificateNo = data.certificateNo || ''
    recordForm.remark = data.remark || ''
    recordDrawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取参训记录失败')
  }
}

const onSubmitRecord = async () => {
  const validate = await recordFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      planId: recordForm.planId,
      staffId: recordForm.staffId,
      attendance: recordForm.attendance,
      certificateNo: recordForm.certificateNo || undefined,
      remark: recordForm.remark || undefined
    }
    if (recordForm.id) {
      // 后端更新接口不支持改计划/员工，仅提交可变字段
      delete payload.planId
      delete payload.staffId
      payload.id = recordForm.id
      await updateTrainingRecord(payload)
      MessagePlugin.success('已保存')
    } else {
      await saveTrainingRecord(payload)
      MessagePlugin.success('已登记')
    }
    recordDrawerVisible.value = false
    loadRecordList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleDeleteRecord = (row: any) => {
  deleteTarget.value = { tab: 'record', id: row.id }
  deleteName.value = row.staffName ? `${row.staffName} / ${row.planTitle}` : ''
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  const target = deleteTarget.value
  if (!target) {
    return
  }
  try {
    if (target.tab === 'plan') {
      await removeTrainingPlan([target.id])
    } else {
      await removeTrainingRecord([target.id])
    }
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    if (target.tab === 'plan') {
      loadPlanList()
      loadPlanOptions()
    } else {
      loadRecordList()
    }
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

const handleAdd = () => {
  if (activeTab.value === 'plan') {
    resetPlanForm()
    planDrawerVisible.value = true
  } else {
    resetRecordForm()
    recordDrawerVisible.value = true
  }
}

const loadPlanOptions = async () => {
  try {
    const res: any = await getTrainingPlanPage({ pageNum: 1, pageSize: 100 })
    ;(planOptions as any).value = (res?.data?.records || []).map((p: any) => ({
      value: p.id,
      label: `${p.title}（${PLAN_STATUS_LABEL[p.status] || p.status}）`
    }))
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '培训计划加载失败')
  }
}

onMounted(async () => {
  try {
    const staffRes: any = await getStaffList()
    ;(staffOptions as any).value = (staffRes?.data || []).map((s: any) => ({ value: s.id, label: s.name }))
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '员工列表加载失败')
  }
  await loadPlanOptions()
  await loadPlanList()
  await loadRecordList()
})
</script>

<style lang="less" scoped></style>
