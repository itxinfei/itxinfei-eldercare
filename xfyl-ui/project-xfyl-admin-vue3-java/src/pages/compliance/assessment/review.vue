<!-- 合规监管 · 复评计划（14.5 FR-3.30.02；逾期按应复评日期实时计算，调度任务仅兜底标记） -->
<template>
  <div class="ops-scope min-h bg-wt review-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">复评计划</div>
        <div class="page-desc">评估确认后按配置周期自动生成；逾期未复评的计划实时标红，完成后归档</div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="老人姓名 / 来源单号" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="仅看逾期">
          <t-select v-model="query.overdueOnly" placeholder="否" clearable class="wt-120">
            <t-option value="1" label="是" />
          </t-select>
        </t-form-item>
        <t-form-item label="应复评日期">
          <t-date-range-picker v-model="dateRange" :placeholder="['开始日期', '结束日期']" clearable />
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
      <template #elderName="{ row }">{{ row.elderName || '--' }}</template>
      <template #assessmentNo="{ row }"><span class="mono">{{ row.assessmentNo || '--' }}</span></template>
      <template #dueDate="{ row }"><span class="num">{{ row.dueDate || '--' }}</span></template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ statusName(row.status) }}
        </t-tag>
      </template>
      <template #overdueFlag="{ row }">
        <t-tag v-if="row.overdueFlag === '1'" theme="danger" variant="light">已逾期</t-tag>
        <span v-else>--</span>
      </template>
      <template #finishTime="{ row }"><span class="num">{{ row.finishTime || '--' }}</span></template>
      <template #remark="{ row }">
        <span class="ellipsis" :title="row.remark">{{ row.remark || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link v-if="row.status === '0'" theme="success" @click="handleFinish(row)">完成复评</t-link>
          <t-link v-if="row.status === '0'" theme="danger" @click="openCancel(row)">取消计划</t-link>
          <span v-if="row.status !== '0'">--</span>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无复评计划</div>
          <div class="empty-desc">评估确认后会按配置周期自动生成复评计划</div>
        </div>
      </template>
    </t-table>

    <!-- 取消原因（必填，计划不得静默消失） -->
    <t-dialog v-model:visible="cancelVisible" header="取消复评计划" width="460px" @confirm="confirmCancel">
      <t-form ref="cancelFormRef" :data="cancelForm" :rules="cancelRules" :label-width="88">
        <t-form-item label="取消原因" name="remark">
          <t-textarea
            v-model="cancelForm.remark"
            :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="必填，将写入计划备注留痕"
          />
        </t-form-item>
      </t-form>
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { cancelReview, finishReview, getReviewPage } from '@/api/assessment'

const STATUS_OPTIONS = [
  { value: '0', label: '待复评' },
  { value: '1', label: '已完成' },
  { value: '2', label: '已取消' }
]
const STATUS_THEME: Record<string, string> = {
  '0': 'warning',
  '1': 'success',
  '2': 'default'
}

const COLUMNS = [
  { colKey: 'elderName', title: '老人', width: 90 },
  { colKey: 'assessmentNo', title: '来源评估单号', width: 190 },
  { colKey: 'dueDate', title: '应复评日期', width: 120 },
  { colKey: 'status', title: '状态', width: 88 },
  { colKey: 'overdueFlag', title: '逾期', width: 80 },
  { colKey: 'finishTime', title: '完成时间', width: 160 },
  { colKey: 'remark', title: '备注', minWidth: 160 },
  { colKey: 'op', title: '操作', width: 150, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const cancelVisible = ref(false)
const cancelFormRef = ref<any>(null)
const cancelTargetId = ref<number | string | null>(null)
const cancelForm = reactive({ remark: '' })
const cancelRules = {
  remark: [{ required: true, message: '请填写取消原因', trigger: 'blur' }]
}

const query = reactive<Record<string, any>>({
  keyword: '',
  status: undefined,
  overdueOnly: undefined
})
const dateRange = ref<string[]>([])
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const statusName = (code: string) => STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getReviewPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      status: query.status,
      overdueOnly: query.overdueOnly,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined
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
  query.status = undefined
  query.overdueOnly = undefined
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleFinish = async (row: any) => {
  try {
    await finishReview(row.id)
    MessagePlugin.success('该复评计划已完成')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
  }
}

const openCancel = (row: any) => {
  cancelTargetId.value = row.id
  cancelForm.remark = ''
  cancelVisible.value = true
}

const confirmCancel = async () => {
  const validate = await cancelFormRef.value?.validate()
  if (validate !== true || cancelTargetId.value == null) {
    return
  }
  try {
    await cancelReview(cancelTargetId.value, cancelForm.remark)
    MessagePlugin.success('已取消并留痕')
    cancelVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '取消失败')
  }
}

onMounted(() => {
  loadList()
})
</script>

<style lang="less" scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-3);

  .page-title {
    font-size: 20px;
    font-weight: 600;
    color: var(--text-title);
  }

  .page-desc {
    margin-top: var(--space-1);
    font-size: 14px;
    color: var(--text-caption);
  }
}

.search-box {
  margin-bottom: var(--space-3);
}

.mono {
  font-family: var(--font-num);
  font-size: 13px;
}

.num {
  font-variant-numeric: tabular-nums;
}

.ellipsis {
  display: inline-block;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: bottom;
}

.empty-box {
  padding: var(--space-5) 0;

  .empty-title {
    font-size: 16px;
    font-weight: 600;
    color: var(--text-title);
  }

  .empty-desc {
    margin-top: var(--space-2);
    font-size: 14px;
    color: var(--text-caption);
  }
}
</style>
