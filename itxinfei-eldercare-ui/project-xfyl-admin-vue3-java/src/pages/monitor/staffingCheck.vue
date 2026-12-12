<!-- 智能监测 · 配备校验（FR-3.30.05 / 14.5.119，表 staffing_alert_suggested；阈值待 Q-231 书面确认） -->
<template>
  <div class="ops-scope min-h bg-wt monitor-staffing">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">配备校验</div>
        <div class="ops-page-desc">
          按失能等级阈值校验班次人员配备并留痕预警；阈值维护在「运营配置中心 &gt; 运营规则」，
          数值均待业务+法务书面确认（Q-231），系统不替代排班决策
        </div>
      </div>
      <t-link theme="primary" @click="goRuleConfig">去维护阈值</t-link>
    </div>

    <!-- 当前阈值 -->
    <div class="card mb-12">
      <div class="sub-title">当前配备阈值（每护理员可负责老人数上限）</div>
      <t-table :data="thresholds" :columns="THRESHOLD_COLUMNS" row-key="ruleCode" size="small" :pagination="false">
        <template #careLevelCode="{ row }">{{ row.careLevelCode }}</template>
        <template #ratioDesc="{ row }">
          <span v-if="row.maxEldersPerCaregiver">1:{{ row.maxEldersPerCaregiver }}</span>
          <span v-else>--</span>
        </template>
        <template #maxEldersPerCaregiver="{ row }">
          <span v-if="row.maxEldersPerCaregiver">{{ row.maxEldersPerCaregiver }} 人</span>
          <span v-else>--</span>
        </template>
        <template #enabled="{ row }">
          <t-tag :theme="row.enabled ? 'success' : 'default'" variant="light">
            {{ row.enabled ? '已启用' : '未配置/停用' }}
          </t-tag>
        </template>
        <template #remark="{ row }">
          <span class="ops-muted">{{ row.remark || '--' }}</span>
        </template>
      </t-table>
    </div>

    <!-- 校验表单 -->
    <div class="card mb-12">
      <div class="sub-title">配备校验</div>
      <t-form layout="inline" @submit.prevent>
        <t-form-item label="护理等级">
          <t-select v-model="checkForm.careLevel" placeholder="请选择" class="wt-170">
            <t-option v-for="item in LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="老人数">
          <t-input-number v-model="checkForm.elderCount" :min="0" theme="normal" class="wt-130" />
        </t-form-item>
        <t-form-item label="在岗护理员">
          <t-input-number v-model="checkForm.careCount" :min="0" theme="normal" class="wt-130" />
        </t-form-item>
        <t-form-item label="班次日期">
          <t-date-picker v-model="checkForm.shiftDate" type="date" clearable class="wt-150" placeholder="选填" />
        </t-form-item>
        <t-form-item label="班次">
          <t-select v-model="checkForm.shiftCode" placeholder="选填" clearable class="wt-120">
            <t-option value="DAY" label="白班" />
            <t-option value="NIGHT" label="夜班" />
          </t-select>
        </t-form-item>
        <t-form-item label="班次名称">
          <t-input v-model="checkForm.shiftName" placeholder="选填" class="wt-150" />
        </t-form-item>
        <t-form-item>
          <t-button theme="primary" :loading="checking" @click="handleCheck">开始校验</t-button>
        </t-form-item>
      </t-form>

      <t-alert v-if="checkResult" :theme="checkResult.pass ? 'success' : 'danger'" class="mt-8">
        <template #message>
          <div>{{ checkResult.message }}</div>
          <div class="ops-num mt-4">
            所需 {{ checkResult.requiredCareCount }} 人 / 实际 {{ checkResult.careCount }} 人 / 缺口
            {{ Math.max(checkResult.gap, 0) }} 人（阈值 1:{{ checkResult.maxEldersPerCaregiver }}）
            <span v-if="checkResult.alertId">；预警编号见下方列表</span>
          </div>
        </template>
      </t-alert>
    </div>

    <!-- 预警列表 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-140">
            <t-option value="PENDING" label="未豁免" />
            <t-option value="EXEMPTED" label="已豁免" />
          </t-select>
        </t-form-item>
        <t-form-item label="护理等级">
          <t-select v-model="query.careLevel" placeholder="全部" clearable class="wt-170">
            <t-option v-for="item in LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="校验时刻">
          <t-date-picker v-model="query.startTime" type="date" clearable class="wt-150" placeholder="开始日期" />
          <span class="ops-gap">~</span>
          <t-date-picker v-model="query.endTime" type="date" clearable class="wt-150" placeholder="结束日期" />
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
      :data="alertList"
      :columns="ALERT_COLUMNS"
      :loading="alertLoading"
      row-key="id"
      size="small"
      :pagination="alertPagination"
      @page-change="handleAlertPageChange"
    >
      <template #alertTime="{ row }"><span class="ops-num">{{ row.alertTime || '--' }}</span></template>
      <template #shift="{ row }">
        <span>{{ shiftLabel(row) }}</span>
      </template>
      <template #careLevel="{ row }">{{ levelName(row.careLevel) }}</template>
      <template #status="{ row }">
        <t-tag :theme="row.status === 'PENDING' ? 'warning' : 'success'" variant="light">
          {{ row.status === 'PENDING' ? '未豁免' : '已豁免' }}
        </t-tag>
      </template>
      <template #exemptReason="{ row }"><span class="ops-muted">{{ row.exemptReason || '--' }}</span></template>
      <template #op="{ row }">
        <t-link v-if="row.status === 'PENDING'" theme="warning" @click="handleExemptOpen(row)">豁免</t-link>
        <span v-else>--</span>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无配比预警</div>
          <div class="ops-empty-desc">校验不足时自动生成；未豁免前会持续展示</div>
        </div>
      </template>
    </t-table>

    <!-- 豁免弹窗 -->
    <t-dialog v-model:visible="exemptVisible" header="豁免配比预警" width="520px" @confirm="handleExemptConfirm">
      <t-form :data="exemptForm" :label-width="90">
        <t-form-item label="豁免原因">
          <t-textarea
            v-model="exemptForm.reason"
            :autosize="{ minRows: 3, maxRows: 5 }"
            placeholder="必填：业务负责人 + 原因（F09，如「业务负责人张三：应急支援已到位」）"
            class="wt-320"
          />
        </t-form-item>
      </t-form>
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  checkStaffing,
  exemptStaffingAlert,
  getStaffingAlertPage,
  getStaffingThresholds
} from '@/api/monitor'

