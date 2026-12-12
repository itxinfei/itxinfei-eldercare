<!-- 合规监管 · 膳食配餐 · 配餐计划（14.5 FR-3.30.10；只做后厨配餐与执行留痕，不含家属点餐） -->
<template>
  <div class="ops-scope min-h bg-wt meal-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">配餐计划</div>
        <div class="page-desc">按周起始日与在住老人等级生成膳食类别与餐次明细；发布后方可登记执行，类别/营养目标全部走运营配置</div>
      </div>
      <t-button theme="primary" @click="openGenerate">生成计划</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="等级 / 膳食类别" clearable class="wt-200" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="膳食类别">
          <t-select v-model="query.mealType" placeholder="全部" clearable class="wt-140">
            <t-option v-for="item in MEAL_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in PLAN_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="周起始">
          <t-date-range-picker v-model="weekRange" :placeholder="['开始', '结束']" clearable />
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
      <template #weekStart="{ row }"><span class="num">{{ row.weekStart || '--' }}</span></template>
      <template #levelName="{ row }">{{ row.levelName || '--' }}</template>
      <template #mealType="{ row }">
        <t-tag theme="primary" variant="light">{{ row.mealType || '--' }}</t-tag>
      </template>
      <template #nutritionTarget="{ row }">
        <span class="cell-json" :title="row.nutritionTarget">{{ nutritionText(row.nutritionTarget) }}</span>
      </template>
      <template #sampleRetention="{ row }">{{ row.sampleRetention === '1' ? '留样' : '不留样' }}</template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">{{ statusName(row.status) }}</t-tag>
      </template>
      <template #publishTime="{ row }"><span class="num">{{ row.publishTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">查看</t-link>
          <t-link v-if="row.status === '0'" theme="success" @click="handlePublish(row)">发布</t-link>
          <t-link
            v-if="row.status === '1' || row.status === '2'"
            theme="primary"
            @click="handleExecute(row)"
          >
            执行登记
          </t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无配餐计划</div>
          <div class="empty-desc">点击右上角「生成计划」，按周起始日为在住老人生成膳食类别与餐次明细</div>
        </div>
      </template>
    </t-table>

    <!-- 生成计划 -->
    <t-dialog v-model:visible="generateVisible" header="生成周配餐计划" width="480px" @confirm="confirmGenerate">
      <t-form ref="generateFormRef" :data="generateForm" :rules="generateRules" :label-width="96">
        <t-form-item label="周起始日" name="weekStart">
          <t-date-picker v-model="generateForm.weekStart" placeholder="请选择周起始日" clearable class="wt-240" />
        </t-form-item>
        <t-form-item label="护理等级" name="levelNames">
          <t-select
            v-model="generateForm.levelNames"
            placeholder="不选则全部在住等级"
            multiple
            clearable
            filterable
            class="wt-240"
          >
            <t-option v-for="item in levelOptions" :key="item" :label="item" :value="item" />
          </t-select>
          <span class="form-tip">缺膳食类别配置的等级会被整体拒绝并告警</span>
        </t-form-item>
      </t-form>
      <div v-if="generateResult" class="gen-result">
        <div class="gen-line">
          新增 {{ generateResult.generated }} 条 · 已存在跳过 {{ generateResult.duplicated }} 条
        </div>
        <ul v-if="generateResult.warnings && generateResult.warnings.length" class="gen-warn">
          <li v-for="(w, idx) in generateResult.warnings" :key="idx">{{ w }}</li>
        </ul>
      </div>
    </t-dialog>

    <!-- 详情：明细维护 + 执行登记 -->
    <t-drawer
      :visible="detailVisible"
      :footer="false"
      size="720px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">配餐计划详情</div>
        <div class="drawer-sub">类别与营养目标来自运营配置快照（meal.*），草稿阶段可改菜品明细；执行登记追加写</div>
      </div>
      <div v-if="detailLoading" class="detail-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="section-title">计划信息</div>
        <div class="desc-grid">
          <div class="desc-item">
            <span class="desc-label">周起始日</span>
            <span class="desc-value num">{{ detail.weekStart || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">护理等级</span>
            <span class="desc-value">{{ detail.levelName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">膳食类别</span>
            <span class="desc-value">{{ detail.mealType || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">状态</span>
            <span class="desc-value">{{ statusName(detail.status) }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">营养目标</span>
            <span class="desc-value">{{ nutritionText(detail.nutritionTarget) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">是否留样</span>
            <span class="desc-value">{{ detail.sampleRetention === '1' ? '留样' : '不留样' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">发布时间</span>
            <span class="desc-value num">{{ detail.publishTime || '--' }}</span>
          </div>
        </div>

        <div class="section-title">餐次明细{{ canEdit ? '（可编辑）' : '（已发布，只读）' }}</div>
        <t-table :data="detail.items || []" :columns="ITEM_COLUMNS" row-key="mealTime" size="small" :pagination="false">
          <template #mealTimeName="{ row }">{{ row.mealTimeName || '--' }}</template>
          <template #dish="{ row }">
            <t-input v-if="canEdit" v-model="row.dish" placeholder="菜品" size="small" clearable />
            <span v-else>{{ row.dish || '--' }}</span>
          </template>
          <template #sampleRetention="{ row }">
            <t-switch v-if="canEdit" v-model="row.sampleRetention" :custom-value="['1', '0']" size="small" />
            <span v-else>{{ row.sampleRetention === '1' ? '留样' : '不留样' }}</span>
          </template>
          <template #empty>
            <div class="detail-empty">暂无明细</div>
          </template>
        </t-table>
        <div v-if="canEdit" class="drawer-footer">
          <t-button theme="default" @click="detailVisible = false">关闭</t-button>
          <t-button theme="primary" :loading="saving" @click="confirmSaveItems">保存明细</t-button>
        </div>

        <template v-if="canExecute">
          <div class="section-title">执行登记</div>
          <t-form ref="executeFormRef" :data="executeForm" :rules="executeRules" :label-width="96">
            <t-form-item label="执行日期" name="executeDate">
              <t-date-picker v-model="executeForm.executeDate" placeholder="默认今日" clearable class="wt-200" />
            </t-form-item>
            <t-form-item label="餐次" name="mealTime">
              <t-select v-model="executeForm.mealTime" placeholder="请选择餐次" clearable class="wt-200">
                <t-option v-for="item in MEAL_TIME_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </t-select>
            </t-form-item>
            <t-form-item label="实际供餐">
              <t-textarea
                v-model="executeForm.actual"
                :autosize="{ minRows: 2, maxRows: 4 }"
                placeholder="选填；实际菜品与数量"
                class="wt-400"
              />
            </t-form-item>
            <t-form-item label="是否异常">
              <t-radio-group v-model="executeForm.abnormal">
                <t-radio value="0">无异常</t-radio>
                <t-radio value="1">有异常</t-radio>
              </t-radio-group>
            </t-form-item>
            <t-form-item v-if="executeForm.abnormal === '1'" label="异常说明" name="abnormalDesc">
              <t-textarea
                v-model="executeForm.abnormalDesc"
                :autosize="{ minRows: 2, maxRows: 4 }"
                placeholder="必填；异常情况与处置"
                class="wt-400"
              />
            </t-form-item>
            <t-form-item label="证据附件">
              <t-textarea
                v-model="executeForm.evidence"
                :autosize="{ minRows: 2, maxRows: 3 }"
                placeholder="选填；OSS key，多个用英文逗号分隔"
                class="wt-400"
              />
            </t-form-item>
          </t-form>
          <div class="drawer-footer">
            <t-button theme="primary" :loading="executing" @click="confirmExecute">提交登记</t-button>
          </div>
        </template>
      </template>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  MEAL_TIME_OPTIONS,
  PLAN_STATUS_OPTIONS,
  executeMeal,
  generateMealPlan,
  getMealLevelOptions,
  getMealPlanInfo,
  getMealPlanPage,
  publishMealPlan,
  saveMealItems
} from '@/api/meal'

const STATUS_THEME: Record<string, string> = {
  '0': 'default',
  '1': 'success',
  '2': 'warning',
  '3': 'success',
  '4': 'danger'
}

/** 常用膳食类别选项（与配置 meal.dietCategoryMap 取值域一致，仅用于筛选） */
const MEAL_TYPE_OPTIONS = [
  '普食',
  '软食',
  '半流质',
  '流质',
  '匀浆膳',
  '低盐低糖',
  '低嘌呤',
  '糖尿病膳食'
].map((v) => ({ value: v, label: v }))

const COLUMNS = [
  { colKey: 'weekStart', title: '周起始日', width: 96 },
  { colKey: 'levelName', title: '护理等级', width: 88 },
  { colKey: 'mealType', title: '膳食类别', width: 92 },
  { colKey: 'nutritionTarget', title: '营养目标', minWidth: 150 },
  { colKey: 'sampleRetention', title: '留样', width: 72 },
  { colKey: 'status', title: '状态', width: 76 },
  { colKey: 'publishTime', title: '发布时间', width: 150 },
  { colKey: 'op', title: '操作', width: 168 }
]

const ITEM_COLUMNS = [
  { colKey: 'mealTimeName', title: '餐次', width: 84 },
  { colKey: 'dish', title: '菜品', minWidth: 200 },
  { colKey: 'sampleRetention', title: '留样', width: 96 }
]

const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const query = reactive<Record<string, any>>({
  keyword: '',
  mealType: undefined,
  status: undefined
})
const weekRange = ref<string[]>([])

// 生成
const generateVisible = ref(false)
const generateFormRef = ref<any>(null)
const generating = ref(false)
const levelOptions = ref<string[]>([])
const blankGenerate = () => ({ weekStart: '', levelNames: [] as string[] })
const generateForm = reactive<Record<string, any>>(blankGenerate())
const generateRules = {
  weekStart: [{ required: true, message: '请选择周起始日', trigger: 'change' }]
}
const generateResult = ref<{ generated: number; duplicated: number; warnings?: string[] } | null>(null)

// 详情 / 明细
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)
const saving = ref(false)

// 执行登记
const executeFormRef = ref<any>(null)
const executing = ref(false)
const blankExecute = () => ({
  executeDate: '',
  mealTime: undefined as string | undefined,
  actual: '',
  abnormal: '0',
  abnormalDesc: '',
  evidence: ''
})
const executeForm = reactive<Record<string, any>>(blankExecute())
const executeRules = {
  executeDate: [{ required: true, message: '请选择执行日期', trigger: 'change' }],
  mealTime: [{ required: true, message: '请选择餐次', trigger: 'change' }],
  abnormalDesc: [
    {
      validator: (val: string) => executeForm.abnormal !== '1' || !!val,
      message: '请填写异常说明'
    }
  ]
}

const statusName = (code?: string) => PLAN_STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'

/** 营养目标 JSON 压成一行可读文案（前端只读展示，口径唯一） */
const fmtVal = (v: any): string => {
  if (v && typeof v === 'object') {
    return Object.entries(v)
      .map(([k, x]) => `${k} ${fmtVal(x)}`)
      .join(' / ')
  }
  return String(v)
}

const nutritionText = (raw?: string): string => {
  if (!raw) {
    return '--'
  }
  try {
    const obj = JSON.parse(raw)
    return Object.keys(obj)
      .map((k) => `${k} ${fmtVal(obj[k])}`)
      .join('；')
  } catch {
    return raw
  }
}

const canEdit = computed(() => detail.value?.status === '0')
const canExecute = computed(() => detail.value?.status === '1' || detail.value?.status === '2')

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getMealPlanPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      mealType: query.mealType,
      status: query.status,
      weekFrom: weekRange.value?.[0] || undefined,
      weekTo: weekRange.value?.[1] || undefined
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
  query.mealType = undefined
  query.status = undefined
  weekRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const openGenerate = async () => {
  Object.assign(generateForm, blankGenerate())
  generateResult.value = null
  generateVisible.value = true
  try {
    const res: any = await getMealLevelOptions()
    levelOptions.value = res?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取等级列表失败')
  }
}

const confirmGenerate = async () => {
  const validate = await generateFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  generating.value = true
  try {
    const res: any = await generateMealPlan({
      weekStart: generateForm.weekStart,
      levelNames: generateForm.levelNames?.length ? generateForm.levelNames : undefined
    })
    generateResult.value = res?.data || null
    MessagePlugin.success(`生成完成：新增 ${generateResult.value?.generated ?? 0} 条`)
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '生成失败')
  } finally {
    generating.value = false
  }
}

const handlePublish = async (row: any) => {
  try {
    await publishMealPlan(row.id)
    MessagePlugin.success('计划已发布')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '发布失败')
  }
}

const handleDetail = async (row: any) => {
  detail.value = null
  Object.assign(executeForm, blankExecute())
  detailLoading.value = true
  detailVisible.value = true
  try {
    const res: any = await getMealPlanInfo(row.id)
    detail.value = res?.data || null
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
  } finally {
    detailLoading.value = false
  }
}

const handleExecute = async (row: any) => {
  await handleDetail(row)
  executeForm.executeDate = row.weekStart || ''
  detailVisible.value = true
}

const confirmSaveItems = async () => {
  if (!detail.value || saving.value) {
    return
  }
  saving.value = true
  try {
    await saveMealItems({
      planId: detail.value.id,
      items: (detail.value.items || []).map((it: any) => ({
        mealTime: it.mealTime,
        dish: it.dish,
        sampleRetention: it.sampleRetention,
        remark: it.remark
      }))
    })
    MessagePlugin.success('明细已保存')
    const res: any = await getMealPlanInfo(detail.value.id)
    detail.value = res?.data || detail.value
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const confirmExecute = async () => {
  if (!detail.value || executing.value) {
    return
  }
  const validate = await executeFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  executing.value = true
  try {
    await executeMeal({
      planId: detail.value.id,
      executeDate: executeForm.executeDate || undefined,
      mealTime: executeForm.mealTime,
      actual: executeForm.actual || undefined,
      abnormal: executeForm.abnormal,
      abnormalDesc: executeForm.abnormal === '1' ? executeForm.abnormalDesc : undefined,
      evidence: executeForm.evidence || undefined
    })
    MessagePlugin.success('执行登记已提交')
    Object.assign(executeForm, blankExecute())
    const res: any = await getMealPlanInfo(detail.value.id)
    detail.value = res?.data || detail.value
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '提交失败')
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

.num {
  font-variant-numeric: tabular-nums;
}

.form-tip {
  margin-left: var(--space-2);
  font-size: 13px;
  color: var(--text-caption);
}

.cell-json {
  color: var(--text-body);
  word-break: break-all;
}

.gen-result {
  margin-top: var(--space-2);

  .gen-line {
    font-size: 14px;
    color: var(--text-body);
  }

  .gen-warn {
    margin-top: var(--space-1);
    padding-left: var(--space-3);
    font-size: 13px;
    color: var(--danger);
    list-style: disc;
  }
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
