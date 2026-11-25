<!-- 营销获客 · 床位预定（FR-3.23.02 / 14.5.97，表 bed_reservation_suggested） -->
<!-- 口径为规划级建议值：保留天数/是否占用 bed.status/转化口径待 Q-189、Q-190 业务确认 -->
<template>
  <div class="ops-scope min-h bg-wt marketing-reservation">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">床位预定</div>
        <div class="ops-page-desc">
          面向「意向/到访」线索的床位预留；同一床位保留期内仅一条有效预定；到期由定时任务自动释放（不改写床位状态，口径待 Q-189）
        </div>
      </div>
      <t-space>
        <t-button theme="default" @click="handleScanExpired">手动过期扫描</t-button>
        <t-button theme="primary" @click="handleAdd">提交预定</t-button>
      </t-space>
    </div>

    <!-- 统计卡片 -->
    <t-row :gutter="12" class="mb-12">
      <t-col v-for="card in statCards" :key="card.key" :span="2">
        <div class="stat-card">
          <div class="stat-label">{{ card.label }}</div>
          <div class="ops-num stat-value" :class="card.cls">{{ card.value }}</div>
        </div>
      </t-col>
      <t-col :span="4">
        <div class="stat-card stat-rate">
          <div class="stat-label">预定转化率</div>
          <div class="ops-num stat-value">
            {{ conversion.conversionRate || '--' }}
            <span class="stat-sub">{{ conversion.numerator }}/{{ conversion.denominator }}</span>
          </div>
        </div>
      </t-col>
    </t-row>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-130">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="预定编号" clearable class="wt-180" />
        </t-form-item>
        <t-form-item label="线索">
          <t-input v-model="query.leadId" placeholder="线索ID" clearable class="wt-150" />
        </t-form-item>
        <t-form-item label="床位">
          <t-input v-model="query.bedId" placeholder="床位ID" clearable class="wt-150" />
        </t-form-item>
        <t-form-item label="创建时间">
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

    <!-- 列表 -->
    <t-table
      :data="list"
      :columns="COLUMNS"
      :loading="loading"
      row-key="id"
      size="small"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #reservationNo="{ row }"><span class="ops-num">{{ row.reservationNo }}</span></template>
      <template #leadId="{ row }">
        <div>{{ row.leadName }}</div>
        <div class="ops-muted">ID {{ row.leadId }}</div>
      </template>
      <template #bedId="{ row }">
        <div>{{ row.bedNumber }}</div>
        <div class="ops-muted">ID {{ row.bedId }}</div>
      </template>
      <template #reserveStartDate="{ row }"><span class="ops-num">{{ row.reserveStartDate }}</span></template>
      <template #keepDays="{ row }"><span class="ops-num">{{ row.keepDays }} 天</span></template>
      <template #expireTime="{ row }"><span class="ops-num">{{ row.expireTime }}</span></template>
      <template #status="{ row }">
        <t-tag :theme="statusTheme(row.status)" variant="light">{{ row.statusName }}</t-tag>
      </template>
      <template #remark="{ row }">{{ row.remark || '--' }}</template>
      <template #op="{ row }">
        <t-space :size="4">
          <t-link v-if="row.status === 0" theme="success" @click="handleConfirm(row)">确认</t-link>
          <t-link v-if="row.status === 0 || row.status === 1" theme="danger" @click="handleCancel(row)">取消</t-link>
          <span v-if="row.status !== 0 && row.status !== 1" class="ops-muted">--</span>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无预定记录</div>
          <div class="ops-empty-desc">点击「提交预定」为意向客户预留床位</div>
        </div>
      </template>
    </t-table>

    <!-- 提交预定抽屉 -->
    <t-drawer :visible="saveVisible" header="提交床位预定" size="520px" placement="right" :footer="false" @close="saveVisible = false">
      <t-form ref="saveFormRef" :data="saveForm" :rules="SAVE_RULES" :label-width="96">
        <t-form-item label="意向客户" name="leadId">
          <t-select
            v-model="saveForm.leadId"
            :options="leadOptions"
            filterable
            placeholder="选择「意向/到访」阶段的线索"
            class="wt-340"
          />
        </t-form-item>
        <t-form-item label="预留床位" name="bedId">
          <t-select
            v-model="saveForm.bedId"
            :options="bedOptions"
            filterable
            placeholder="仅空闲床位可提交"
            class="wt-340"
          />
        </t-form-item>
        <t-form-item label="生效日期" name="reserveStartDate">
          <t-date-picker v-model="saveForm.reserveStartDate" type="date" :disable-date="disablePastDate" class="wt-340" />
        </t-form-item>
        <t-form-item label="保留天数" name="keepDays">
          <t-input-number v-model="saveForm.keepDays" :min="1" :max="365" theme="normal" class="wt-340" />
          <div class="ops-muted mt-4">留空则取规则配置 marketing.reservation.keepDays（当前默认 {{ defaultKeepDays }} 天）</div>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-input v-model="saveForm.remark" placeholder="选填" class="wt-340" />
        </t-form-item>
        <t-form-item>
          <t-button theme="primary" :loading="saving" style="margin-right: 8px" @click="handleSaveSubmit">提交</t-button>
          <t-button theme="default" @click="saveVisible = false">取消</t-button>
        </t-form-item>
      </t-form>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  cancelBedReservation,
  confirmBedReservation,
  getBedReservationConversion,
  getBedReservationPage,
  getBookableBeds,
  getBookableLeads,
  saveBedReservation,
  scanBedReservationExpired
} from '@/api/marketing'

