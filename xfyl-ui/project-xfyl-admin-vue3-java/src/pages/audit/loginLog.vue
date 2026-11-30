<!-- 系统监控 · 登录日志（FR-3.22.02 / 14.5.93，追加只读，事件枚举建议值待 Q-179） -->
<template>
  <div class="ops-scope min-h bg-wt audit-login">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">登录日志</div>
        <div class="ops-page-desc">登录认证事件留痕：成功 / 失败 / 登出，含账号、IP、终端与失败原因</div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="账号">
          <t-input v-model="query.username" placeholder="登录账号" clearable class="wt-160" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="事件">
          <t-select v-model="query.eventType" placeholder="全部" clearable class="wt-140">
            <t-option
              v-for="item in EVENT_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="时间范围">
          <t-date-picker v-model="query.startTime" type="date" placeholder="开始日期" clearable class="wt-160" />
          <span class="ops-sep">~</span>
          <t-date-picker v-model="query.endTime" type="date" placeholder="结束日期" clearable class="wt-160" />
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
        <t-tag :theme="EVENT_THEME[row.eventType] || 'default'" variant="light">
          {{ EVENT_LABEL[row.eventType] || '未知' }}
        </t-tag>
      </template>
      <template #userAgent="{ row }">
        <span class="ops-ua" :title="row.userAgent">{{ shortUa(row.userAgent) }}</span>
      </template>
      <template #loginTime="{ row }">
        <span class="ops-num">{{ row.loginTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无登录日志</div>
          <div class="ops-empty-desc">登录成功 / 失败 / 登出发生后自动记录</div>
        </div>
      </template>
    </t-table>

    <!-- 详情抽屉 -->
    <t-drawer :visible="drawerVisible" header="登录日志详情" size="560px" placement="right" :footer="false" @close="drawerVisible = false">
      <div class="detail-grid" v-if="detail">
        <div class="detail-item"><span class="label">账号</span><span>{{ detail.username }}</span></div>
        <div class="detail-item"><span class="label">事件</span>
          <t-tag :theme="EVENT_THEME[detail.eventType] || 'default'" variant="light" size="small">
            {{ EVENT_LABEL[detail.eventType] || '未知' }}
          </t-tag>
        </div>
        <div class="detail-item"><span class="label">来源 IP</span><span class="ops-num">{{ detail.ip || '--' }}</span></div>
        <div class="detail-item"><span class="label">时间</span><span class="ops-num">{{ detail.loginTime }}</span></div>
        <div class="detail-item full"><span class="label">终端 UA</span><span class="ops-num">{{ detail.userAgent || '--' }}</span></div>
        <div class="detail-item full" v-if="detail.failReason"><span class="label">失败原因</span><span class="ops-num">{{ detail.failReason }}</span></div>
      </div>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import dayjs from 'dayjs'
import { getLoginLogInfo, getLoginLogPage } from '@/api/audit'

const EVENT_OPTIONS = [
  { value: 0, label: '登录成功' },
  { value: 1, label: '登录失败' },
  { value: 2, label: '登出' }
]

const EVENT_LABEL: Record<number, string> = { 0: '登录成功', 1: '登录失败', 2: '登出' }
const EVENT_THEME: Record<number, string> = { 0: 'success', 1: 'danger', 2: 'warning' }

const COLUMNS = [
  { colKey: 'username', title: '账号', width: 170 },
  { colKey: 'eventType', title: '事件', width: 100 },
  { colKey: 'ip', title: '来源IP', width: 150 },
  { colKey: 'userAgent', title: '终端UA', width: 260, ellipsis: true },
  { colKey: 'failReason', title: '失败原因', width: 200, ellipsis: true },
  { colKey: 'loginTime', title: '时间', width: 170 },
  { colKey: 'op', title: '操作', width: 90, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)

const query = reactive<Record<string, any>>({
  username: '',
  eventType: undefined,
  startTime: undefined,
  endTime: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const drawerVisible = ref(false)
const detail = ref<any>(null)

const buildParams = () => ({
  pageNum: pagination.pageNum,
  pageSize: pagination.pageSize,
  username: query.username || undefined,
  eventType: query.eventType,
  startTime: query.startTime ? `${dayjs(query.startTime).format('YYYY-MM-DD')} 00:00:00` : undefined,
  endTime: query.endTime ? `${dayjs(query.endTime).format('YYYY-MM-DD')} 23:59:59` : undefined
})

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getLoginLogPage(buildParams())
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
  query.username = ''
  query.eventType = undefined
  query.startTime = undefined
  query.endTime = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const shortUa = (ua?: string) => {
  if (!ua) return '--'
  return ua.length > 48 ? `${ua.slice(0, 48)}…` : ua
}

const handleDetail = async (row: any) => {
  try {
    const res: any = await getLoginLogInfo(row.id)
    detail.value = res?.data || row
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询详情失败')
  }
}

onMounted(loadList)
</script>

<style lang="less" scoped>
.ops-sep { margin: 0 8px; color: var(--color-bk9); }
.ops-ua { color: var(--color-font2); font-size: 12px; }
.detail-grid { display: flex; flex-wrap: wrap; gap: 12px 24px; padding: 4px 0 24px; }
.detail-item { display: flex; align-items: flex-start; width: calc(50% - 12px); font-size: 13px; }
.detail-item.full { width: 100%; }
.detail-item .label { width: 80px; flex: none; color: var(--color-font2); }
</style>
