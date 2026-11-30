<!-- 系统监控 · 操作日志（FR-3.22.01 / 14.5.92，追加只读，口径待业务确认 Q-177/Q-178） -->
<template>
  <div class="ops-scope min-h bg-wt audit-operation">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">操作日志</div>
        <div class="ops-page-desc">业务写操作留痕：谁、何时、哪个模块、对什么数据、前后值快照（脱敏）、结果</div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="模块">
          <t-input v-model="query.module" placeholder="如 物资管理" clearable class="wt-160" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="操作人">
          <t-input v-model="query.operatorName" placeholder="账号/昵称" clearable class="wt-160" @enter="handleSearch" />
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
      <template #result="{ row }">
        <t-tag :theme="row.result === 0 ? 'success' : 'danger'" variant="light">
          {{ row.result === 0 ? '成功' : '失败' }}
        </t-tag>
      </template>
      <template #operateTime="{ row }">
        <span class="ops-num">{{ row.operateTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无操作日志</div>
          <div class="ops-empty-desc">业务写操作发生后自动记录，可在各业务模块触发后回看</div>
        </div>
      </template>
    </t-table>

    <!-- 详情抽屉 -->
    <t-drawer :visible="drawerVisible" header="操作日志详情" size="720px" placement="right" :footer="false" @close="drawerVisible = false">
      <div class="detail-grid" v-if="detail">
        <div class="detail-item"><span class="label">模块</span><span>{{ detail.module }}</span></div>
        <div class="detail-item"><span class="label">动作</span><span>{{ detail.operation }}</span></div>
        <div class="detail-item"><span class="label">操作人</span><span>{{ detail.operatorName || '--' }}（#{{ detail.operatorId || '--' }}）</span></div>
        <div class="detail-item"><span class="label">目标主键</span><span>{{ detail.targetId || '--' }}</span></div>
        <div class="detail-item"><span class="label">结果</span>
          <t-tag :theme="detail.result === 0 ? 'success' : 'danger'" variant="light" size="small">
            {{ detail.result === 0 ? '成功' : '失败' }}
          </t-tag>
        </div>
        <div class="detail-item"><span class="label">请求</span><span class="ops-num">{{ detail.requestMethod }} {{ detail.requestUri }}</span></div>
        <div class="detail-item"><span class="label">来源 IP</span><span class="ops-num">{{ detail.ip || '--' }}</span></div>
        <div class="detail-item"><span class="label">操作时间</span><span class="ops-num">{{ detail.operateTime }}</span></div>
        <div class="detail-item full" v-if="detail.errorMsg"><span class="label">失败原因</span><span class="ops-num">{{ detail.errorMsg }}</span></div>
        <div class="detail-item full">
          <span class="label">变更前快照（脱敏）</span>
          <pre class="json-view">{{ formatJson(detail.beforeValue) }}</pre>
        </div>
        <div class="detail-item full">
          <span class="label">变更后快照（脱敏）</span>
          <pre class="json-view">{{ formatJson(detail.afterValue) }}</pre>
        </div>
      </div>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import dayjs from 'dayjs'
import { getOperationLogInfo, getOperationLogPage } from '@/api/audit'

const COLUMNS = [
  { colKey: 'module', title: '模块', width: 110 },
  { colKey: 'operation', title: '动作', width: 150 },
  { colKey: 'operatorName', title: '操作人', width: 130 },
  { colKey: 'targetId', title: '目标ID', width: 110 },
  { colKey: 'result', title: '结果', width: 80 },
  { colKey: 'requestUri', title: '请求URI', width: 190, ellipsis: true },
  { colKey: 'ip', title: 'IP', width: 130 },
  { colKey: 'operateTime', title: '操作时间', width: 170 },
  { colKey: 'op', title: '操作', width: 90, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)

const query = reactive<Record<string, any>>({
  module: '',
  operatorName: '',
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
  module: query.module || undefined,
  operatorName: query.operatorName || undefined,
  startTime: query.startTime ? `${dayjs(query.startTime).format('YYYY-MM-DD')} 00:00:00` : undefined,
  endTime: query.endTime ? `${dayjs(query.endTime).format('YYYY-MM-DD')} 23:59:59` : undefined
})

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getOperationLogPage(buildParams())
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
  query.module = ''
  query.operatorName = ''
  query.startTime = undefined
  query.endTime = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const formatJson = (text?: string) => {
  if (!text) return '--'
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

const handleDetail = async (row: any) => {
  try {
    const res: any = await getOperationLogInfo(row.id)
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
.detail-grid { display: flex; flex-wrap: wrap; gap: 12px 24px; padding: 4px 0 24px; }
.detail-item { display: flex; align-items: flex-start; width: calc(50% - 12px); font-size: 13px; }
.detail-item.full { width: 100%; flex-direction: column; gap: 6px; }
.detail-item .label { width: 110px; flex: none; color: var(--color-font2); }
.json-view {
  margin: 0; padding: 10px 12px; max-height: 260px; overflow: auto;
  background: var(--color-surface-subtle); border-radius: var(--radius-sm); font-size: 12px; line-height: 1.6; white-space: pre-wrap; word-break: break-all;
}
</style>
