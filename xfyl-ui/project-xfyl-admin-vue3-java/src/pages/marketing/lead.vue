<!-- 营销获客 · 意向客户（FR-3.23.01 / 14.5.96，表 lead_suggested/consultation_suggested/lead_tag_suggested） -->
<!-- 口径为规划级建议值：阶段枚举/标签体系/脱敏规则待 Q-188 业务确认 -->
<template>
  <div class="ops-scope min-h bg-wt marketing-lead">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">意向客户</div>
        <div class="ops-page-desc">
          线索登记、跟进留痕、标签分层与漏斗转化统计；手机号列表脱敏展示，导出脱敏并记操作日志（口径待 Q-188）
        </div>
      </div>
      <t-space>
        <t-button theme="default" @click="handleExport">导出</t-button>
        <t-button theme="primary" @click="handleAdd">登记咨询</t-button>
      </t-space>
    </div>

    <!-- 漏斗统计 -->
    <div class="card mb-12">
      <div class="sub-title">营销漏斗</div>
      <t-row :gutter="12">
        <t-col v-for="item in funnel.stageCounts" :key="item.stage" :span="3">
          <div class="funnel-cell">
            <div class="funnel-name">{{ item.stageName }}</div>
            <div class="ops-num funnel-count">{{ item.count }}</div>
          </div>
        </t-col>
        <t-col :span="3">
          <div class="funnel-cell funnel-total">
            <div class="funnel-name">整体转化率</div>
            <div class="ops-num funnel-count">{{ funnel.overallRate || '--' }}</div>
          </div>
        </t-col>
      </t-row>
      <div class="mt-8 ops-muted">
        <span v-for="c in funnel.conversions" :key="c.fromStage + '-' + c.toStage" class="rate-item">
          {{ c.fromStageName }}→{{ c.toStageName }}：<b class="ops-num">{{ c.rate || '--' }}</b>
          <span class="ops-muted">（{{ c.numerator }}/{{ c.denominator }}）</span>
        </span>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="阶段">
          <t-select v-model="query.stage" placeholder="全部" clearable class="wt-130">
            <t-option v-for="item in STAGE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="来源">
          <t-select v-model="query.source" placeholder="全部" clearable class="wt-130">
            <t-option v-for="item in optionList.sources" :key="item" :label="item" :value="item" />
          </t-select>
        </t-form-item>
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="姓名 / 线索编号" clearable class="wt-180" />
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
      <template #leadName="{ row }">
        <div>{{ row.leadName }}</div>
        <div class="ops-muted">{{ row.leadNo }}</div>
      </template>
      <template #phone="{ row }"><span class="ops-num">{{ row.phone }}</span></template>
      <template #source="{ row }">{{ row.source || '--' }}</template>
      <template #tags="{ row }">
        <t-tag v-for="tag in row.tags || []" :key="tag" variant="light" theme="primary" size="small" class="mr-4">
          {{ tag }}
        </t-tag>
        <span v-if="!row.tags || !row.tags.length" class="ops-muted">--</span>
      </template>
      <template #stage="{ row }">
        <t-tag :theme="stageTheme(row.stage)" variant="light">{{ row.stageName }}</t-tag>
      </template>
      <template #ownerName="{ row }">{{ row.ownerName || '--' }}</template>
      <template #lastFollowTime="{ row }">
        <span class="ops-num">{{ row.lastFollowTime || '--' }}</span>
      </template>
      <template #createTime="{ row }"><span class="ops-num">{{ row.createTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="4">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link theme="primary" @click="handleFollowOpen(row)">跟进</t-link>
          <t-link theme="primary" @click="handleTagsOpen(row)">标签</t-link>
          <t-link theme="primary" @click="handleStageOpen(row)">阶段</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无线索</div>
          <div class="ops-empty-desc">点击「登记咨询」录入第一条意向客户</div>
        </div>
      </template>
    </t-table>

    <!-- 登记抽屉 -->
    <t-drawer :visible="saveVisible" header="登记咨询" size="520px" placement="right" :footer="false" @close="saveVisible = false">
      <t-form ref="saveFormRef" :data="saveForm" :rules="SAVE_RULES" :label-width="80">
        <t-form-item label="客户姓名" name="leadName">
          <t-input v-model="saveForm.leadName" placeholder="必填，如：王女士" class="wt-320" />
        </t-form-item>
        <t-form-item label="联系电话" name="phone">
          <t-input v-model="saveForm.phone" placeholder="必填，11 位手机号" class="wt-320" />
        </t-form-item>
        <t-form-item label="来源渠道" name="source">
          <t-select v-model="saveForm.source" :options="optionList.sources" creatable filterable clearable placeholder="选择或输入新渠道" class="wt-320" />
        </t-form-item>
        <t-form-item label="标签" name="tags">
          <t-select v-model="saveForm.tags" :options="optionList.tags" multiple creatable filterable placeholder="选择或输入新标签" class="wt-320" />
        </t-form-item>
        <t-form-item label="咨询内容" name="content">
          <t-textarea v-model="saveForm.content" :autosize="{ minRows: 3, maxRows: 6 }" placeholder="首条咨询记录，可空" class="wt-320" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-input v-model="saveForm.remark" placeholder="选填" class="wt-320" />
        </t-form-item>
        <t-form-item>
          <t-button theme="primary" :loading="saving" style="margin-right: 8px" @click="handleSaveSubmit">保存</t-button>
          <t-button theme="default" @click="saveVisible = false">取消</t-button>
        </t-form-item>
      </t-form>
    </t-drawer>

    <!-- 详情抽屉 -->
    <t-drawer :visible="detailVisible" header="线索详情" size="640px" placement="right" :footer="false" @close="detailVisible = false">
      <div v-if="detail" class="mb-12">
        <div class="detail-title">{{ detail.lead.leadName }}</div>
        <div class="ops-muted">
          编号 {{ detail.lead.leadNo }} · 当前阶段
          <t-tag :theme="stageTheme(detail.lead.stage)" variant="light" size="small">{{ detail.lead.stageName }}</t-tag>
        </div>
      </div>
      <t-descriptions v-if="detail" :column="2" size="small" bordered class="mb-12">
        <t-descriptions-item label="联系电话">{{ detail.lead.phone }}</t-descriptions-item>
        <t-descriptions-item label="来源渠道">{{ detail.lead.source || '--' }}</t-descriptions-item>
        <t-descriptions-item label="跟进人">{{ detail.lead.ownerName || '--' }}</t-descriptions-item>
        <t-descriptions-item label="最近跟进">{{ detail.lead.lastFollowTime || '--' }}</t-descriptions-item>
        <t-descriptions-item label="标签" :span="2">
          <t-tag v-for="tag in detail.lead.tags || []" :key="tag" variant="light" theme="primary" size="small" class="mr-4">{{ tag }}</t-tag>
          <span v-if="!detail.lead.tags || !detail.lead.tags.length" class="ops-muted">未打标签</span>
        </t-descriptions-item>
        <t-descriptions-item label="备注" :span="2">{{ detail.lead.remark || '--' }}</t-descriptions-item>
      </t-descriptions>

      <div class="sub-title">咨询 / 跟进记录</div>
      <div v-if="detail && detail.consultations && detail.consultations.length" class="timeline">
        <div v-for="c in detail.consultations" :key="c.id" class="timeline-item">
          <div class="timeline-head">
            <t-tag size="small" :theme="c.recordType === 'CONSULT' ? 'success' : 'primary'" variant="light">
              {{ c.recordType === 'CONSULT' ? '咨询登记' : '跟进' }}
            </t-tag>
            <span class="ops-num ops-muted">{{ c.createTime }}</span>
          </div>
          <div class="timeline-body">{{ c.content }}</div>
        </div>
      </div>
      <div v-else class="ops-empty">
        <div class="ops-empty-desc">暂无咨询/跟进记录</div>
      </div>

      <div class="sub-title mt-12">快捷操作</div>
      <t-space v-if="detail">
        <t-button theme="primary" variant="outline" size="small" @click="handleFollowOpen(detail.lead)">写跟进</t-button>
        <t-button theme="primary" variant="outline" size="small" @click="handleTagsOpen(detail.lead)">打标签</t-button>
        <t-button theme="warning" variant="outline" size="small" @click="handleStageOpen(detail.lead)">推进阶段</t-button>
      </t-space>
    </t-drawer>

    <!-- 跟进弹窗 -->
    <t-dialog v-model:visible="followVisible" header="线索跟进" width="520px" @confirm="handleFollowConfirm">
      <t-form :data="followForm" :label-width="80">
        <t-form-item label="沟通渠道">
          <t-input v-model="followForm.channel" placeholder="选填，如：电话/微信" class="wt-320" />
        </t-form-item>
        <t-form-item label="跟进正文">
          <t-textarea v-model="followForm.content" :autosize="{ minRows: 3, maxRows: 6 }" placeholder="选填；新线索首次跟进将自动推进到「已联系」" class="wt-320" />
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 标签弹窗 -->
    <t-dialog v-model:visible="tagsVisible" header="线索标签（全量覆盖）" width="520px" @confirm="handleTagsConfirm">
      <t-select v-model="tagsForm.tags" :options="optionList.tags" multiple creatable filterable placeholder="选择或输入新标签" class="wt-320" />
    </t-dialog>

    <!-- 阶段弹窗 -->
    <t-dialog v-model:visible="stageVisible" header="线索阶段变更" width="480px" @confirm="handleStageConfirm">
      <t-alert theme="warning" class="mb-8">
        <template #message>仅允许沿漏斗前进（可跳一级），「已关闭」为终态；非法迁移将被拒绝。当前阶段：<b>{{ activeStageName }}</b></template>
      </t-alert>
      <t-select v-model="stageForm.stage" :options="STAGE_OPTIONS" placeholder="选择目标阶段" class="wt-240" />
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  changeLeadStage,
  followUpLead,
  getLeadExportData,
  getLeadFunnel,
  getLeadInfo,
  getLeadOptions,
  getLeadPage,
  saveLead,
  updateLeadTags
} from '@/api/marketing'
import { download } from '@/utils/index'

