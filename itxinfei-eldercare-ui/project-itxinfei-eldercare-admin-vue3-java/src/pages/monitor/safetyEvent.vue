<!-- 智能监测 · 安全监测事件（FR-3.30.04 / 14.5.115，表 safety_event_suggested；分级/去重待 Q-235 确认） -->
<template>
  <div class="ops-scope min-h bg-wt monitor-safety">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">安全监测事件</div>
        <div class="ops-page-desc">跌倒 / 离床 / 防走失 / 一键呼救事件台账、通知留痕与处置闭环（建议值待 Q-235 确认）</div>
      </div>
      <t-button theme="primary" @click="handleReport">模拟上报</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="事件类型">
          <t-select v-model="query.eventType" placeholder="全部" clearable class="wt-140">
            <t-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="分级">
          <t-select v-model="query.level" placeholder="全部" clearable class="wt-110">
            <t-option v-for="item in LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-130">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="老人姓名">
          <t-input v-model="query.elderName" placeholder="请输入" clearable class="wt-160" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="触发时刻">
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
      <template #eventType="{ row }">
        <t-tag variant="light">{{ typeLabel(row.eventType) }}</t-tag>
      </template>
      <template #level="{ row }">
        <t-tag v-if="row.level" :theme="LEVEL_THEME[row.level] || 'default'" variant="light">
          {{ row.level }}
        </t-tag>
        <span v-else>--</span>
      </template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ statusLabel(row.status) }}
        </t-tag>
      </template>
      <template #occurTime="{ row }">
        <span class="ops-num">{{ row.occurTime || '--' }}</span>
      </template>
      <template #notifyTime="{ row }">
        <span class="ops-num">{{ row.notifyTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link v-if="!isClosed(row.status)" theme="warning" @click="handleOpenAction(row)">处置</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无安全事件</div>
          <div class="ops-empty-desc">设备接入后由 IoT 平台自动上报；可点击右上角「模拟上报」补录</div>
        </div>
      </template>
    </t-table>

    <!-- 详情抽屉（含处置轨迹） -->
    <t-drawer :visible="detailVisible" header="事件详情" size="640px" placement="right" @close="detailVisible = false">
      <div v-if="detail" class="detail-body">
        <t-descriptions :column="2" bordered size="small" class="mb-12">
          <t-descriptions-item label="事件编号">{{ detail.event?.eventNo }}</t-descriptions-item>
          <t-descriptions-item label="事件类型">{{ typeLabel(detail.event?.eventType) }}</t-descriptions-item>
          <t-descriptions-item label="分级">
            <t-tag v-if="detail.event?.level" :theme="LEVEL_THEME[detail.event.level] || 'default'" variant="light">
              {{ detail.event.level }}
            </t-tag>
            <span v-else>--</span>
          </t-descriptions-item>
          <t-descriptions-item label="状态">
            <t-tag :theme="STATUS_THEME[detail.event?.status] || 'default'" variant="light">
              {{ statusLabel(detail.event?.status) }}
            </t-tag>
          </t-descriptions-item>
          <t-descriptions-item label="设备">{{ detail.event?.deviceName || `--（#${detail.event?.deviceId}）` }}</t-descriptions-item>
          <t-descriptions-item label="关联老人">{{ detail.event?.elderName || '--' }}</t-descriptions-item>
          <t-descriptions-item label="首次触发">{{ detail.event?.occurTime }}</t-descriptions-item>
          <t-descriptions-item label="解除时刻">{{ detail.event?.resolveTime || '--' }}</t-descriptions-item>
          <t-descriptions-item label="快照">
            <a v-if="detail.event?.snapshotUrl" :href="detail.event.snapshotUrl" target="_blank">查看快照</a>
            <span v-else>--</span>
          </t-descriptions-item>
          <t-descriptions-item label="备注">{{ detail.event?.remark || '--' }}</t-descriptions-item>
        </t-descriptions>

        <div class="sub-title">处置轨迹（{{ detail.handles?.length || 0 }} 条）</div>
        <t-table :data="detail.handles || []" :columns="HANDLE_COLUMNS" row-key="id" size="small">
          <template #action="{ row }">
            <t-tag variant="light">{{ actionLabel(row.action) }}</t-tag>
          </template>
          <template #status="{ row }">
            <span class="ops-num">{{ statusLabel(row.fromStatus) }} → {{ statusLabel(row.toStatus) }}</span>
          </template>
          <template #actionTime="{ row }">
            <span class="ops-num">{{ row.actionTime }}</span>
          </template>
          <template #empty>
            <div class="ops-empty"><div class="ops-empty-desc">暂无轨迹</div></div>
          </template>
        </t-table>
      </div>
    </t-drawer>

    <!-- 处置弹窗 -->
    <t-dialog
      v-model:visible="actionVisible"
      header="事件处置"
      width="520px"
      @confirm="handleActionConfirm"
    >
      <t-form :data="actionForm" :label-width="90">
        <t-form-item label="处置动作">
          <t-radio-group v-model="actionForm.action">
            <t-radio :value="1">转人（进入处置中）</t-radio>
            <t-radio :value="2">解除</t-radio>
            <t-radio :value="3">标记误报（作废）</t-radio>
          </t-radio-group>
        </t-form-item>
        <template v-if="actionForm.action === 1">
          <t-form-item label="处置人">
            <t-input v-model="actionForm.handler" placeholder="必填，转入的护理员/值班人员姓名" class="wt-320" />
          </t-form-item>
          <t-form-item label="处置人角色">
            <t-input v-model="actionForm.handlerRole" placeholder="如 护理员 / 值班组长" class="wt-320" />
          </t-form-item>
        </template>
        <t-form-item v-else :label="actionForm.action === 3 ? '误报依据' : '解除结果'">
          <t-textarea
            v-model="actionForm.result"
            :autosize="{ minRows: 3, maxRows: 5 }"
            :placeholder="actionForm.action === 3 ? '必填：误报依据，供阈值调优（Q-235）' : '必填：解除依据（F08）'"
            class="wt-320"
          />
        </t-form-item>
        <t-form-item label="备注">
          <t-textarea v-model="actionForm.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-320" />
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 模拟上报表单 -->
    <t-drawer :visible="reportVisible" header="模拟上报" size="460px" placement="right" @close="reportVisible = false">
      <div class="drawer-sub mb-8">硬件识别不在本期：此表单用于补录/演示；正式接入后由 IoT 平台调用同一接口。</div>
      <t-form ref="reportFormRef" :data="reportForm" :label-width="90">
        <t-form-item label="事件类型">
          <t-select v-model="reportForm.eventType" class="wt-320">
            <t-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="设备ID">
          <t-input-number v-model="reportForm.deviceId" :min="0" theme="normal" placeholder="有设备时填写" class="wt-320" />
        </t-form-item>
        <t-form-item label="设备名称">
          <t-input v-model="reportForm.deviceName" placeholder="冗余展示，选填" class="wt-320" />
        </t-form-item>
        <t-form-item label="老人ID">
          <t-input-number v-model="reportForm.elderId" :min="0" theme="normal" placeholder="无设备的一键呼救建议填写" class="wt-320" />
        </t-form-item>
        <t-form-item label="老人姓名">
          <t-input v-model="reportForm.elderName" placeholder="冗余展示，选填" class="wt-320" />
        </t-form-item>
        <t-form-item label="触发时刻">
          <t-input v-model="reportForm.occurTime" placeholder="yyyy-MM-dd HH:mm:ss，留空取当前时刻" class="wt-320" />
        </t-form-item>
        <t-form-item label="快照URL">
          <t-input v-model="reportForm.snapshotUrl" placeholder="选填，触发时刻影像留存（Q-235）" class="wt-320" />
        </t-form-item>
        <t-form-item label="备注">
          <t-textarea v-model="reportForm.remark" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-320" />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="reportVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="reporting" @click="handleReportSubmit">提交</t-button>
        </div>
      </t-form>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getSafetyEventInfo,
  getSafetyEventPage,
  handleSafetyEvent,
  reportSafetyEvent
} from '@/api/monitor'

const TYPE_OPTIONS = [
  { value: 'FALL', label: '跌倒' },
  { value: 'OFF_BED', label: '离床' },
  { value: 'WANDER', label: '越界（防走失）' },
  { value: 'SOS', label: '一键呼救' },
  { value: 'CUSTOM', label: '自定义' }
]
const LEVEL_OPTIONS = [
  { value: 'P1', label: 'P1（高）' },
  { value: 'P2', label: 'P2（中）' },
  { value: 'P3', label: 'P3（低）' }
]
const STATUS_OPTIONS = [
  { value: 'CREATED', label: '待通知' },
  { value: 'NOTIFIED', label: '已通知' },
  { value: 'HANDLING', label: '处置中' },
  { value: 'RESOLVED', label: '已解除' },
  { value: 'INVALID', label: '已作废' }
]
const TYPE_LABEL: Record<string, string> = {
  FALL: '跌倒',
  OFF_BED: '离床',
  WANDER: '越界（防走失）',
  SOS: '一键呼救',
  CUSTOM: '自定义'
}
const LEVEL_THEME: Record<string, string> = { P1: 'danger', P2: 'warning', P3: 'default' }
const STATUS_THEME: Record<string, string> = {
  CREATED: 'default',
  NOTIFIED: 'warning',
  HANDLING: 'primary',
  RESOLVED: 'success',
  INVALID: 'danger'
}
const ACTION_LABEL: Record<string, string> = {
  NOTIFY: '通知',
  HANDLER_CHANGE: '转人',
  RESOLVE: '解除',
  INVALID: '标记误报'
}

const COLUMNS = [
  { colKey: 'eventNo', title: '事件编号', width: 190 },
  { colKey: 'occurTime', title: '首次触发', width: 160 },
  { colKey: 'eventType', title: '类型', width: 120 },
  { colKey: 'deviceName', title: '设备', width: 120 },
  { colKey: 'elderName', title: '关联老人', width: 100 },
  { colKey: 'level', title: '分级', width: 80 },
  { colKey: 'status', title: '状态', width: 100 },
  { colKey: 'notifyTime', title: '通知时间', width: 160 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const HANDLE_COLUMNS = [
  { colKey: 'action', title: '动作', width: 80 },
  { colKey: 'operatorName', title: '操作人', width: 90 },
  { colKey: 'status', title: '状态变更', width: 170 },
  { colKey: 'actionTime', title: '时刻', width: 160 },
  { colKey: 'remark', title: '说明', minWidth: 200 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const reporting = ref(false)

const query = reactive<Record<string, any>>({
  eventType: '',
  level: '',
  status: '',
  elderName: '',
  startTime: '',
  endTime: ''
})

const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

// 详情
const detailVisible = ref(false)
const detail = ref<any>(null)

// 处置
const actionVisible = ref(false)
const activeId = ref<number | string | null>(null)
const actionForm = reactive<Record<string, any>>({
  action: 1,
  handler: '',
  handlerRole: '',
  result: '',
  remark: ''
})

// 上报
const reportVisible = ref(false)
const reportFormRef = ref<any>(null)
const reportForm = reactive<Record<string, any>>({
  eventType: 'FALL',
  deviceId: undefined,
  deviceName: '',
  elderId: undefined,
  elderName: '',
  occurTime: '',
  snapshotUrl: '',
  remark: ''
})

const typeLabel = (v?: string) => (v ? TYPE_LABEL[v] || v : '--')
const statusLabel = (v?: string) =>
  (STATUS_OPTIONS.find((i) => i.value === v)?.label) || v || '--'
const actionLabel = (v?: string) => (v ? ACTION_LABEL[v] || v : '--')
const isClosed = (v?: string) => v === 'RESOLVED' || v === 'INVALID'

const loadList = async () => {
  loading.value = true
  try {
    const params: Record<string, any> = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      eventType: query.eventType || undefined,
      level: query.level || undefined,
      status: query.status || undefined,
      elderName: query.elderName || undefined
    }
    if (query.startTime) params.startTime = `${query.startTime} 00:00:00`
    if (query.endTime) params.endTime = `${query.endTime} 23:59:59`
    const res: any = await getSafetyEventPage(params)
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
  query.eventType = ''
  query.level = ''
  query.status = ''
  query.elderName = ''
  query.startTime = ''
  query.endTime = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const handleDetail = async (row: any) => {
  try {
    const res: any = await getSafetyEventInfo(row.id)
    detail.value = res?.data || null
    detailVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  }
}

const handleOpenAction = (row: any) => {
  activeId.value = row.id
  actionForm.action = 1
  actionForm.handler = ''
  actionForm.handlerRole = ''
  actionForm.result = ''
  actionForm.remark = ''
  actionVisible.value = true
}

const handleActionConfirm = async () => {
  if (!activeId.value) return
  if (actionForm.action === 1 && !String(actionForm.handler || '').trim()) {
    MessagePlugin.warning('请填写处置人姓名')
    return
  }
  if ((actionForm.action === 2 || actionForm.action === 3) && !String(actionForm.result || '').trim()) {
    MessagePlugin.warning(actionForm.action === 3 ? '请填写误报依据' : '解除结果说明不能为空（误报须有依据）')
    return
  }
  saving.value = true
  try {
    await handleSafetyEvent(activeId.value, { ...actionForm })
    MessagePlugin.success('处置完成，已留痕')
    actionVisible.value = false
    loadList()
    // 若详情抽屉开着，同步刷新
    if (detailVisible.value) {
      const res: any = await getSafetyEventInfo(activeId.value)
      detail.value = res?.data || null
    }
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '处置失败')
  } finally {
    saving.value = false
  }
}

const handleReport = () => {
  reportForm.eventType = 'FALL'
  reportForm.deviceId = undefined
  reportForm.deviceName = ''
  reportForm.elderId = undefined
  reportForm.elderName = ''
  reportForm.occurTime = ''
  reportForm.snapshotUrl = ''
  reportForm.remark = ''
  reportVisible.value = true
}

const handleReportSubmit = async () => {
  const validate = await reportFormRef.value?.validate()
  if (validate !== true) return
  reporting.value = true
  try {
    const payload: Record<string, any> = {
      eventType: reportForm.eventType
    }
    if (reportForm.deviceId) payload.deviceId = reportForm.deviceId
    if (reportForm.deviceName) payload.deviceName = String(reportForm.deviceName).trim()
    if (reportForm.elderId) payload.elderId = reportForm.elderId
    if (reportForm.elderName) payload.elderName = String(reportForm.elderName).trim()
    if (reportForm.occurTime) payload.occurTime = String(reportForm.occurTime).trim()
    if (reportForm.snapshotUrl) payload.snapshotUrl = String(reportForm.snapshotUrl).trim()
    if (reportForm.remark) payload.remark = String(reportForm.remark).trim()

    const res: any = await reportSafetyEvent(payload)
    const r = res?.data || {}
    if (r.duplicated) {
      MessagePlugin.warning(`去重窗口内重复上报，已返回既有事件 ${r.eventNo}`)
    } else {
      MessagePlugin.success(`事件已建档并通知（留痕）：${r.eventNo}`)
    }
    reportVisible.value = false
    handleSearch()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '上报失败')
  } finally {
    reporting.value = false
  }
}

onMounted(loadList)
</script>
