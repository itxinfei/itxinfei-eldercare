<!-- 事故管理 · 事故台账（FR-3.25.01 / 14.5.98 + FR-3.25.02 / 14.5.99；建议值待 Q-191～Q-195 确认） -->
<template>
  <div class="ops-scope min-h bg-wt incident-page">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">事故台账</div>
        <div class="ops-page-desc">登记→上报→处置→复核→结案全程留痕；结案后可责任认定与整改闭环，系统只记录不判定</div>
      </div>
      <t-button theme="primary" @click="handleAdd">登记事故</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="老人姓名 / 地点" clearable class="wt-180" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="事故类型">
          <t-select v-model="query.incidentType" placeholder="全部" clearable class="wt-140">
            <t-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="级别">
          <t-select v-model="query.severity" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in SEVERITY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="发生时间">
          <t-date-range-picker
            v-model="occurRange"
            :placeholder="['开始日期', '结束日期']"
            clearable
          />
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
      <template #elderId="{ row }">{{ row.elderName || '--' }}</template>
      <template #incidentType="{ row }">{{ row.incidentTypeName || row.incidentType }}</template>
      <template #severity="{ row }">
        <t-tag :theme="SEVERITY_THEME[row.severity] || 'default'" variant="light">
          {{ row.severityName || row.severity }}
        </t-tag>
      </template>
      <template #occurTime="{ row }"><span class="ops-num">{{ row.occurTime || '--' }}</span></template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">{{ row.statusName || row.status }}</t-tag>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link v-if="row.status === '0'" theme="success" @click="openAction(row, 'report')">上报</t-link>
          <t-link v-if="row.status === '1'" theme="success" @click="openAction(row, 'handle')">处置</t-link>
          <t-link v-if="row.status === '2'" theme="success" @click="openAction(row, 'review')">复核</t-link>
          <t-link v-if="row.status === '3'" theme="success" @click="openAction(row, 'close')">结案</t-link>
          <t-link v-if="row.status === '0'" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无事故记录</div>
          <div class="ops-empty-desc">点击右上角「登记事故」上报第一起事故</div>
        </div>
      </template>
    </t-table>

    <!-- 登记 / 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="520px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑事故信息' : '登记事故' }}</div>
        <div class="drawer-sub">带 * 为必填；同一老人同一时间同一类型只能登记一次</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="事故对象" name="elderId">
          <t-select v-model="form.elderId" placeholder="请选择老人" filterable class="wt-340">
            <t-option v-for="item in elderOptions" :key="item.id" :label="item.name" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="事故类型" name="incidentType">
          <t-select v-model="form.incidentType" placeholder="请选择" class="wt-340">
            <t-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="级别" name="severity">
          <t-select v-model="form.severity" placeholder="请选择" class="wt-340">
            <t-option v-for="item in SEVERITY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="发生日期" name="occurDate">
          <t-date-picker v-model="form.occurDate" type="date" clearable class="wt-160" />
        </t-form-item>
        <t-form-item label="发生时间" name="occurClock">
          <t-input v-model="form.occurClock" placeholder="HH:mm，如 10:30" class="wt-160" />
        </t-form-item>
        <t-form-item label="发生地点" name="location">
          <t-input v-model="form.location" placeholder="如 3楼活动室" class="wt-340" />
        </t-form-item>
        <t-form-item label="事故经过" name="description">
          <t-textarea v-model="form.description" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填" class="wt-340" />
        </t-form-item>
        <t-form-item label="附件URL" name="evidenceUrls">
          <t-input v-model="form.evidenceUrls" placeholder="多个用英文逗号分隔，选填" class="wt-340" />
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

    <!-- 节点处理意见 -->
    <t-dialog
      v-model:visible="actionVisible"
      :header="actionTitle"
      width="460px"
      @confirm="confirmAction"
    >
      <t-textarea
        v-model="actionOpinion"
        :autosize="{ minRows: 3, maxRows: 6 }"
        placeholder="处理意见（选填，将写入处理留痕）"
      />
    </t-dialog>

    <!-- 详情抽屉 -->
    <t-drawer
      :visible="detailVisible"
      :header="false"
      :footer="false"
      size="760px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">事故详情</div>
        <div class="drawer-sub">全流程留痕；责任与整改仅作记录，不产生处分结论</div>
      </div>