const router = useRouter()

const LEVEL_OPTIONS = [
  { value: 'ABLE', label: '能力完好' },
  { value: 'MILD', label: '轻度失能' },
  { value: 'MODERATE', label: '中度失能' },
  { value: 'MODERATE_SEVERE', label: '中重度失能' },
  { value: 'SEVERE', label: '重度失能' }
]
const LEVEL_NAME: Record<string, string> = Object.fromEntries(
  LEVEL_OPTIONS.map((i) => [i.value, i.label])
)

const THRESHOLD_COLUMNS = [
  { colKey: 'careLevelName', title: '护理等级', width: 110 },
  { colKey: 'careLevelCode', title: '等级code', width: 170 },
  { colKey: 'ratioDesc', title: '比例', width: 90 },
  { colKey: 'maxEldersPerCaregiver', title: '阈值', width: 90 },
  { colKey: 'enabled', title: '状态', width: 110 },
  { colKey: 'remark', title: '备注（含待确认提示）', minWidth: 320 }
]

const ALERT_COLUMNS = [
  { colKey: 'alertNo', title: '预警编号', width: 200 },
  { colKey: 'alertTime', title: '校验时刻', width: 160 },
  { colKey: 'shift', title: '班次', width: 150 },
  { colKey: 'careLevel', title: '等级', width: 100 },
  { colKey: 'elderCount', title: '老人数', width: 80 },
  { colKey: 'careCount', title: '在岗', width: 70 },
  { colKey: 'requiredCareCount', title: '所需', width: 70 },
  { colKey: 'gap', title: '缺口', width: 70 },
  { colKey: 'maxEldersPerCaregiver', title: '阈值', width: 70 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'exemptReason', title: '豁免原因', minWidth: 180 },
  { colKey: 'op', title: '操作', width: 90, fixed: 'right' }
]