const STATUS_OPTIONS = [
  { value: 0, label: '待确认' },
  { value: 1, label: '已确认' },
  { value: 2, label: '已转化' },
  { value: 3, label: '已取消' },
  { value: 4, label: '已过期' }
]

const COLUMNS = [
  { colKey: 'reservationNo', title: '预定编号', width: 170 },
  { colKey: 'leadId', title: '意向客户', width: 140 },
  { colKey: 'bedId', title: '预留床位', width: 120 },
  { colKey: 'reserveStartDate', title: '生效日期', width: 110 },
  { colKey: 'keepDays', title: '保留', width: 80 },
  { colKey: 'expireTime', title: '到期时间', width: 170 },
  { colKey: 'status', title: '状态', width: 100 },
  { colKey: 'remark', title: '备注', minWidth: 120 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const SAVE_RULES = {
  leadId: [{ required: true, message: '请选择意向客户' }],
  bedId: [{ required: true, message: '请选择预留床位' }],
  reserveStartDate: [{ required: true, message: '请选择生效日期' }]
}

const query = reactive<Record<string, any>>({ status: '', keyword: '', leadId: '', bedId: '', startTime: '', endTime: '' })
const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const conversion = reactive<Record<string, any>>({
  total: 0,
  pendingCount: 0,
  confirmedCount: 0,
  convertedCount: 0,
  cancelledCount: 0,
  expiredCount: 0,
  numerator: 0,
  denominator: 0,
  conversionRate: null
})

const statCards = computed(() => [
  { key: 'total', label: '预定总数', value: conversion.total, cls: '' },
  { key: 'pending', label: '待确认', value: conversion.pendingCount, cls: 'c-primary' },
  { key: 'confirmed', label: '已确认', value: conversion.confirmedCount, cls: 'c-success' },
  { key: 'converted', label: '已转化', value: conversion.convertedCount, cls: 'c-success' },
  { key: 'cancelled', label: '已取消', value: conversion.cancelledCount, cls: 'c-warning' },
  { key: 'expired', label: '已过期', value: conversion.expiredCount, cls: 'c-danger' }
])

// ---------- 提交预定 ----------
const saveVisible = ref(false)
const saving = ref(false)
const saveFormRef = ref<any>(null)
const saveForm = reactive<Record<string, any>>({
  leadId: undefined,
  bedId: undefined,
  reserveStartDate: '',
  keepDays: null as number | null,
  remark: ''
})
const leadOptions = ref<any[]>([])
const bedOptions = ref<any[]>([])
const defaultKeepDays = ref(3)

const disablePastDate = (date: Date) => date.getTime() < Date.now() - 24 * 3600 * 1000

const loadLeadOptions = async () => {
  try {
    const res: any = await getBookableLeads()
    const rows: any[] = res?.data || []
    leadOptions.value = rows.map((r) => ({
      value: r.id,
      label: `${r.leadName}（${r.stageName}）`,
      disabled: false
    }))
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '可选线索加载失败')
  }
}

const loadBedOptions = async () => {
  try {
    const res: any = await getBookableBeds()
    const rows: any[] = res?.data || []
    bedOptions.value = rows.map((r) => ({
      value: r.id,
      label: `${r.bedNumber}${Number(r.bedStatus) === 0 ? '（空闲）' : `（${r.bedStatus === 1 ? '已入住' : '入住申请中'}）`}`,
      disabled: Number(r.bedStatus) !== 0
    }))
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '可选床位加载失败')
  }
}

