<!-- 运营配置中心 · 配置变更审计（FR-3.21.04 / 14.5.113） -->
<template>
  <div class="ops-scope min-h bg-wt ops-audit">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">配置审计</div>
        <div class="ops-page-desc">
          配置变更留痕：谁、何时、把哪个规则从什么改成了什么
        </div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="时间范围">
          <t-date-range-picker
            v-model="dateRange"
            :placeholder="['开始日期', '结束日期']"
            clearable
            class="wt-260"
            @change="handleDateChange"
          />
        </t-form-item>
        <t-form-item label="操作人">
          <t-input
            v-model="query.operator"
            placeholder="操作人账号"
            clearable
            class="wt-140"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="规则键">
          <t-input
            v-model="query.ruleCode"
            placeholder="如 bill.prorate.bed"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="规则类型">
          <t-select
            v-model="query.ruleType"
            placeholder="全部"
            clearable
            class="wt-140"
          >
            <t-option
              v-for="item in RULE_TYPE_OPTIONS"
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
      <template #operateTime="{ row }">
        <span class="ops-num">{{ row.operateTime || '--' }}</span>
      </template>
      <template #operator="{ row }">
        <span>{{ row.operator || '--' }}</span>
      </template>
      <template #ruleCode="{ row }">
        <span class="ops-mono">{{ row.ruleCode || '--' }}</span>
      </template>
      <template #ruleType="{ row }">
        <t-tag
          :theme="RULE_TYPE_THEME[row.ruleType] || 'default'"
          variant="light"
        >
          {{ RULE_TYPE_LABEL[row.ruleType] || row.ruleType || '--' }}
        </t-tag>
      </template>
      <template #beforeValue="{ row }">
        <span class="ops-value" :title="row.beforeValue">{{
          row.beforeValue || '（空）'
        }}</span>
      </template>
      <template #afterValue="{ row }">
        <span class="ops-value" :title="row.afterValue">{{
          row.afterValue || '（空）'
        }}</span>
      </template>
      <template #effectiveScope="{ row }">
        <t-tag
          :theme="SCOPE_THEME[row.effectiveScope] || 'default'"
          variant="light"
        >
          {{ SCOPE_LABEL[row.effectiveScope] || row.effectiveScope || '--' }}
        </t-tag>
      </template>
      <template #reason="{ row }">
        <span class="ops-value" :title="row.reason">{{
          row.reason || '--'
        }}</span>
      </template>
      <template #op="{ row }">
        <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无审计记录</div>
          <div class="ops-empty-desc">调整查询条件，或等待配置发生变更</div>
        </div>
      </template>
    </t-table>

    <!-- 详情 -->
    <t-dialog
      v-model:visible="detailVisible"
      header="变更详情"
      :footer="false"
      width="720px"
      @close="detailVisible = false"
    >
      <div class="detail">
        <div class="detail-row">
          <span class="detail-label">时间</span>
          <span class="ops-num">{{ current.operateTime || '--' }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">操作人</span>
          <span>{{ current.operator || '--' }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">规则键</span>
          <span class="ops-mono">{{ current.ruleCode || '--' }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">规则类型</span>
          <t-tag
            :theme="RULE_TYPE_THEME[current.ruleType] || 'default'"
            variant="light"
          >
            {{ RULE_TYPE_LABEL[current.ruleType] || current.ruleType || '--' }}
          </t-tag>
        </div>
        <div class="detail-row">
          <span class="detail-label">生效范围</span>
          <t-tag
            :theme="SCOPE_THEME[current.effectiveScope] || 'default'"
            variant="light"
          >
            {{
              SCOPE_LABEL[current.effectiveScope] ||
              current.effectiveScope ||
              '--'
            }}
          </t-tag>
        </div>
        <div class="detail-row">
          <span class="detail-label">变更原因</span>
          <span>{{ current.reason || '--' }}</span>
        </div>
        <div class="detail-row">
          <span class="detail-label">操作 IP</span>
          <span>{{ current.ip || '--' }}</span>
        </div>
        <div class="detail-label diff-title">值差异</div>
        <diff-value :before="current.beforeValue" :after="current.afterValue" />
      </div>
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { MessagePlugin } from 'tdesign-vue-next'
import { getAuditPage } from '@/api/opsConfig/audit'
import { COLUMNS } from './constants'
import {
  RULE_TYPE_LABEL,
  RULE_TYPE_OPTIONS,
  RULE_TYPE_THEME,
  SCOPE_LABEL,
  SCOPE_THEME
} from '../rule/constants'
import DiffValue from './components/DiffValue.vue'

const list = ref<any[]>([])
const loading = ref(false)

const dateRange = ref<string[]>([])
const query = reactive<Record<string, any>>({
  operator: '',
  ruleCode: '',
  ruleType: ''
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const detailVisible = ref(false)
const current = ref<Record<string, any>>({})

const formatRange = (value: string[]) => {
  if (!value || value.length !== 2) {
    return {}
  }
  const [start, end] = value
  return {
    beginTime: `${dayjs(start).format('YYYY-MM-DD')} 00:00:00`,
    endTime: `${dayjs(end).format('YYYY-MM-DD')} 23:59:59`
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const range = formatRange(dateRange.value)
    const res: any = await getAuditPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      operator: query.operator || undefined,
      ruleCode: query.ruleCode || undefined,
      ruleType: query.ruleType || undefined,
      ...range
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

const handleDateChange = () => {
  pagination.pageNum = 1
  loadList()
}

const handleSearch = () => {
  pagination.pageNum = 1
  loadList()
}

const handleReset = () => {
  dateRange.value = []
  query.operator = ''
  query.ruleCode = ''
  query.ruleType = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const handleDetail = (row: any) => {
  current.value = { ...row }
  detailVisible.value = true
}

onMounted(() => {
  loadList()
})
</script>

<style lang="less" scoped>
.ops-audit {
  padding: 24px 28px 48px;
}

.search-box {
  padding: 0 0 16px;
}

.wt-140 {
  width: 140px;
}

.wt-180 {
  width: 180px;
}

.wt-260 {
  width: 260px;
}

.ops-empty {
  padding: 56px 0;
  text-align: center;

  .ops-empty-title {
    font-size: 15px;
    font-weight: 600;
    color: var(--td-text-color-primary);
  }

  .ops-empty-desc {
    margin-top: 6px;
    font-size: 13px;
    color: var(--td-text-color-secondary);
  }
}

.detail {
  .detail-row {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 6px 0;
    font-size: 14px;
  }

  .detail-label {
    flex: none;
    width: 72px;
    color: var(--td-text-color-secondary);
  }

  .diff-title {
    margin-top: 14px;
    padding-top: 10px;
    border-top: 1px solid var(--td-border-level-1-color);
  }
}
</style>