const thresholds = ref<any[]>([])
const checking = ref(false)
const checkResult = ref<any>(null)

const checkForm = reactive<Record<string, any>>({
  careLevel: 'SEVERE',
  elderCount: undefined,
  careCount: undefined,
  shiftDate: '',
  shiftCode: '',
  shiftName: ''
})

const query = reactive<Record<string, any>>({ status: 'PENDING', careLevel: '', startTime: '', endTime: '' })
const alertList = ref<any[]>([])
const alertLoading = ref(false)
const alertPagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const exemptVisible = ref(false)
const activeAlertId = ref<number | string | null>(null)
const exemptForm = reactive<Record<string, any>>({ reason: '' })

const levelName = (v?: string) => (v ? LEVEL_NAME[v] || v : '--')
const shiftLabel = (row: any) => {
  const date = row.shiftDate || ''
  const code = row.shiftCode || row.shiftName || ''
  return `${date} ${code}`.trim() || '--'
}
const goRuleConfig = () => router.push('/opsConfig/rule')

const loadThresholds = async () => {
  try {
    const res: any = await getStaffingThresholds()
    thresholds.value = res?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '阈值加载失败')
  }
}

const handleCheck = async () => {
  if (!checkForm.careLevel) {
    MessagePlugin.warning('请选择护理等级')
    return
  }
  if (checkForm.elderCount === undefined || checkForm.elderCount === null || Number(checkForm.elderCount) < 0) {
    MessagePlugin.warning('请填写老人数')
    return
  }
  checking.value = true
  try {
    const payload: Record<string, any> = {
      careLevel: checkForm.careLevel,
      elderCount: checkForm.elderCount,
      careCount: checkForm.careCount ?? 0
    }
    if (checkForm.shiftDate) payload.shiftDate = checkForm.shiftDate
    if (checkForm.shiftCode) payload.shiftCode = checkForm.shiftCode
    if (checkForm.shiftName) payload.shiftName = String(checkForm.shiftName).trim()
    const res: any = await checkStaffing(payload)
    checkResult.value = res?.data || null
    if (res?.data && !res.data.pass) {
      // 未通过：刷新预警列表（默认关注未豁免）
      handleSearch()
    }
  } catch (e: any) {
    checkResult.value = null
    MessagePlugin.error(e?.msg || '校验失败')
  } finally {
    checking.value = false
  }
}

const loadAlerts = async () => {
  alertLoading.value = true
  try {
    const params: Record<string, any> = {
      pageNum: alertPagination.pageNum,
      pageSize: alertPagination.pageSize,
      status: query.status || undefined,
      careLevel: query.careLevel || undefined
    }
    if (query.startTime) params.startTime = `${query.startTime} 00:00:00`
    if (query.endTime) params.endTime = `${query.endTime} 23:59:59`
    const res: any = await getStaffingAlertPage(params)
    const data = res?.data || {}
    alertList.value = data?.records || []
    alertPagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  } finally {
    alertLoading.value = false
  }
}

const handleSearch = () => {
  alertPagination.pageNum = 1
  loadAlerts()
}

const handleReset = () => {
  query.status = 'PENDING'
  query.careLevel = ''
  query.startTime = ''
  query.endTime = ''
  handleSearch()
}

const handleAlertPageChange = (pageInfo: any) => {
  alertPagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  alertPagination.pageSize = pageInfo.pageSize || 20
  loadAlerts()
}

const handleExemptOpen = (row: any) => {
  activeAlertId.value = row.id
  exemptForm.reason = ''
  exemptVisible.value = true
}

const handleExemptConfirm = async () => {
  if (!activeAlertId.value) return
  if (!String(exemptForm.reason || '').trim()) {
    MessagePlugin.warning('请填写豁免原因（业务负责人 + 原因）')
    return
  }
  try {
    await exemptStaffingAlert(activeAlertId.value, { exemptReason: String(exemptForm.reason).trim() })
    MessagePlugin.success('已豁免并留痕')
    exemptVisible.value = false
    loadAlerts()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '豁免失败')
  }
}

onMounted(() => {
  loadThresholds()
  loadAlerts()
})
</script>