const STAGE_OPTIONS = [
  { value: 0, label: '新线索' },
  { value: 1, label: '已联系' },
  { value: 2, label: '意向' },
  { value: 3, label: '到访' },
  { value: 4, label: '转化' },
  { value: 5, label: '已关闭' }
]
const STAGE_NAME: Record<number, string> = Object.fromEntries(STAGE_OPTIONS.map((i) => [i.value, i.label]))

const COLUMNS = [
  { colKey: 'leadName', title: '客户 / 编号', width: 180 },
  { colKey: 'phone', title: '手机号(脱敏)', width: 130 },
  { colKey: 'source', title: '来源', width: 90 },
  { colKey: 'tags', title: '标签', minWidth: 160 },
  { colKey: 'stage', title: '阶段', width: 100 },
  { colKey: 'ownerName', title: '跟进人', width: 100 },
  { colKey: 'lastFollowTime', title: '最近跟进', width: 160 },
  { colKey: 'createTime', title: '创建时间', width: 160 },
  { colKey: 'op', title: '操作', width: 210, fixed: 'right' }
]

const SAVE_RULES = {
  leadName: [{ required: true, message: '请填写客户姓名' }],
  phone: [{ required: true, message: '请填写联系电话' }]
}

const optionList = reactive<{ sources: string[]; tags: string[] }>({ sources: [], tags: [] })
const funnel = reactive<{ totalCount: number; convertedCount: number; overallRate: string | null; stageCounts: any[]; conversions: any[] }>({
  totalCount: 0,
  convertedCount: 0,
  overallRate: null,
  stageCounts: [],
  conversions: []
})