<template v-if="detail">
<div class="detail-section-title">基本信息</div>
<!-- 自绘描述网格：tdesign-vue-next@0.25.0 未提供 Descriptions 组件，不能用 t-descriptions -->
<div class="desc-grid">
<div class="desc-item"><span class="desc-label">老人</span><span class="desc-value">{{ detail.incident?.elderName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">类型</span><span class="desc-value">{{ detail.incident?.incidentTypeName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">级别</span><span class="desc-value">{{ detail.incident?.severityName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">状态</span><span class="desc-value">{{ detail.incident?.statusName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">发生时间</span><span class="desc-value">{{ detail.incident?.occurTime || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">发生地点</span><span class="desc-value">{{ detail.incident?.location || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">上报人</span><span class="desc-value">{{ detail.incident?.reporterName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">结案时间</span><span class="desc-value">{{ detail.incident?.closeTime || '--' }}</span></div>
<div class="desc-item span-2"><span class="desc-label">事故经过</span><span class="desc-value">{{ detail.incident?.description || '--' }}</span></div>
<div class="desc-item span-2"><span class="desc-label">备注</span><span class="desc-value">{{ detail.incident?.remark || '--' }}</span></div>
</div>

        <div class="detail-section-title">处理留痕</div>
        <div v-if="detail.handles?.length" class="handle-list">
          <div v-for="h in detail.handles" :key="h.id" class="handle-row">
            <span class="handle-node">{{ h.nodeName }}</span>
            <span class="handle-opinion">{{ h.opinion || '—' }}</span>
            <span class="handle-meta">{{ h.handlerName || '--' }} · {{ h.createTime }}</span>
          </div>
        </div>
        <div v-else class="detail-empty">暂无处理留痕</div>

        <div class="detail-section-title">
          责任认定与整改
          <t-tag v-if="detail.accountability" :theme="LOOP_THEME[detail.accountability.closedLoopStatus] || 'default'" variant="light" size="small">
            {{ detail.accountability.closedLoopStatusName || '待整改' }}
          </t-tag>
        </div>

        <!-- 未认定：已结案才显示认定表单 -->
        <div v-if="!detail.accountability && detail.incident?.status === '4'" class="acc-form">
          <t-form ref="accFormRef" :data="accForm" :rules="accRules" :label-width="80" @submit="onSubmitAccountability">
            <t-form-item label="主体类型" name="liablePartyType">
              <t-select v-model="accForm.liablePartyType" placeholder="请选择" class="wt-240">
                <t-option v-for="item in LIABLE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </t-select>
            </t-form-item>
            <t-form-item label="主体ID" name="liablePartyId">
              <t-input-number v-model="accForm.liablePartyId" :min="0" theme="normal" placeholder="按类型指向用户/岗位/部门，选填" class="wt-240" />
            </t-form-item>
            <t-form-item label="认定说明" name="accountability">
              <t-textarea v-model="accForm.accountability" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="仅作记录，不代表处分依据" class="wt-240" />
            </t-form-item>
            <t-form-item label="备注" name="remark">
              <t-input v-model="accForm.remark" placeholder="选填" class="wt-240" />
            </t-form-item>
            <div class="drawer-footer">
              <t-button theme="primary" type="submit" :loading="accSaving">提交认定</t-button>
            </div>
          </t-form>
        </div>
        <div v-else-if="!detail.accountability" class="detail-empty">尚未责任认定（事故未结案不可认定）</div>

        <!-- 已认定 -->
<div v-if="detail.accountability" class="acc-box">
<!-- 自绘描述网格：tdesign-vue-next@0.25.0 未提供 Descriptions 组件，不能用 t-descriptions -->
<div class="desc-grid">
<div class="desc-item"><span class="desc-label">主体类型</span><span class="desc-value">{{ detail.accountability.liablePartyTypeName || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">主体ID</span><span class="desc-value">{{ detail.accountability.liablePartyId ?? '--' }}</span></div>
<div class="desc-item span-2"><span class="desc-label">认定说明</span><span class="desc-value">{{ detail.accountability.accountability || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">闭环时间</span><span class="desc-value">{{ detail.accountability.closeTime || '--' }}</span></div>
<div class="desc-item"><span class="desc-label">闭环确认人</span><span class="desc-value">{{ detail.accountability.closerName || '--' }}</span></div>
</div>

          <div class="rect-head">
            <span class="rect-title">整改措施</span>
            <t-button v-if="detail.accountability.closedLoopStatus !== '2'" size="small" @click="openRect(null)">添加整改</t-button>
          </div>
          <t-table
            :data="detail.accountability.rectifications || []"
            :columns="RECT_COLUMNS"
            row-key="id"
            size="small"
            :pagination="false"
          >
            <template #status="{ row }">
              <t-tag :theme="RECT_STATUS_THEME[row.status] || 'default'" variant="light">{{ row.statusName || row.status }}</t-tag>
            </template>
            <template #overdue="{ row }">
              <t-tag v-if="row.overdue" theme="danger" variant="light">已超期</t-tag>
              <span v-else>—</span>
            </template>
            <template #op="{ row }">
              <t-link v-if="detail.accountability.closedLoopStatus !== '2'" theme="primary" @click="openRect(row)">更新状态</t-link>
              <span v-else>—</span>
            </template>
          </t-table>

          <div class="drawer-footer">
            <t-button
              v-if="detail.accountability.closedLoopStatus !== '2'"
              theme="success"
              :loading="loopLoading"
              @click="handleCloseLoop"
            >闭环确认</t-button>
            <span v-else class="loop-done">该事故已闭环归档</span>
          </div>
        </div>
      </template>
    </t-drawer>

    <!-- 整改编辑 -->
    <t-dialog v-model:visible="rectVisible" :header="rectForm.id ? '更新整改措施' : '添加整改措施'" width="520px" @confirm="onSubmitRect">
      <t-form ref="rectFormRef" :data="rectForm" :rules="rectRules" :label-width="88">
        <t-form-item label="整改措施" name="rectification">
          <t-textarea v-model="rectForm.rectification" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="整改措施正文" />
        </t-form-item>
        <t-form-item label="整改期限" name="dueDate">
          <t-date-picker v-model="rectForm.dueDate" type="date" clearable />
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-select v-model="rectForm.status" placeholder="请选择">
            <t-option v-for="item in RECT_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      body="确定删除该事故及其处理/责任/整改记录吗？"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getOldManList } from '@/api/oldMan'
import { getDictData } from '@/api/hr'
import {
  closeIncident,
  closeIncidentLoop,
  getIncidentInfo,
  getIncidentPage,
  handleIncident,
  removeIncident,
  reportIncident,
  reviewIncident,
  saveAccountability,
  saveIncident,
  saveRectification,
  updateIncident,
  updateRectification
} from '@/api/incident'

const TYPE_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const SEVERITY_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const STATUS_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const LIABLE_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const LOOP_OPTIONS = ref<Array<{ value: string; label: string }>>([])
const RECT_STATUS_OPTIONS = ref<Array<{ value: string; label: string }>>([])

const SEVERITY_THEME: Record<string, string> = { '1': 'primary', '2': 'warning', '3': 'danger' }
const STATUS_THEME: Record<string, string> = {
  '0': 'default',
  '1': 'primary',
  '2': 'warning',
  '3': 'warning',
  '4': 'success'
}
const LOOP_THEME: Record<string, string> = { '0': 'default', '1': 'warning', '2': 'success' }
const RECT_STATUS_THEME: Record<string, string> = { '0': 'default', '1': 'warning', '2': 'success' }

const ACTION_MAP: Record<string, { title: string; fn: (id: number | string, opinion?: string) => Promise<any> }> = {
  report: { title: '事故上报', fn: reportIncident },
  handle: { title: '事故处置', fn: handleIncident },
  review: { title: '事故复核', fn: reviewIncident },
  close: { title: '事故结案', fn: closeIncident }
}

const COLUMNS = [
  { colKey: 'elderId', title: '老人', width: 110 },
  { colKey: 'incidentType', title: '类型', width: 100 },
  { colKey: 'severity', title: '级别', width: 80 },
  { colKey: 'occurTime', title: '发生时间', width: 170 },
  { colKey: 'location', title: '地点', minWidth: 140 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'reporterName', title: '上报人', width: 110 },
  { colKey: 'op', title: '操作', width: 240, fixed: 'right' }
]

const RECT_COLUMNS = [
  { colKey: 'rectification', title: '整改措施', minWidth: 200 },
  { colKey: 'dueDate', title: '期限', width: 110 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'overdue', title: '预警', width: 90 },
  { colKey: 'op', title: '操作', width: 100 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const formRef = ref<any>(null)
const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)

const elderOptions = ref<any[]>([])
const query = reactive<Record<string, any>>({
  keyword: '',
  incidentType: undefined,
  severity: undefined,
  status: undefined
})
const occurRange = ref<string[]>([])
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const form = reactive<Record<string, any>>({
  id: undefined,
  elderId: undefined,
  incidentType: undefined,
  severity: '1',
  occurDate: undefined,
  occurClock: '',
  location: '',
  description: '',
  evidenceUrls: '',
  remark: ''
})
const rules = {
  elderId: [{ required: true, message: '请选择事故对象', trigger: 'change' }],
  incidentType: [{ required: true, message: '请选择事故类型', trigger: 'change' }],
  severity: [{ required: true, message: '请选择级别', trigger: 'change' }],
  occurDate: [{ required: true, message: '请选择发生日期', trigger: 'change' }],
  occurClock: [{ required: true, message: '请输入发生时间', trigger: 'blur' }]
}

// 节点推进
const actionVisible = ref(false)
const actionTitle = ref('')
const actionOpinion = ref('')
const actionLoading = ref(false)
const actionTarget = ref<{ id: number | string; key: string } | null>(null)

// 详情
const detailVisible = ref(false)
const detail = ref<any>(null)
const accFormRef = ref<any>(null)
const accSaving = ref(false)
const loopLoading = ref(false)
const accForm = reactive<Record<string, any>>({
  liablePartyType: undefined,
  liablePartyId: undefined,
  accountability: '',
  remark: ''
})
const accRules = {
  liablePartyType: [{ required: true, message: '请选择责任主体类型', trigger: 'change' }],
  accountability: [{ required: true, message: '请填写认定说明', trigger: 'blur' }]
}

// 整改
const rectVisible = ref(false)
const rectFormRef = ref<any>(null)
const rectSaving = ref(false)
const rectForm = reactive<Record<string, any>>({
  id: undefined,
  incidentId: undefined,
  rectification: '',
  dueDate: undefined,
  status: '0'
})
const rectRules = {
  rectification: [{ required: true, message: '请填写整改措施', trigger: 'blur' }]
}

const loadOptions = async () => {
  try {
    const [typeRes, severityRes, statusRes, liableRes, loopRes, rectRes, elderRes]: any[] = await Promise.all([
      getDictData('incident_type'),
      getDictData('incident_severity'),
      getDictData('incident_status'),
      getDictData('incident_liable_party'),
      getDictData('liability_loop_status'),
      getDictData('rectification_status'),
      getOldManList()
    ])
    ;(TYPE_OPTIONS as any).value = (typeRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    ;(SEVERITY_OPTIONS as any).value = (severityRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    ;(STATUS_OPTIONS as any).value = (statusRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    ;(LIABLE_OPTIONS as any).value = (liableRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    ;(LOOP_OPTIONS as any).value = (loopRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    ;(RECT_STATUS_OPTIONS as any).value = (rectRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    const data = elderRes?.data || {}
    elderOptions.value = data?.records || data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '基础数据加载失败')
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getIncidentPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      incidentType: query.incidentType,
      severity: query.severity,
      status: query.status,
      occurStart: occurRange.value?.[0] ? `${occurRange.value[0]} 00:00:00` : undefined,
      occurEnd: occurRange.value?.[1] ? `${occurRange.value[1]} 23:59:59` : undefined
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
  query.incidentType = undefined
  query.severity = undefined
  query.status = undefined
  occurRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.elderId = undefined
  form.incidentType = undefined
  form.severity = '1'
  form.occurDate = undefined
  form.occurClock = ''
  form.location = ''
  form.description = ''
  form.evidenceUrls = ''
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  resetForm()
  try {
    const res: any = await getIncidentInfo(row.id)
    const data = res?.data?.incident || {}
    form.id = data.id
    form.elderId = data.elderId
    form.incidentType = data.incidentType
    form.severity = data.severity || '1'
    form.occurDate = data.occurTime ? String(data.occurTime).slice(0, 10) : undefined
    form.occurClock = data.occurTime ? String(data.occurTime).slice(11, 16) : ''
    form.location = data.location || ''
    form.description = data.description || ''
    form.evidenceUrls = data.evidenceUrls || ''
    form.remark = data.remark || ''
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取事故详情失败')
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
      elderId: form.elderId,
      incidentType: form.incidentType,
      severity: form.severity,
      occurTime: `${form.occurDate} ${form.occurClock}`,
      location: form.location || undefined,
      description: form.description || undefined,
      evidenceUrls: form.evidenceUrls ? form.evidenceUrls.split(',').map((s: string) => s.trim()).filter(Boolean) : undefined,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await updateIncident(payload)
      MessagePlugin.success('已保存')
    } else {
      await saveIncident(payload)
      MessagePlugin.success('已登记')
    }
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const openAction = (row: any, key: string) => {
  actionTarget.value = { id: row.id, key }
  actionTitle.value = ACTION_MAP[key].title
  actionOpinion.value = ''
  actionVisible.value = true
}

const confirmAction = async () => {
  if (!actionTarget.value) {
    return
  }
  actionLoading.value = true
  try {
    await ACTION_MAP[actionTarget.value.key].fn(actionTarget.value.id, actionOpinion.value || undefined)
    MessagePlugin.success('操作成功')
    actionVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
  } finally {
    actionLoading.value = false
  }
}

const handleDetail = async (row: any) => {
  try {
    const res: any = await getIncidentInfo(row.id)
    detail.value = res?.data || null
    detailVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取事故详情失败')
  }
}

const refreshDetail = async () => {
  if (!detail.value?.incident) {
    return
  }
  const res: any = await getIncidentInfo(detail.value.incident.id)
  detail.value = res?.data || null
}

const onSubmitAccountability = async () => {
  const validate = await accFormRef.value?.validate()
  if (validate !== true || !detail.value?.incident) {
    return
  }
  accSaving.value = true
  try {
    await saveAccountability({
      incidentId: detail.value.incident.id,
      liablePartyType: accForm.liablePartyType,
      liablePartyId: accForm.liablePartyId || undefined,
      accountability: accForm.accountability,
      remark: accForm.remark || undefined
    })
    MessagePlugin.success('已认定')
    await refreshDetail()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '认定失败')
  } finally {
    accSaving.value = false
  }
}

const openRect = (row: any) => {
  rectForm.id = row?.id
  rectForm.incidentId = detail.value?.incident?.id
  rectForm.rectification = row?.rectification || ''
  rectForm.dueDate = row?.dueDate || undefined
  rectForm.status = row?.status || '0'
  rectVisible.value = true
}

const onSubmitRect = async () => {
  const validate = await rectFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  rectSaving.value = true
  try {
    const payload: Record<string, unknown> = {
      incidentId: rectForm.incidentId,
      rectification: rectForm.rectification,
      dueDate: rectForm.dueDate || undefined,
      status: rectForm.status
    }
    if (rectForm.id) {
      payload.id = rectForm.id
      await updateRectification(payload)
    } else {
      await saveRectification(payload)
    }
    MessagePlugin.success('已保存')
    rectVisible.value = false
    await refreshDetail()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    rectSaving.value = false
  }
}

const handleCloseLoop = async () => {
  if (!detail.value?.incident) {
    return
  }
  loopLoading.value = true
  try {
    await closeIncidentLoop(detail.value.incident.id)
    MessagePlugin.success('已闭环')
    await refreshDetail()
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '闭环失败')
  } finally {
    loopLoading.value = false
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeIncident([deleteId.value])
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

<style lang="less" scoped>
/* 自绘描述网格：tdesign-vue-next@0.25.0 未提供 Descriptions 组件 */
.desc-grid {
display: grid;
grid-template-columns: repeat(2, minmax(0, 1fr));
overflow: hidden;
border: 1px solid var(--line);
border-radius: var(--radius-sm);

.desc-item {
display: flex;
gap: var(--space-2);
padding: var(--space-2) var(--space-3);
border-bottom: 1px solid var(--line);

&:nth-last-child(-n + 2) {
border-bottom: none;
}

&.span-2 {
grid-column: span 2;
}
}

.desc-label {
flex: 0 0 auto;
color: var(--text-caption);
}

.desc-value {
color: var(--text-body);
word-break: break-all;
}
}

.detail-section-title {
font-weight: 600;
margin: 18px 0 10px;

  &::before {
    content: '';
    display: inline-block;
    width: 3px;
    height: 12px;
    margin-right: 8px;
    background: var(--td-brand-color, #0052d9);
    vertical-align: middle;
  }
}
.handle-list {
  border: 1px solid var(--td-border-level-1-color, #e7e7e7);
  border-radius: 6px;
}
.handle-row {
  display: flex;
  gap: 12px;
  padding: 8px 12px;
  border-bottom: 1px dashed var(--td-border-level-1-color, #e7e7e7);
  font-size: 13px;

  &:last-child {
    border-bottom: none;
  }

  .handle-node {
    flex: 0 0 56px;
    font-weight: 600;
  }

  .handle-opinion {
    flex: 1;
  }

  .handle-meta {
    color: var(--td-text-color-secondary, #888);
  }
}
.detail-empty {
  color: var(--td-text-color-secondary, #888);
  font-size: 13px;
  padding: 8px 0;
}
.acc-form {
  border: 1px dashed var(--td-border-level-1-color, #e7e7e7);
  border-radius: 6px;
  padding: 12px 12px 0;
}
.rect-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 12px 0 8px;

  .rect-title {
    font-weight: 600;
    font-size: 13px;
  }
}
.loop-done {
  color: var(--td-success-color, #00b42a);
  font-size: 13px;
}
</style>
