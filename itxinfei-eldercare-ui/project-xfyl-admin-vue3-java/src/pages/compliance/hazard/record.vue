<!-- 合规监管 · 隐患判定 · 核查记录（14.5 FR-3.30.07；只留痕 + 提示，不自动判定物理合规） -->
<template>
  <div class="ops-scope min-h bg-wt hazard-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">隐患核查记录</div>
        <div class="page-desc">逐项核查留痕；直接判定不符合生成疑似重大隐患工单，综合判定去重达阈值批量提示（阈值走运营配置）</div>
      </div>
      <t-button theme="primary" @click="openCheck">提交核查</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="要素名称 / 编码" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="结果">
          <t-select v-model="query.result" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in CHECK_RESULT_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="命中">
          <t-select v-model="query.hitLevel" placeholder="全部" clearable class="wt-140">
            <t-option v-for="item in HIT_LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in RECORD_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="周期起始">
          <t-date-range-picker v-model="periodRange" :placeholder="['开始', '结束']" clearable />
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
      <template #elementName="{ row }">
        <div class="cell-main">{{ row.elementName || '--' }}</div>
        <div class="cell-sub mono">{{ row.elementCode || '' }}</div>
      </template>
      <template #period="{ row }">
        <div class="cell-period">
          <span class="num">{{ row.checkPeriodStart || '--' }}</span>
          <span class="num">~ {{ row.checkPeriodEnd || '--' }}</span>
        </div>
      </template>
      <template #result="{ row }">
        <t-tag :theme="RESULT_THEME[row.result] || 'default'" variant="light">{{ resultName(row.result) }}</t-tag>
      </template>
      <template #hitLevel="{ row }">
        <t-tag v-if="row.hitLevel !== '0'" :theme="row.hitLevel === '1' ? 'danger' : 'warning'" variant="light">
          {{ hitName(row.hitLevel) }}
        </t-tag>
        <span v-else>--</span>
      </template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">{{ statusName(row.status) }}</t-tag>
      </template>
      <template #rectifyDeadline="{ row }"><span class="num">{{ row.rectifyDeadline || '--' }}</span></template>
      <template #rectifyStatus="{ row }">{{ rectifyStatusName(row.rectifyStatus) }}</template>
      <template #operatorName="{ row }">{{ row.operatorName || '--' }}</template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">查看</t-link>
          <t-link
            v-if="row.rectifyId && row.rectifyStatus !== '2'"
            theme="success"
            @click="handleRectify(row)"
          >
            整改
          </t-link>
          <t-link
            v-if="row.rectifyId && row.rectifyStatus !== '2'"
            theme="primary"
            @click="openClose(row)"
          >
            销项
          </t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无核查记录</div>
          <div class="empty-desc">点击右上角「提交核查」对要素逐项登记核查结果与证据</div>
        </div>
      </template>
    </t-table>

    <!-- 提交核查 -->
    <t-dialog v-model:visible="checkVisible" header="提交隐患核查" width="520px" @confirm="confirmCheck">
      <t-form ref="checkFormRef" :data="checkForm" :rules="checkRules" :label-width="96">
        <t-form-item label="核查要素" name="elementId">
          <t-select
            v-model="checkForm.elementId"
            placeholder="请选择要素"
            filterable
            class="wt-320"
            :loading="elementLoading"
          >
            <t-option
              v-for="item in elementOptions"
              :key="item.id"
              :label="`${item.elementCode} ${item.elementName}`"
              :value="item.id"
              :disabled="item.enabled !== '0'"
            />
          </t-select>
          <span class="form-tip">停用的要素不可核查</span>
        </t-form-item>
        <t-form-item label="周期起始" name="checkPeriodStart">
          <t-date-picker v-model="checkForm.checkPeriodStart" placeholder="默认今日" clearable class="wt-320" />
        </t-form-item>
        <t-form-item label="核查结果" name="result">
          <t-radio-group v-model="checkForm.result">
            <t-radio v-for="item in CHECK_RESULT_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="证据附件">
          <t-textarea
            v-model="checkForm.evidence"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填；附件在 OSS 的 key，多个用英文逗号分隔"
            class="wt-400"
          />
        </t-form-item>
        <t-form-item label="备注">
          <t-textarea
            v-model="checkForm.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-400"
          />
        </t-form-item>
      </t-form>
    </t-dialog>

    <!-- 详情 / 整改 -->
    <t-drawer
      :visible="detailVisible"
      :footer="false"
      size="640px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">核查记录详情</div>
        <div class="drawer-sub">记录追加写、不可改删；结论仅作提示，不替代监管执法判定</div>
      </div>
      <div v-if="detailLoading" class="detail-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="section-title">核查信息</div>
        <div class="desc-grid">
          <div class="desc-item span-2">
            <span class="desc-label">要素</span>
            <span class="desc-value">{{ detail.elementName || '--' }}（{{ detail.elementCode || '--' }}）</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">周期</span>
            <span class="desc-value num">{{ detail.checkPeriodStart || '--' }} ~ {{ detail.checkPeriodEnd || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">结果</span>
            <span class="desc-value">{{ resultName(detail.result) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">核查人</span>
            <span class="desc-value">{{ detail.operatorName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">核查时间</span>
            <span class="desc-value num">{{ detail.checkTime || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">证据</span>
            <span class="desc-value">{{ detail.evidence || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">备注</span>
            <span class="desc-value">{{ detail.remark || '--' }}</span>
          </div>
        </div>

        <div class="section-title">命中与工单</div>
        <div class="desc-grid">
          <div class="desc-item">
            <span class="desc-label">命中级别</span>
            <span class="desc-value">{{ hitName(detail.hitLevel) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">记录状态</span>
            <span class="desc-value">{{ statusName(detail.status) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">工单状态</span>
            <span class="desc-value">{{ rectifyStatusName(detail.rectifyStatus) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">整改期限</span>
            <span class="desc-value num">{{ detail.rectifyDeadline || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">销项人</span>
            <span class="desc-value">{{ detail.closeOperatorName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">完成时间</span>
            <span class="desc-value num">{{ detail.finishTime || '--' }}</span>
          </div>
        </div>

        <template v-if="detail.rectifyId && detail.rectifyStatus !== '2'">
          <div class="section-title">整改措施</div>
          <t-form ref="rectifyFormRef" :data="rectifyForm" :rules="rectifyRules" :label-width="96">
            <t-form-item label="整改措施" name="rectification">
              <t-textarea
                v-model="rectifyForm.rectification"
                :autosize="{ minRows: 3, maxRows: 6 }"
                placeholder="必填；填写针对该不符合项的整改措施"
                class="wt-400"
              />
            </t-form-item>
            <t-form-item label="整改期限">
              <t-date-picker v-model="rectifyForm.dueDate" placeholder="选填" clearable class="wt-200" />
            </t-form-item>
          </t-form>
          <div class="drawer-footer">
            <t-button theme="default" @click="detailVisible = false">关闭</t-button>
            <t-button theme="primary" :loading="saving" @click="confirmRectify">保存措施</t-button>
          </div>
        </template>
      </template>
    </t-drawer>

    <!-- 销项确认 -->
    <t-dialog v-model:visible="closeVisible" header="隐患整改销项" width="480px" @confirm="confirmClose">
      <t-form :data="closeForm" :label-width="96">
        <t-form-item label="销项说明">
          <t-textarea
            v-model="closeForm.closeRemark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填；写入销项留痕"
            class="wt-400"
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
  CHECK_RESULT_OPTIONS,
  HIT_LEVEL_OPTIONS,
  RECTIFY_STATUS_OPTIONS,
  RECORD_STATUS_OPTIONS,
  closeHazardRectify,
  getHazardElementPage,
  getHazardRecordInfo,
  getHazardRecordPage,
  submitHazardCheck,
  updateHazardRectify
} from '@/api/hazard'

const RESULT_THEME: Record<string, string> = {
  '1': 'success',
  '2': 'danger',
  '3': 'default'
}
const STATUS_THEME: Record<string, string> = {
  '0': 'default',
  '1': 'primary',
  '2': 'success',
  '3': 'danger',
  '4': 'warning',
  '5': 'default'
}

const COLUMNS = [
  { colKey: 'elementName', title: '要素', minWidth: 180 },
  { colKey: 'period', title: '核查周期', width: 118 },
  { colKey: 'result', title: '结果', width: 72 },
  { colKey: 'hitLevel', title: '命中', width: 96 },
  { colKey: 'status', title: '状态', width: 76 },
  { colKey: 'rectifyDeadline', title: '整改期限', width: 96 },
  { colKey: 'rectifyStatus', title: '工单', width: 76 },
  { colKey: 'operatorName', title: '核查人', width: 84 },
  { colKey: 'op', title: '操作', width: 168 }
]

const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const query = reactive<Record<string, any>>({
  keyword: '',
  result: undefined,
  hitLevel: undefined,
  status: undefined
})
const periodRange = ref<string[]>([])

// 提交核查
const checkVisible = ref(false)
const checkFormRef = ref<any>(null)
const checking = ref(false)
const elementOptions = ref<any[]>([])
const elementLoading = ref(false)
const blankCheck = () => ({
  elementId: undefined as number | undefined,
  checkPeriodStart: '',
  result: '1',
  evidence: '',
  remark: ''
})
const checkForm = reactive<Record<string, any>>(blankCheck())
const checkRules = {
  elementId: [{ required: true, message: '请选择核查要素', trigger: 'change' }],
  result: [{ required: true, message: '请选择核查结果', trigger: 'change' }]
}

// 详情 / 整改
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
const rectifyFormRef = ref<any>(null)
const saving = ref(false)
const rectifyForm = reactive<{ rectification: string; dueDate: string }>({
  rectification: '',
  dueDate: ''
})
const rectifyRules = {
  rectification: [{ required: true, message: '请填写整改措施', trigger: 'blur' }]
}

// 销项
const closeVisible = ref(false)
const closing = ref(false)
const closeRowId = ref<number | undefined>(undefined)
const closeForm = reactive<{ closeRemark: string }>({ closeRemark: '' })

const resultName = (code?: string) => CHECK_RESULT_OPTIONS.find((s) => s.value === code)?.label || code || '--'
const hitName = (code?: string) => HIT_LEVEL_OPTIONS.find((s) => s.value === code)?.label || '无'
const statusName = (code?: string) => RECORD_STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'
const rectifyStatusName = (code?: string) =>
  code == null || code === '' ? '--' : RECTIFY_STATUS_OPTIONS.find((s) => s.value === code)?.label || code

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getHazardRecordPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      result: query.result,
      hitLevel: query.hitLevel,
      status: query.status,
      periodStartFrom: periodRange.value?.[0] || undefined,
      periodStartTo: periodRange.value?.[1] || undefined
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
  query.result = undefined
  query.hitLevel = undefined
  query.status = undefined
  periodRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const openCheck = async () => {
  Object.assign(checkForm, blankCheck())
  checkVisible.value = true
  elementLoading.value = true
  try {
    // 一次取前 100 条启用/停用要素供选择（后台可增，量级可控）
    const res: any = await getHazardElementPage({ pageNum: 1, pageSize: 100 })
    elementOptions.value = res?.data?.records || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取要素列表失败')
  } finally {
    elementLoading.value = false
  }
}

const confirmCheck = async () => {
  const validate = await checkFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  checking.value = true
  try {
    await submitHazardCheck({
      elementId: checkForm.elementId,
      checkPeriodStart: checkForm.checkPeriodStart || undefined,
      result: checkForm.result,
      evidence: checkForm.evidence || undefined,
      remark: checkForm.remark || undefined
    })
    MessagePlugin.success('核查已提交')
    checkVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '提交失败')
  } finally {
    checking.value = false
  }
}

const handleDetail = async (row: any) => {
  detail.value = null
  rectifyForm.rectification = ''
  rectifyForm.dueDate = ''
  detailLoading.value = true
  detailVisible.value = true
  try {
    const res: any = await getHazardRecordInfo(row.id)
    detail.value = res?.data || null
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
  } finally {
    detailLoading.value = false
  }
}

const handleRectify = async (row: any) => {
  await handleDetail(row)
  detailVisible.value = true
}

const confirmRectify = async () => {
  if (!detail.value?.rectifyId || saving.value) {
    return
  }
  const validate = await rectifyFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    await updateHazardRectify(detail.value.rectifyId, {
      rectification: rectifyForm.rectification,
      dueDate: rectifyForm.dueDate || undefined
    })
    MessagePlugin.success('整改措施已保存')
    const res: any = await getHazardRecordInfo(detail.value.id)
    detail.value = res?.data || detail.value
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const openClose = (row: any) => {
  closeRowId.value = row.rectifyId
  closeForm.closeRemark = ''
  closeVisible.value = true
}

const confirmClose = async () => {
  if (!closeRowId.value || closing.value) {
    return
  }
  closing.value = true
  try {
    await closeHazardRectify(closeRowId.value, closeForm.closeRemark || undefined)
    MessagePlugin.success('已销项')
    closeVisible.value = false
    if (detail.value) {
      const res: any = await getHazardRecordInfo(detail.value.id)
      detail.value = res?.data || detail.value
    }
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '销项失败')
  } finally {
    closing.value = false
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

.form-tip {
  margin-left: var(--space-2);
  font-size: 13px;
  color: var(--text-caption);
}

.cell-main {
  color: var(--text-body);
}

.cell-sub {
  font-size: 12px;
  color: var(--text-caption);
}

.cell-period {
  display: flex;
  flex-direction: column;
  line-height: 1.5;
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
</style>
