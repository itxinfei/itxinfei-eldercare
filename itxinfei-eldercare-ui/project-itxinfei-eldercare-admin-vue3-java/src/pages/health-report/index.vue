<!-- AI 健康报告（FR-3.26.02 / 14.5 FR-3.26）：评估结论 → AI 报告 → 医生复核签署 -->
<template>
  <div class="ops-scope min-h bg-wt health-report-page">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">健康报告</div>
        <div class="ops-page-desc">
          健康评估记录结构化留存；AI 依据「已完成」评估生成报告草稿，须医生复核签署后生效（系统只留痕，不替代决策）
        </div>
      </div>
    </div>

    <t-tabs v-model="activeTab">
      <!-- 评估记录 -->
      <t-tab-panel value="assessment" label="健康评估记录">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="loadAssessmentList">
            <t-form-item label="关键字">
              <t-input v-model="assessmentQuery.keyword" placeholder="老人姓名 / 评估单号" clearable class="wt-180" />
            </t-form-item>
            <t-form-item label="状态">
              <t-select v-model="assessmentQuery.status" placeholder="全部" clearable class="wt-140">
                <t-option v-for="item in ASSESSMENT_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </t-select>
            </t-form-item>
            <t-form-item label="评估日期">
              <t-date-range-picker v-model="assessmentDateRange" :placeholder="['开始日期', '结束日期']" clearable />
            </t-form-item>
            <t-form-item>
              <t-space>
                <t-button theme="primary" @click="loadAssessmentList">查询</t-button>
                <t-button theme="default" @click="resetAssessmentQuery">重置</t-button>
                <t-button theme="primary" variant="outline" @click="handleAddAssessment">登记评估</t-button>
              </t-space>
            </t-form-item>
          </t-form>
        </div>

        <t-table
          :data="assessmentList"
          :columns="ASSESSMENT_COLUMNS"
          :loading="assessmentLoading"
          row-key="id"
          size="small"
          :pagination="assessmentPagination"
          @page-change="handleAssessmentPageChange"
        >
          <template #status="{ row }">
            <t-tag :theme="ASSESSMENT_STATUS_THEME[row.status] || 'default'" variant="light">
              {{ ASSESSMENT_STATUS_LABEL[row.status] || row.status }}
            </t-tag>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleEditAssessment(row)">编辑</t-link>
              <t-link theme="primary" :disabled="row.status !== '1'" @click="handleGenerate(row)">生成报告</t-link>
              <t-link theme="danger" @click="handleRemoveAssessment(row)">删除</t-link>
            </t-space>
          </template>
        </t-table>
      </t-tab-panel>

      <!-- 报告台账 -->
      <t-tab-panel value="report" label="报告台账">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="loadReportList">
            <t-form-item label="关键字">
              <t-input v-model="reportQuery.keyword" placeholder="报告编号 / 老人姓名" clearable class="wt-180" />
            </t-form-item>
            <t-form-item label="状态">
              <t-select v-model="reportQuery.status" placeholder="全部" clearable class="wt-140">
                <t-option v-for="item in REPORT_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </t-select>
            </t-form-item>
            <t-form-item>
              <t-space>
                <t-button theme="primary" @click="loadReportList">查询</t-button>
                <t-button theme="default" @click="resetReportQuery">重置</t-button>
              </t-space>
            </t-form-item>
          </t-form>
        </div>

        <t-table
          :data="reportList"
          :columns="REPORT_COLUMNS"
          :loading="reportLoading"
          row-key="id"
          size="small"
          :pagination="reportPagination"
          @page-change="handleReportPageChange"
        >
          <template #status="{ row }">
            <t-tag :theme="REPORT_STATUS_THEME[row.status] || 'default'" variant="light">
              {{ REPORT_STATUS_LABEL[row.status] || row.status }}
            </t-tag>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleViewReport(row)">查看</t-link>
              <t-link theme="primary" @click="handleRegenerate(row)">重新生成</t-link>
              <t-link v-if="row.status === '1'" theme="success" @click="handleSign(row)">复核签署</t-link>
              <t-link theme="danger" @click="handleRemoveReport(row)">删除</t-link>
            </t-space>
          </template>
        </t-table>
      </t-tab-panel>
    </t-tabs>

    <!-- 评估编辑抽屉 -->
    <t-drawer
      :visible="assessmentDrawerVisible"
      :header="false"
      :footer="false"
      size="560px"
      placement="right"
      @close="assessmentDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑评估记录' : '登记评估记录' }}</div>
        <div class="drawer-sub">同一老人同一日期同一量表仅一条；状态为「已完成」才可生成报告</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="90" @submit="onSubmitAssessment">
        <t-form-item label="评估对象" name="elderId">
          <t-select
            v-model="form.elderId"
            placeholder="请选择老人"
            filterable
            clearable
            :options="elderOptions.map((e) => ({ label: e.name, value: e.id }))"
          />
        </t-form-item>
        <t-form-item label="评估日期" name="assessmentDate">
          <t-date-picker v-model="form.assessmentDate" placeholder="选择日期" clearable />
        </t-form-item>
        <t-form-item label="量表" name="scaleCode">
          <t-select v-model="form.scaleCode" placeholder="请选择量表" clearable>
            <t-option v-for="item in SCALE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="量表总分" name="totalScore">
          <t-input-number v-model="form.totalScore" :min="0" theme="normal" placeholder="按量表口径填写" class="wt-240" />
        </t-form-item>
        <t-form-item label="评估结论" name="conclusion">
          <t-textarea v-model="form.conclusion" :autosize="{ minRows: 3, maxRows: 6 }" placeholder="≤500字" />
        </t-form-item>
        <t-form-item label="作答明细" name="items">
          <t-textarea
            v-model="form.items"
            :autosize="{ minRows: 4, maxRows: 8 }"
            placeholder='JSON，如 {"items":[{"code":"eat","score":5}]}'
          />
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-select v-model="form.status" placeholder="请选择">
            <t-option v-for="item in ASSESSMENT_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 报告详情抽屉 -->
    <t-drawer
      :visible="reportDrawerVisible"
      :header="false"
      :footer="false"
      size="860px"
      placement="right"
      @close="reportDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">AI 健康报告</div>
        <div class="drawer-sub">
          {{ reportDetail.reportNo || '' }}
          <t-tag v-if="reportDetail.status" :theme="REPORT_STATUS_THEME[reportDetail.status] || 'default'" variant="light" size="small">
            {{ REPORT_STATUS_LABEL[reportDetail.status] || reportDetail.status }}
          </t-tag>
        </div>
      </div>
      <template v-if="reportDetail.id">
        <t-descriptions :column="2" bordered size="small">
          <t-descriptions-item label="老人">{{ reportDetail.elderName || '--' }}</t-descriptions-item>
          <t-descriptions-item label="评估单号">{{ reportDetail.assessmentNo || '--' }}</t-descriptions-item>
          <t-descriptions-item label="版本">v{{ reportDetail.version ?? 1 }}</t-descriptions-item>
          <t-descriptions-item label="生成方式">{{ reportDetail.model || '--' }}</t-descriptions-item>
          <t-descriptions-item label="签署医生">{{ reportDetail.doctorName || '--' }}</t-descriptions-item>
          <t-descriptions-item label="签署时间">{{ reportDetail.signTime || '--' }}</t-descriptions-item>
          <t-descriptions-item v-if="reportDetail.failReason" label="失败原因" :span="2">
            {{ reportDetail.failReason }}
          </t-descriptions-item>
        </t-descriptions>
        <div class="detail-section-title">报告正文</div>
        <div v-if="streaming" class="stream-tip">正在流式生成…</div>
        <div class="markdown-body report-content" v-html="renderMarkdown(reportDetail.content || '')"></div>
        <div class="drawer-footer">
          <t-space>
            <t-button v-if="reportDetail.status === '1'" theme="success" :loading="signing" @click="onSignConfirm">
              复核签署
            </t-button>
            <t-button theme="primary" variant="outline" :loading="streaming" @click="onRegenerate">
              重新生成
            </t-button>
          </t-space>
        </div>
      </template>
      <div v-else class="detail-empty">暂无报告</div>
    </t-drawer>

    <!-- 生成确认 -->
    <t-dialog
      v-model:visible="generateDialogVisible"
      header="生成报告"
      body="将以流式方式生成报告草稿，是否继续？"
      :confirm-btn="{ theme: 'primary', content: '开始生成' }"
      @confirm="onGenerateConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import { MessagePlugin } from 'tdesign-vue-next'