const query = reactive<Record<string, any>>({ stage: '', source: '', keyword: '', startTime: '', endTime: '' })
const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const saveVisible = ref(false)
const saving = ref(false)
const saveFormRef = ref<any>(null)
const saveForm = reactive<Record<string, any>>({ leadName: '', phone: '', source: '', tags: [], content: '', remark: '' })

const detailVisible = ref(false)
const detail = ref<any>(null)

const followVisible = ref(false)
const activeLeadId = ref<number | string | null>(null)
const followForm = reactive<Record<string, any>>({ channel: '', content: '' })

const tagsVisible = ref(false)
const tagsForm = reactive<Record<string, any>>({ tags: [] })

const stageVisible = ref(false)
const stageForm = reactive<Record<string, any>>({ stage: undefined })
const activeStageName = ref('')

const stageTheme = (stage?: number) => {
  if (stage === 4) return 'success'
  if (stage === 5) return 'default'
  if (stage === 3) return 'warning'
  return 'primary'
}

const loadOptions = async () => {
  try {
    const res: any = await getLeadOptions()
    const data = res?.data || {}
    optionList.sources = data.sources || []
    optionList.tags = data.tags || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '字典加载失败')
  }
}

const loadFunnel = async () => {
  try {
    const res: any = await getLeadFunnel()
    const data = res?.data || {}
    funnel.totalCount = Number(data.totalCount || 0)
    funnel.convertedCount = Number(data.convertedCount || 0)
    funnel.overallRate = data.overallRate ?? null
    funnel.stageCounts = data.stageCounts || []
    funnel.conversions = data.conversions || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '漏斗统计加载失败')
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const params: Record<string, any> = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      stage: query.stage === '' ? undefined : query.stage,
      source: query.source || undefined,
      keyword: query.keyword || undefined
    }
    if (query.startTime) params.startTime = `${query.startTime} 00:00:00`
    if (query.endTime) params.endTime = `${query.endTime} 23:59:59`
    const res: any = await getLeadPage(params)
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
  query.stage = ''
  query.source = ''
  query.keyword = ''
  query.startTime = ''
  query.endTime = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