const handleAdd = () => {
  saveForm.leadId = undefined
  saveForm.bedId = undefined
  saveForm.reserveStartDate = ''
  saveForm.keepDays = null
  saveForm.remark = ''
  loadLeadOptions()
  loadBedOptions()
  saveVisible.value = true
}

const handleSaveSubmit = async () => {
  const validate = await saveFormRef.value?.validate()
  if (validate !== true) return
  saving.value = true
  try {
    await saveBedReservation({
      leadId: saveForm.leadId,
      bedId: saveForm.bedId,
      reserveStartDate: saveForm.reserveStartDate,
      keepDays: saveForm.keepDays ?? undefined,
      remark: saveForm.remark || undefined
    })
    MessagePlugin.success('预定已提交')
    saveVisible.value = false
    loadList()
    loadConversion()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '预定提交失败')
  } finally {
    saving.value = false
  }
}

const handleConfirm = async (row: any) => {
  try {
    await confirmBedReservation(row.id)
    MessagePlugin.success('预定已确认')
    loadList()
    loadConversion()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '确认失败')
  }
}

const handleCancel = async (row: any) => {
  try {
    await cancelBedReservation(row.id)
    MessagePlugin.success('预定已取消，保留期占用已释放')
    loadList()
    loadConversion()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '取消失败')
  }
}

const handleScanExpired = async () => {
  try {
    const res: any = await scanBedReservationExpired()
    const count = typeof res?.data === 'number' ? res.data : Number(res?.data?.data || 0)
    MessagePlugin.success(`扫描完成，本次过期 ${count} 条`)
    loadList()
    loadConversion()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '扫描失败')
  }
}

// ---------- 列表/统计 ----------
const statusTheme = (status?: number) => {
  if (status === 1 || status === 2) return 'success'
  if (status === 0) return 'warning'
  if (status === 3) return 'default'
  if (status === 4) return 'danger'
  return 'default'
}

const loadConversion = async () => {
  try {
    const res: any = await getBedReservationConversion()
    const data = res?.data || {}
    Object.keys(conversion).forEach((k) => {
      conversion[k] = data[k] ?? conversion[k]
    })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '转化统计加载失败')
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const params: Record<string, any> = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      status: query.status === '' ? undefined : query.status,
      keyword: query.keyword || undefined,
      leadId: query.leadId || undefined,
      bedId: query.bedId || undefined
    }
    if (query.startTime) params.startTime = `${query.startTime} 00:00:00`
    if (query.endTime) params.endTime = `${query.endTime} 23:59:59`
    const res: any = await getBedReservationPage(params)
    const data = res?.data || {}
    list.value = data.records || []
    pagination.total = Number(data.total || 0)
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
  query.status = ''
  query.keyword = ''
  query.leadId = ''
  query.bedId = ''
  query.startTime = ''
  query.endTime = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

onMounted(() => {
  loadConversion()
  loadList()
})
</script>

<style scoped>
.stat-card {
  border: 1px solid var(--td-border-level-1-color, #e7e7e7);
  border-radius: 6px;
  padding: 10px 12px;
}
.stat-label {
  font-size: 13px;
  color: var(--td-text-color-secondary, #666);
}
.stat-value {
  font-size: 22px;
  margin-top: 4px;
}
.stat-rate {
  background: var(--td-brand-light-focus, #f0f6ff);
}
.stat-sub {
  font-size: 13px;
  color: var(--td-text-color-secondary, #666);
  margin-left: 4px;
}
.c-primary {
  color: var(--td-brand-color, #0052d9);
}
.c-success {
  color: var(--td-success-color, #00a870);
}
.c-warning {
  color: var(--td-warning-color, #ed7b2f);
}
.c-danger {
  color: var(--td-error-color, #d54941);
}
.mt-4 {
  margin-top: 4px;
}
.mb-12 {
  margin-bottom: 12px;
}
</style>
