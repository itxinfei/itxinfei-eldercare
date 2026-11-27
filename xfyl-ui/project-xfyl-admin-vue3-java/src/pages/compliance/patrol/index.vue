<!-- 合规监管 · 分级巡查计划（14.5 FR-3.30.06；频次走运营配置中心，计划在住老人口径待业务确认） -->
<template>
  <div class="ops-scope min-h bg-wt patrol-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">巡查计划</div>
        <div class="page-desc">按班次日期批量生成在住老人的分级巡查时点；到点未执行自动转逾期清单，补执行后闭环</div>
      </div>
      <t-button theme="primary" @click="openGenerate">生成计划</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="老人姓名 / 床位号" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="班次">
          <t-select v-model="query.shiftCode" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in SHIFT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in PLAN_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="班次日期">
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
      <template #shiftDate="{ row }"><span class="num">{{ row.shiftDate || '--' }}</span></template>
      <template #shiftCode="{ row }">{{ shiftName(row.shiftCode) }}</template>
      <template #patrolTime="{ row }"><span class="num">{{ row.patrolTime || '--' }}</span></template>
      <template #levelName="{ row }">{{ row.levelName || '--' }}</template>
      <template #freq="{ row }">{{ freqText(row) }}</template>
      <template #dutyStaffName="{ row }">{{ row.dutyStaffName || '--' }}</template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ statusName(row.status) }}
        </t-tag>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">查看</t-link>
          <t-link v-if="row.status === '0' || row.status === '2'" theme="success" @click="handleDetail(row)">
            执行
          </t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无巡查计划</div>
          <div class="empty-desc">选择班次日期与班次，点击右上角「生成计划」为在住老人排入巡查时点</div>
        </div>
      </template>
    </t-table>

    <!-- 生成计划 -->
    <t-dialog v-model:visible="generateVisible" header="生成巡查计划" width="480px" @confirm="confirmGenerate">
      <t-form ref="generateFormRef" :data="generateForm" :rules="generateRules" :label-width="96">
        <t-form-item label="班次日期" name="shiftDate">
          <t-date-picker v-model="generateForm.shiftDate" placeholder="请选择班次日期" clearable class="wt-200" />
        </t-form-item>
        <t-form-item label="班次" name="shiftCode">
          <t-select
            v-model="generateForm.shiftCode"
            placeholder="不选则白班 + 夜班"
            multiple
            clearable
            class="wt-200"
          >
            <t-option v-for="item in SHIFT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
          <span class="form-tip">对在住老人按等级频次生成；已存在相同时点不重复生成</span>
        </t-form-item>
      </t-form>
      <div v-if="generateResult" class="gen-result">
        <div class="gen-line">新增 {{ generateResult.generated }} 条 · 已存在跳过 {{ generateResult.duplicated }} 条 · 无等级跳过 {{ generateResult.skipped }} 人</div>
        <ul v-if="generateResult.warnings && generateResult.warnings.length" class="gen-warn">
          <li v-for="(w, idx) in generateResult.warnings" :key="idx">{{ w }}</li>
        </ul>
      </div>
    </t-dialog>

    <!-- 计划详情 / 执行 -->
    <t-drawer
      :visible="detailVisible"
      :header="false"
      :footer="false"
      size="640px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">巡查计划详情</div>
        <div class="drawer-sub">留痕追加写、不可改删；证据留存期来自规则 patrol.retentionYears</div>
      </div>
      <div v-if="detailLoading" class="detail-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="section-title">计划信息</div>
        <div class="desc-grid">
          <div class="desc-item">
            <span class="desc-label">老人</span>
            <span class="desc-value">{{ detail.elderName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">床位号</span>
            <span class="desc-value">{{ detail.bedNumber || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">班次日期</span>
            <span class="desc-value num">{{ detail.shiftDate || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">班次</span>
            <span class="desc-value">{{ shiftName(detail.shiftCode) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">计划时点</span>
            <span class="desc-value num">{{ detail.patrolTime || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">护理等级</span>
            <span class="desc-value">{{ detail.levelName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">巡查频次</span>
            <span class="desc-value">{{ freqText(detail) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">责任人</span>
            <span class="desc-value">{{ detail.dutyStaffName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">状态</span>
            <span class="desc-value">{{ statusName(detail.status) }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">备注</span>
            <span class="desc-value">{{ detail.remark || '--' }}</span>
          </div>
        </div>

        <div class="section-title">执行留痕</div>
        <t-table :data="detail.records || []" :columns="RECORD_COLUMNS" row-key="id" size="small" :pagination="false">
          <template #executeTime="{ row }"><span class="num">{{ row.executeTime || '--' }}</span></template>
          <template #operatorName="{ row }">{{ row.operatorName || '--' }}</template>
          <template #evidence="{ row }">
            <span class="ellipsis" :title="row.evidence">{{ row.evidence || '--' }}</span>
          </template>
          <template #retentionYears="{ row }">
            <span class="num">{{ row.retentionYears != null ? `${row.retentionYears} 年` : '--' }}</span>
          </template>
          <template #empty>
            <div class="detail-empty">暂无执行留痕</div>
          </template>
        </t-table>

        <template v-if="canExecute">
          <div class="section-title">执行巡查</div>
          <t-form ref="recordFormRef" :data="recordForm" :label-width="96">
            <t-form-item label="证据附件">
              <t-textarea
                v-model="recordForm.evidence"
                :autosize="{ minRows: 2, maxRows: 4 }"
                placeholder="选填；附件在 OSS 的 key，多个用英文逗号分隔"
                class="wt-400"
              />
            </t-form-item>
            <t-form-item label="执行备注">
              <t-textarea
                v-model="recordForm.remark"
                :autosize="{ minRows: 2, maxRows: 4 }"
                placeholder="选填；写入留痕"
                class="wt-400"
              />
            </t-form-item>
          </t-form>
        </template>
        <div class="drawer-footer">
          <t-button theme="default" @click="detailVisible = false">关闭</t-button>
          <t-button v-if="canExecute" theme="primary" :loading="executing" @click="confirmExecute">执行巡查</t-button>
        </div>
      </template>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  PLAN_STATUS_OPTIONS,
  SHIFT_OPTIONS,
  generatePatrolPlan,
  getPatrolPlanInfo,
  getPatrolPlanPage,
  savePatrolRecord,
  type PatrolGenerateResult
} from '@/api/patrol'

const STATUS_THEME: Record<string, string> = {
  '0': 'warning',
  '1': 'success',
  '2': 'danger',
  '3': 'default'
}

const COLUMNS = [
  { colKey: 'elderName', title: '老人', width: 80 },
  { colKey: 'bedNumber', title: '床位号', width: 72 },
  { colKey: 'shiftDate', title: '班次日期', width: 100 },
  { colKey: 'shiftCode', title: '班次', width: 64 },
  { colKey: 'patrolTime', title: '计划时点', width: 150 },
  { colKey: 'levelName', title: '护理等级', width: 88 },
  { colKey: 'freq', title: '频次', width: 132 },
  { colKey: 'dutyStaffName', title: '责任人', width: 88 },
  { colKey: 'status', title: '状态', width: 76 },
  { colKey: 'op', title: '操作', width: 100 }
]

const RECORD_COLUMNS = [
  { colKey: 'executeTime', title: '执行时间', width: 160 },
  { colKey: 'operatorName', title: '执行人', width: 100 },
  { colKey: 'evidence', title: '证据', minWidth: 160 },
  { colKey: 'retentionYears', title: '留存期', width: 80 }
]

const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const query = reactive<Record<string, any>>({
  keyword: '',
  shiftCode: undefined,
  status: undefined
})
const dateRange = ref<string[]>([])

// 生成
const generateVisible = ref(false)
const generateFormRef = ref<any>(null)
const generating = ref(false)
const generateForm = reactive<{ shiftDate: string; shiftCode: string[] }>({
  shiftDate: '',
  shiftCode: []
})
const generateRules = {
  shiftDate: [{ required: true, message: '请选择班次日期', trigger: 'change' }]
}
const generateResult = ref<PatrolGenerateResult | null>(null)

// 详情 / 执行
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
const recordFormRef = ref<any>(null)
const executing = ref(false)
const recordForm = reactive<{ evidence: string; remark: string }>({ evidence: '', remark: '' })

const statusName = (code?: string) => PLAN_STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'
const shiftName = (code?: string) => SHIFT_OPTIONS.find((s) => s.value === code)?.label || code || '--'

/** 频次文案：间隔小时 + 是否含夜间 */
const freqText = (row: any): string => {
  if (!row) {
    return '--'
  }
  const base = row.intervalHours != null ? `每${row.intervalHours}小时1次` : '--'
  return row.nightRequired === '1' ? `${base}·含夜间` : base
}

const canExecute = computed(() => detail.value?.status === '0' || detail.value?.status === '2')

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getPatrolPlanPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      shiftCode: query.shiftCode,
      status: query.status,
      shiftDateStart: dateRange.value?.[0] || undefined,
      shiftDateEnd: dateRange.value?.[1] || undefined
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
  query.shiftCode = undefined
  query.status = undefined
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const openGenerate = () => {
  generateForm.shiftDate = ''
  generateForm.shiftCode = []
  generateResult.value = null
  generateVisible.value = true
}

const confirmGenerate = async () => {
  const validate = await generateFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  generating.value = true
  try {
    const res: any = await generatePatrolPlan({
      shiftDate: generateForm.shiftDate,
      shiftCode: generateForm.shiftCode?.length ? generateForm.shiftCode.join(',') : undefined
    })
    generateResult.value = res?.data || null
    MessagePlugin.success('计划已生成')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '生成失败')
  } finally {
    generating.value = false
  }
}

const handleDetail = async (row: any) => {
  detail.value = null
  recordForm.evidence = ''
  recordForm.remark = ''
  detailLoading.value = true
  detailVisible.value = true
  try {
    const res: any = await getPatrolPlanInfo(row.id)
    detail.value = res?.data || null
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取计划详情失败')
  } finally {
    detailLoading.value = false
  }
}

const confirmExecute = async () => {
  if (!detail.value?.id || executing.value) {
    return
  }
  executing.value = true
  try {
    await savePatrolRecord({
      planId: detail.value.id,
      evidence: recordForm.evidence || undefined,
      remark: recordForm.remark || undefined
    })
    MessagePlugin.success('已执行并留痕')
    const res: any = await getPatrolPlanInfo(detail.value.id)
    detail.value = res?.data || detail.value
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '执行失败')
  } finally {
    executing.value = false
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

.drawer-head {
  margin-bottom: var(--space-3);

  .drawer-title {
    font-size: 16px;
    font-weight: 600;
    color: var(--text-title);
  }

  .drawer-sub {
    margin-top: var(--space-1);
    font-size: 13px;
    color: var(--text-caption);
  }
}

.section-title {
  margin: var(--space-4) 0 var(--space-2);
  font-size: 14px;
  font-weight: 600;
  color: var(--text-title);
}

.detail-empty {
  padding: var(--space-2) 0;
  font-size: 13px;
  color: var(--text-caption);
}

.form-tip {
  margin-left: var(--space-2);
  font-size: 13px;
  color: var(--text-caption);
}

.ellipsis {
  display: inline-block;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: bottom;
}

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

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-4);
}

.gen-result {
  margin-top: var(--space-2);
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--surface-page);

  .gen-line {
    font-size: 13px;
    color: var(--text-body);
  }

  .gen-warn {
    margin: var(--space-2) 0 0;
    padding-left: var(--space-4);
    font-size: 13px;
    color: var(--state-warning);
  }
}
</style>