// ---------- 登记 ----------
const resetSaveForm = () => {
  saveForm.leadName = ''
  saveForm.phone = ''
  saveForm.source = ''
  saveForm.tags = []
  saveForm.content = ''
  saveForm.remark = ''
}

const handleAdd = () => {
  resetSaveForm()
  saveVisible.value = true
}

const handleSaveSubmit = async () => {
  const validate = await saveFormRef.value?.validate()
  if (validate !== true) return
  saving.value = true
  try {
    const res: any = await saveLead({
      leadName: saveForm.leadName,
      phone: saveForm.phone,
      source: saveForm.source || undefined,
      tags: saveForm.tags || [],
      content: saveForm.content || undefined,
      remark: saveForm.remark || undefined
    })
    if (res?.data?.duplicate) {
      MessagePlugin.warning(res?.data?.message || '疑似重复线索')
    } else {
      MessagePlugin.success('登记成功')
    }
    saveVisible.value = false
    loadList()
    loadFunnel()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '登记失败')
  } finally {
    saving.value = false
  }
}

// ---------- 详情 ----------
const handleDetail = async (row: any) => {
  try {
    const res: any = await getLeadInfo(row.id)
    detail.value = res?.data || null
    detailVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '详情加载失败')
  }
}

// ---------- 跟进 ----------
const handleFollowOpen = (row: any) => {
  activeLeadId.value = row.id
  followForm.channel = ''
  followForm.content = ''
  followVisible.value = true
}

const handleFollowConfirm = async () => {
  if (!activeLeadId.value) return
  try {
    await followUpLead(activeLeadId.value, {
      channel: followForm.channel || undefined,
      content: followForm.content || undefined
    })
    MessagePlugin.success('已记录跟进')
    followVisible.value = false
    if (detailVisible.value) {
      const res: any = await getLeadInfo(activeLeadId.value)
      detail.value = res?.data || detail.value
    }
    loadList()
    loadFunnel()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '跟进失败')
  }
}

// ---------- 标签 ----------
const handleTagsOpen = async (row: any) => {
  activeLeadId.value = row.id
  tagsForm.tags = [...(row.tags || [])]
  tagsVisible.value = true
}