import { getOldManList } from '@/api/oldMan'
import { getDictData } from '@/api/hr'
import {
  getReportInfo,
  getAssessmentPage,
  getReportPage,
  removeAssessment,
  removeReport,
  saveAssessment,
  signReport,
  streamReport,
  updateAssessment
} from '@/api/healthReport'

const activeTab = ref('assessment')

/* ---------- 字典 ---------- */
const ASSESSMENT_STATUS_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const REPORT_STATUS_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const SCALE_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const ASSESSMENT_STATUS_LABEL: Record<string, string> = {}
const REPORT_STATUS_LABEL: Record<string, string> = {}
const ASSESSMENT_STATUS_THEME: Record<string, string> = { '0': 'default', '1': 'success' }
const REPORT_STATUS_THEME: Record<string, string> = {
  '0': 'primary',
  '1': 'warning',
  '2': 'success',
  '3': 'danger'
}

const elderOptions = ref<any[]>([])

/* ---------- 评估记录 ---------- */
const ASSESSMENT_COLUMNS = [
  { colKey: 'assessmentNo', title: '评估单号', width: 170 },
  { colKey: 'elderName', title: '老人', width: 100 },
  { colKey: 'assessmentDate', title: '评估日期', width: 110 },
  { colKey: 'scaleCode', title: '量表', width: 110 },
  { colKey: 'totalScore', title: '总分', width: 80 },
  { colKey: 'conclusion', title: '结论', minWidth: 200, ellipsis: true },
  { colKey: 'assessorName', title: '评估人', width: 110 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'op', title: '操作', width: 200, fixed: 'right' }
]

