<!-- 合规监管 · 巡查逾期清单（14.5 FR-3.30.06；只记录 + 待办可见，不发外部消息） -->
<template>
  <div class="ops-scope min-h bg-wt overdue-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">逾期清单</div>
        <div class="page-desc">到点未执行的巡查计划自动转入本清单；处理或补执行后闭环归档</div>
      </div>
      <t-space>
        <t-date-picker
          v-model="scanDate"
          placeholder="扫描指定班次日期（可空）"
          clearable
          class="wt-200"
        />
        <t-button theme="primary" variant="outline" :loading="scanning" @click="handleScan">扫描逾期</t-button>
      </t-space>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="老人姓名 / 床位号" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in OVERDUE_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="发现日期">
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
      <template #bedNumber="{ row }"><span class="mono">{{ row.bedNumber || '--' }}</span></template>
      <template #levelName="{ row }">{{ row.levelName || '--' }}</template>
      <template #planTime="{ row }"><span class="num">{{ row.planTime || '--' }}</span></template>
      <template #overdueTime="{ row }"><span class="num">{{ row.overdueTime || '--' }}</span></template>
      <template #ownerName="{ row }">{{ row.ownerName || '--' }}</template>
      <template #status="{ row }">
        <t-tag :theme="row.status === '0' ? 'warning' : 'success'" variant="light">
          {{ statusName(row.status) }}
        </t-tag>
      </template>
      <template #handleInfo="{ row }">
        <div v-if="row.status === '1'" class="handle-info">
          <div>{{ row.handleOperatorName || '--' }} · <span class="num">{{ row.handleTime || '--' }}</span></div>
          <div class="handle-remark ellipsis" :title="row.handleRemark">{{ row.handleRemark || '--' }}</div>
        </div>
        <span v-else>--</span>
      </template>
      <template #op="{ row }">
        <t-link v-if="row.status === '0'" theme="primary" @click="openHandle(row)">处理</t-link>
        <span v-else>--</span>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无逾期记录</div>
          <div class="empty-desc">点击右上角「扫描逾期」，把到点未执行的巡查计划转入本清单</div>
        </div>
      </template>
    </t-table>

    <!-- 处理逾期 -->
    <t-dialog v-model:visible="handleVisible" header="处理逾期" width="460px" @confirm="confirmHandle">
      <t-form ref="handleFormRef" :data="handleForm" :rules="handleRules" :label-width="88">
        <t-form-item label="处理说明" name="handleRemark">
          <t-textarea
            v-model="handleForm.handleRemark"
            :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="必填；如已补执行、联系护理员核实等，将写入留痕"
          />
        </t-form-item>
      </t-form>
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  OVERDUE_STATUS_OPTIONS,
  handlePatrolOverdue,
  getPatrolOverduePage,
  scanPatrolOverdue
} from '@/api/patrol'

const COLUMNS = [
  { colKey: 'elderName', title: '老人', width: 84 },
  { colKey: 'bedNumber', title: '床位号', width: 72 },
  { colKey: 'levelName', title: '护理等级', width: 84 },
  { colKey: 'planTime', title: '原计划时点', width: 140 },
  { colKey: 'overdueTime', title: '发现时间', width: 140 },
  { colKey: 'ownerName', title: '责任人', width: 80 },
  { colKey: 'status', title: '状态', width: 72 },
  { colKey: 'handleInfo', title: '处理信息', minWidth: 220 },
  { colKey: 'op', title: '操作', width: 72 }
]

const list = ref<any[]>([])
const loading = ref(false)
const scanning = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const scanDate = ref('')

const query = reactive<Record<string, any>>({
  keyword: '',
  status: undefined
})
const dateRange = ref<string[]>([])

// 处理
const handleVisible = ref(false)
const handleFormRef = ref<any>(null)
const handleId = ref<number | string | null>(null)
const handleForm = reactive({ handleRemark: '' })
const handleRules = {
  handleRemark: [{ required: true, message: '请填写处理说明', trigger: 'blur' }]
}

const statusName = (code?: string) => OVERDUE_STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'

/** 发现日期拼成后端 LocalDateTime 可解析的 ISO 串（T 分隔，Spring 默认支持） */
// 统一口径：后端时间区间参数一律 yyyy-MM-dd HH:mm:ss（与其他列表页一致）
const dayStart = (d: string) => `${d} 00:00:00`
const dayEnd = (d: string) => `${d} 23:59:59`

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getPatrolOverduePage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      status: query.status,
      overdueTimeStart: dateRange.value?.[0] ? dayStart(dateRange.value[0]) : undefined,
      overdueTimeEnd: dateRange.value?.[1] ? dayEnd(dateRange.value[1]) : undefined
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
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleScan = async () => {
  if (scanning.value) {
    return
  }
  scanning.value = true
  try {
    const res: any = await scanPatrolOverdue(scanDate.value || undefined)
    const count = Number(res?.data || 0)
    MessagePlugin.success(count > 0 ? `扫描完成，新增 ${count} 条逾期` : '扫描完成，暂无新增逾期')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '扫描失败')
  } finally {
    scanning.value = false
  }
}

const openHandle = (row: any) => {
  handleId.value = row.id
  handleForm.handleRemark = ''
  handleVisible.value = true
}

const confirmHandle = async () => {
  const validate = await handleFormRef.value?.validate()
  if (validate !== true || handleId.value == null) {
    return
  }
  try {
    await handlePatrolOverdue(handleId.value, handleForm.handleRemark)
    MessagePlugin.success('已处理并留痕')
    handleVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '处理失败')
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

.handle-info {
  font-size: 13px;
  color: var(--text-body);

  .handle-remark {
    max-width: 200px;
    color: var(--text-caption);
  }
}

.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