const handleTagsConfirm = async () => {
  if (!activeLeadId.value) return
  try {
    await updateLeadTags(activeLeadId.value, { tags: tagsForm.tags || [] })
    MessagePlugin.success('标签已更新')
    tagsVisible.value = false
    if (detailVisible.value) {
      const res: any = await getLeadInfo(activeLeadId.value)
      detail.value = res?.data || detail.value
    }
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '标签更新失败')
  }
}

// ---------- 阶段 ----------
const handleStageOpen = (row: any) => {
  activeLeadId.value = row.id
  stageForm.stage = undefined
  activeStageName.value = STAGE_NAME[row.stage] || '--'
  stageVisible.value = true
}

const handleStageConfirm = async () => {
  if (!activeLeadId.value) return
  if (stageForm.stage === undefined || stageForm.stage === null) {
    MessagePlugin.warning('请选择目标阶段')
    return
  }
  try {
    await changeLeadStage(activeLeadId.value, { stage: stageForm.stage })
    MessagePlugin.success('阶段已变更')
    stageVisible.value = false
    if (detailVisible.value) {
      const res: any = await getLeadInfo(activeLeadId.value)
      detail.value = res?.data || detail.value
    }
    loadList()
    loadFunnel()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '阶段变更失败')
  }
}

// ---------- 导出 ----------
const csvCell = (value?: string) => {
  const v = value == null ? '' : String(value).replace(/"/g, '""')
  return /[",\n\r]/.test(v) ? `"${v}"` : v
}

const handleExport = async () => {
  try {
    const params: Record<string, any> = {
      stage: query.stage === '' ? undefined : query.stage,
      source: query.source || undefined,
      keyword: query.keyword || undefined
    }
    if (query.startTime) params.startTime = `${query.startTime} 00:00:00`
    if (query.endTime) params.endTime = `${query.endTime} 23:59:59`
    const res: any = await getLeadExportData(params)
    const rows: any[] = res?.data || []
    if (!rows.length) {
      MessagePlugin.warning('当前筛选条件下没有可导出的线索')
      return
    }
    const lines = ['线索编号,姓名,手机号,来源,阶段,标签,跟进人,最近跟进时间,创建时间']
    for (const item of rows) {
      lines.push([
        csvCell(item.leadNo),
        csvCell(item.leadName),
        csvCell(item.phone),
        csvCell(item.source),
        csvCell(item.stageName),
        csvCell((item.tags || []).join('/')),
        csvCell(item.ownerName),
        csvCell(item.lastFollowTime || ''),
        csvCell(item.createTime || '')
      ].join(','))
    }
    // UTF-8 BOM，便于 Excel 直接打开中文
    download('﻿' + lines.join('\r\n'), 'text/csv', `leads_${Date.now()}.csv`)
    MessagePlugin.success(`已导出 ${rows.length} 条（手机号已脱敏，操作已留痕）`)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '导出失败')
  }
}

onMounted(() => {
  loadOptions()
  loadFunnel()
  loadList()
})
</script>

<style scoped>
.funnel-cell {
  border: 1px solid var(--td-border-level-1-color, #e7e7e7);
  border-radius: 6px;
  padding: 10px 12px;
}
.funnel-name {
  font-size: 13px;
  color: var(--td-text-color-secondary, #666);
}
.funnel-count {
  font-size: 22px;
  margin-top: 4px;
}
.funnel-total {
  background: var(--td-brand-light-focus, #f0f6ff);
}
.rate-item {
  margin-right: 16px;
}
.detail-title {
  font-size: 16px;
  font-weight: 600;
}
.timeline-item {
  padding: 8px 0;
  border-bottom: 1px dashed var(--td-border-level-1-color, #eee);
}
.timeline-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.timeline-body {
  margin-top: 4px;
  white-space: pre-wrap;
}
.mr-4 {
  margin-right: 4px;
}
.mt-8 {
  margin-top: 8px;
}
.mt-12 {
  margin-top: 12px;
}
.mb-8 {
  margin-bottom: 8px;
}
.mb-12 {
  margin-bottom: 12px;
}
</style>