const assessmentList = ref<any[]>([])
const assessmentLoading = ref(false)
const assessmentQuery = reactive<Record<string, any>>({ keyword: '', status: undefined })
const assessmentDateRange = ref<string[]>([])
const assessmentPagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const loadAssessmentList = async () => {
  assessmentLoading.value = true
  try {
    const res: any = await getAssessmentPage({
      pageNum: assessmentPagination.pageNum,
      pageSize: assessmentPagination.pageSize,
      keyword: assessmentQuery.keyword || undefined,
      assessmentStatus: assessmentQuery.status || undefined,
      startDate: assessmentDateRange.value?.[0] || undefined,
      endDate: assessmentDateRange.value?.[1] || undefined
    })
    assessmentList.value = res?.data?.records || []
    assessmentPagination.total = res?.data?.total || 0
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '评估记录加载失败')
  } finally {
    assessmentLoading.value = false
  }
}

const resetAssessmentQuery = () => {
  assessmentQuery.keyword = ''
  assessmentQuery.status = undefined
  assessmentDateRange.value = []
  assessmentPagination.pageNum = 1
  loadAssessmentList()
}

const handleAssessmentPageChange = (pageInfo: any) => {
  assessmentPagination.pageNum = pageInfo.current
  assessmentPagination.pageSize = pageInfo.pageSize
  loadAssessmentList()
}

/* ---------- 评估表单 ---------- */
const assessmentDrawerVisible = ref(false)
const saving = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  elderId: undefined,
  assessmentDate: '',
  scaleCode: undefined,
  totalScore: undefined,
  conclusion: '',
  items: '',
  status: '0'
})
const rules = {
  elderId: [{ required: true, message: '请选择评估对象', trigger: 'change' }],
  assessmentDate: [{ required: true, message: '请选择评估日期', trigger: 'change' }]
}

const handleAddAssessment = () => {
  Object.assign(form, {
    id: undefined,
    elderId: undefined,
    assessmentDate: '',
    scaleCode: undefined,
    totalScore: undefined,
    conclusion: '',
    items: '',
    status: '0'
  })
  assessmentDrawerVisible.value = true
}

