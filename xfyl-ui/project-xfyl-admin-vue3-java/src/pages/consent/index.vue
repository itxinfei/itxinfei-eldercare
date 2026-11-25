<!-- 个人信息授权 · 授权管理（FR-3.28.01 / 14.5.106） -->
<template>
  <div class="ops-scope min-h bg-wt consent-page">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">授权管理</div>
        <div class="ops-page-desc">
          健康数据单独同意与撤回：按用途逐项授权、实时生效、全程留痕（口径待法务确认）
        </div>
      </div>
      <t-button theme="primary" @click="handleGrant">新增授权</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="老人">
          <t-select
            v-model="query.elderId"
            placeholder="全部"
            clearable
            filterable
            class="wt-180"
          >
            <t-option
              v-for="item in elderOptions"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="用途">
          <t-select
            v-model="query.purpose"
            placeholder="全部"
            clearable
            class="wt-160"
          >
            <t-option
              v-for="item in PURPOSE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select
            v-model="query.status"
            placeholder="全部"
            clearable
            class="wt-140"
          >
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
      <template #elderId="{ row }">
        <span>{{ elderName(row.elderId) }}</span>
        <span class="ops-num ml-4">{{ row.elderId }}</span>
      </template>
      <template #subjectType="{ row }">
        <t-tag variant="light" :theme="SUBJECT_THEME[row.subjectType] || 'default'">
          {{ SUBJECT_LABEL[row.subjectType] || row.subjectType || '--' }}
        </t-tag>
      </template>
      <template #purpose="{ row }">
        <t-tag variant="light" theme="primary">
          {{ PURPOSE_LABEL[row.purpose] || row.purpose || '--' }}
        </t-tag>
      </template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ STATUS_LABEL[row.status] ?? '--' }}
        </t-tag>
      </template>
      <template #grantTime="{ row }">
        <span class="ops-num">{{ row.grantTime || '--' }}</span>
      </template>
      <template #withdrawTime="{ row }">
        <span class="ops-num">{{ row.withdrawTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleGrant(row)">授权</t-link>
          <t-link theme="danger" @click="handleWithdraw(row)">撤回</t-link>
          <t-link theme="primary" @click="handleHistory(row)">历史</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无授权记录</div>
          <div class="ops-empty-desc">
            老人 / 家属完成单独同意后在此展示；未取得同意时健康数据不予采集与展示
          </div>
        </div>
      </template>
    </t-table>

    <!-- 授权 / 撤回抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="460px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ drawerMode === 'grant' ? '单独同意授权' : '撤回授权' }}</div>
        <div class="drawer-sub">
          {{ drawerMode === 'grant' ? '按用途逐项同意，生成新版本授权书记录' : '撤回后立即停止该用途的新数据采集与展示' }}
        </div>
      </div>

      <t-form ref="formRef" :data="form" :rules="rules" :label-width="88" @submit="onSubmit">
        <t-form-item label="老人" name="elderId">
          <t-select
            v-model="form.elderId"
            placeholder="请选择老人"
            filterable
            class="wt-300"
            :disabled="!!form.id"
          >
            <t-option
              v-for="item in elderOptions"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="用途" name="purpose">
          <t-select v-model="form.purpose" placeholder="请选择用途" class="wt-300">
            <t-option
              v-for="item in PURPOSE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
          <div v-if="form.purpose" class="field-help">
            最小必要范围：{{ PURPOSE_SCOPE[form.purpose] || '--' }}
          </div>
        </t-form-item>
        <t-form-item v-if="drawerMode === 'grant'" label="授权书版本" name="consentVersion">
          <t-input
            v-model="form.consentVersion"
            placeholder="留空使用默认版本 v1.0"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item v-if="drawerMode === 'withdraw'" label="撤回原因" name="reason">
          <t-textarea
            v-model="form.reason"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="请填写撤回原因（留痕）"
            class="wt-300"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">
            {{ drawerMode === 'grant' ? '确认授权' : '确认撤回' }}
          </t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 留痕抽屉 -->
    <t-drawer
      :visible="historyVisible"
      :header="false"
      :footer="false"
      size="560px"
      placement="right"
      @close="historyVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">授权留痕</div>
        <div class="drawer-sub">{{ historyElderLabel }} · {{ historyPurposeLabel }}</div>
      </div>
      <t-table :data="historyList" :columns="HISTORY_COLUMNS" row-key="id" size="small">
        <template #action="{ row }">
          <t-tag variant="light" :theme="ACTION_THEME[row.action] || 'default'">
            {{ ACTION_LABEL[row.action] || row.action }}
          </t-tag>
        </template>
        <template #status="{ row }">
          <span v-if="row.beforeStatus !== null && row.beforeStatus !== undefined">
            {{ STATUS_LABEL[row.beforeStatus] ?? row.beforeStatus }} →
            {{ STATUS_LABEL[row.afterStatus] ?? row.afterStatus }}
          </span>
          <span v-else>--</span>
        </template>
        <template #operateTime="{ row }">
          <span class="ops-num">{{ row.operateTime }}</span>
        </template>
      </t-table>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getConsentPage,
  getConsentHistory,
  grantConsent,
  withdrawConsent
} from '@/api/consent'
import { getOldManList } from '@/api/oldMan'

const PURPOSE_OPTIONS = [
  { value: 'VITAL_SIGNS', label: '体征监测' },
  { value: 'HEALTH_WEEKLY', label: '健康周报' },
  { value: 'AI_HEALTH_REPORT', label: 'AI健康报告' }
]
const PURPOSE_LABEL: Record<string, string> = Object.fromEntries(
  PURPOSE_OPTIONS.map((i) => [i.value, i.label])
)
const PURPOSE_SCOPE: Record<string, string> = {
  VITAL_SIGNS: 'device_data.data_value / alarm_time / function_name',
  HEALTH_WEEKLY: '按周聚合结果（不含逐条原始值）',
  AI_HEALTH_REPORT: '评估结论 + 必要体征摘要'
}
const STATUS_OPTIONS = [
  { value: 1, label: '已同意' },
  { value: 2, label: '已撤回' },
  { value: 3, label: '已过期' },
  { value: 0, label: '未授权' }
]
const STATUS_LABEL: Record<number, string> = {
  0: '未授权',
  1: '已同意',
  2: '已撤回',
  3: '已过期'
}
const STATUS_THEME: Record<number, string> = {
  0: 'default',
  1: 'success',
  2: 'warning',
  3: 'default'
}
const SUBJECT_LABEL: Record<string, string> = {
  self: '本人',
  agent: '法定代理人',
  family: '家属',
  admin: '管理端代操作'
}
const SUBJECT_THEME: Record<string, string> = {
  self: 'primary',
  agent: 'warning',
  family: 'success',
  admin: 'default'
}
const ACTION_LABEL: Record<string, string> = {
  grant: '授权',
  re_grant: '重新授权',
  withdraw: '撤回',
  expire: '过期'
}
const ACTION_THEME: Record<string, string> = {
  grant: 'success',
  re_grant: 'success',
  withdraw: 'warning',
  expire: 'default'
}

const COLUMNS = [
  { colKey: 'elderId', title: '老人', width: 160 },
  { colKey: 'subjectType', title: '授权主体', width: 130 },
  { colKey: 'subjectId', title: '主体 id', width: 90 },
  { colKey: 'purpose', title: '用途', width: 120 },
  { colKey: 'consentVersion', title: '授权书版本', width: 110 },
  { colKey: 'status', title: '状态', width: 100 },
  { colKey: 'grantTime', title: '最近同意时间', width: 160 },
  { colKey: 'withdrawTime', title: '最近撤回时间', width: 160 },
  { colKey: 'op', title: '操作', width: 180, fixed: 'right' }
]

const HISTORY_COLUMNS = [
  { colKey: 'action', title: '动作', width: 100 },
  { colKey: 'operator', title: '操作人', width: 120 },
  { colKey: 'operateTime', title: '时间', width: 160 },
  { colKey: 'status', title: '状态迁移', width: 140 },
  { colKey: 'reason', title: '原因' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const elderOptions = ref<any[]>([])

const query = reactive<Record<string, any>>({
  elderId: undefined,
  purpose: '',
  status: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const drawerVisible = ref(false)
const drawerMode = ref<'grant' | 'withdraw'>('grant')
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  elderId: undefined,
  purpose: '',
  consentVersion: '',
  reason: ''
})

const historyVisible = ref(false)
const historyList = ref<any[]>([])
const historyElderLabel = ref('')
const historyPurposeLabel = ref('')

const rules = {
  elderId: [{ required: true, message: '请选择老人', trigger: 'change' }],
  purpose: [{ required: true, message: '请选择用途', trigger: 'change' }]
}

const elderName = (id: number | string) => {
  const hit = elderOptions.value.find((i: any) => String(i.id) === String(id))
  return hit?.name || '老人'
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getConsentPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      elderId: query.elderId || undefined,
      purpose: query.purpose || undefined,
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
  query.elderId = undefined
  query.purpose = ''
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
  form.elderId = undefined
  form.purpose = ''
  form.consentVersion = ''
  form.reason = ''
}

const handleGrant = (row?: any) => {
  drawerMode.value = 'grant'
  resetForm()
  if (row?.id) {
    form.id = row.id
    form.elderId = row.elderId
    form.purpose = row.purpose
  }
  drawerVisible.value = true
}

const handleWithdraw = (row: any) => {
  drawerMode.value = 'withdraw'
  resetForm()
  form.id = row.id
  form.elderId = row.elderId
  form.purpose = row.purpose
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
      elderId: form.elderId,
      purpose: form.purpose
    }
    if (drawerMode.value === 'grant') {
      payload.consentVersion = form.consentVersion || undefined
      await grantConsent(payload)
      MessagePlugin.success('已授权 · 立即生效')
    } else {
      payload.reason = form.reason
      await withdrawConsent(payload)
      MessagePlugin.success('已撤回 · 立即生效')
    }
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
  } finally {
    saving.value = false
  }
}

const handleHistory = async (row: any) => {
  historyElderLabel.value = elderName(row.elderId)
  historyPurposeLabel.value = PURPOSE_LABEL[row.purpose] || row.purpose
  historyVisible.value = true
  try {
    const res: any = await getConsentHistory(row.id)
    historyList.value = res?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询留痕失败')
  }
}

onMounted(async () => {
  try {
    const res: any = await getOldManList()
    const data = res?.data || {}
    elderOptions.value = data?.records || data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取老人列表失败')
  }
  loadList()
})
</script>

<style lang="less" scoped>
.consent-page {
  .ml-4 {
    margin-left: 4px;
  }
}
</style>