const handleEditAssessment = (row: any) => {
  Object.assign(form, {
    id: row.id,
    elderId: row.elderId,
    assessmentDate: row.assessmentDate,
    scaleCode: row.scaleCode,
    totalScore: row.totalScore,
    conclusion: row.conclusion || '',
    items: row.items || '',
    status: row.status
  })
  assessmentDrawerVisible.value = true
}

const onSubmitAssessment = async ({ validateResult }: any) => {
  if (validateResult !== true) return
  saving.value = true
  try {
    const payload = { ...form }
    if (form.id) {
      await updateAssessment(form.id, payload)
    } else {
      await saveAssessment(payload)
    }
    MessagePlugin.success('保存成功')
    assessmentDrawerVisible.value = false
    loadAssessmentList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleRemoveAssessment = async (row: any) => {
  await removeAssessment([row.id])
  MessagePlugin.success('已删除')
  loadAssessmentList()
}

/* ---------- 报告台账 ---------- */
const REPORT_COLUMNS = [
  { colKey: 'reportNo', title: '报告编号', width: 170 },
  { colKey: 'elderName', title: '老人', width: 100 },
  { colKey: 'assessmentNo', title: '评估单号', width: 170 },
  { colKey: 'version', title: '版本', width: 70 },
  { colKey: 'model', title: '生成方式', width: 120 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'doctorName', title: '签署医生', width: 110 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 220, fixed: 'right' }
]

const reportList = ref<any[]>([])
const reportLoading = ref(false)
const reportQuery = reactive<Record<string, any>>({ keyword: '', status: undefined })
const reportPagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const loadReportList = async () => {
  reportLoading.value = true
  try {
    const res: any = await getReportPage({
      pageNum: reportPagination.pageNum,
      pageSize: reportPagination.pageSize,
      keyword: reportQuery.keyword || undefined,
      reportStatus: reportQuery.status || undefined
    })
    reportList.value = res?.data?.records || []
    reportPagination.total = res?.data?.total || 0
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '报告加载失败')
  } finally {
    reportLoading.value = false
  }
}

const resetReportQuery = () => {
  reportQuery.keyword = ''
  reportQuery.status = undefined
  reportPagination.pageNum = 1
  loadReportList()
}

const handleReportPageChange = (pageInfo: any) => {
  reportPagination.pageNum = pageInfo.current
  reportPagination.pageSize = pageInfo.pageSize
  loadReportList()
}

/* ---------- 报告详情 / 生成 / 签署 ---------- */
const reportDrawerVisible = ref(false)
const reportDetail = ref<any>({})
const streaming = ref(false)
const signing = ref(false)
const generateDialogVisible = ref(false)
const pendingAssessment = ref<any>(null)

const renderMarkdown = (text: string) => {
  if (!text) return '<div class="detail-empty">暂无报告内容</div>'
  const html = marked.parse(text, { async: false }) as string
  return DOMPurify.sanitize(html)
}

const handleViewReport = async (row: any) => {
  const res: any = await getReportInfo(row.id)
  reportDetail.value = res?.data || row
  reportDrawerVisible.value = true
}

const handleGenerate = (row: any) => {
  pendingAssessment.value = row
  generateDialogVisible.value = true
}

const onGenerateConfirm = async () => {
  const row = pendingAssessment.value
  if (!row) return
  reportDrawerVisible.value = true
  reportDetail.value = {
    id: undefined,
    elderName: row.elderName,
    assessmentNo: row.assessmentNo,
    status: '0',
    version: 1,
    content: ''
  }
  await runStream(row.assessmentId ?? row.id, false)
}

const handleRegenerate = async (row: any) => {
  reportDrawerVisible.value = true
  reportDetail.value = { ...row, content: '' }
  await runStream(row.assessmentId, true)
}

const onRegenerate = async () => {
  const row = reportDetail.value
  if (!row?.assessmentId) return
  reportDetail.value = { ...row, content: '' }
  await runStream(row.assessmentId, true)
}

const runStream = async (assessmentId: number, forceRegenerate: boolean) => {
  streaming.value = true
  let acc = ''
  try {
    await streamReport({ assessmentId, forceRegenerate }, (chunk) => {
      acc += chunk
      reportDetail.value = { ...reportDetail.value, content: acc }
    })
    // 生成完成：刷新台账并回填最新记录元信息
    await loadReportList()
    const latest = reportList.value.find((r) => r.assessmentId === assessmentId)
    if (latest) {
      const res: any = await getReportInfo(latest.id)
      reportDetail.value = { ...(res?.data || latest), content: acc }
    }
    MessagePlugin.success('报告生成完成，请复核后签署')
  } catch (e: any) {
    MessagePlugin.error('报告生成失败：' + (e?.message || e?.msg || '未知错误'))
  } finally {
    streaming.value = false
  }
}

const handleSign = async (row: any) => {
  await signReport(row.id)
  MessagePlugin.success('已签署，报告生效')
  loadReportList()
  if (reportDetail.value?.id === row.id) {
    const res: any = await getReportInfo(row.id)
    reportDetail.value = res?.data || reportDetail.value
  }
}

const onSignConfirm = async () => {
  if (!reportDetail.value?.id) return
  signing.value = true
  try {
    await handleSign(reportDetail.value)
  } finally {
    signing.value = false
  }
}

const handleRemoveReport = async (row: any) => {
  await removeReport([row.id])
  MessagePlugin.success('已删除')
  loadReportList()
  if (reportDetail.value?.id === row.id) {
    reportDrawerVisible.value = false
  }
}

/* ---------- 初始化 ---------- */
onMounted(async () => {
  const [assessmentStatusRes, reportStatusRes, scaleRes, elderRes]: any[] = await Promise.all([
    getDictData('health_assessment_status'),
    getDictData('health_report_status'),
    getDictData('health_scale'),
    getOldManList()
  ])
  ;(ASSESSMENT_STATUS_OPTIONS as any).value = (assessmentStatusRes?.data || []).map((d: any) => ({
    value: d.dictValue,
    label: d.dictLabel
  }))
  ;(REPORT_STATUS_OPTIONS as any).value = (reportStatusRes?.data || []).map((d: any) => ({
    value: d.dictValue,
    label: d.dictLabel
  }))
  ;(SCALE_OPTIONS as any).value = (scaleRes?.data || []).map((d: any) => ({
    value: d.dictValue,
    label: d.dictLabel
  }))
  for (const item of ASSESSMENT_STATUS_OPTIONS.value) ASSESSMENT_STATUS_LABEL[item.value] = item.label
  for (const item of REPORT_STATUS_OPTIONS.value) REPORT_STATUS_LABEL[item.value] = item.label
  const elderData = elderRes?.data || {}
  elderOptions.value = elderData?.records || elderData || []
  loadAssessmentList()
  loadReportList()
})
</script>

<style lang="less" scoped>
.detail-section-title {
  font-size: 13px;
  font-weight: 600;
  margin: 14px 0 8px;
}

.stream-tip {
  font-size: 12px;
  color: var(--td-brand-color, var(--color-onbrand));
  margin-bottom: 8px;
}

.report-content {
  border: 1px solid var(--td-border-level-1-color, var(--color-border));
  border-radius: var(--radius-md);
  padding: 12px 14px;
  background: var(--td-bg-color-secondarypage, var(--color-surface-subtle));
}

.markdown-body {
  font-size: 13px;
  line-height: 1.7;

  :deep(h1),
  :deep(h2),
  :deep(h3) {
    margin: 10px 0 6px;
  }

  :deep(table) {
    border-collapse: collapse;
    margin: 8px 0;

    th,
    td {
      border: 1px solid var(--td-border-level-1-color, var(--color-border));
      padding: 4px 10px;
      text-align: left;
    }
  }

  :deep(pre) {
    background: var(--td-bg-color-container, var(--color-white));
    padding: 8px;
    border-radius: var(--radius-sm);
    overflow-x: auto;
  }

  :deep(blockquote) {
    margin: 8px 0;
    padding-left: 10px;
    border-left: 3px solid var(--td-brand-color, var(--color-onbrand));
    color: var(--td-text-color-secondary, var(--color-font2));
  }
}
</style>
