<!-- 员工人事 · 绩效考核（FR-3.24.03 / 14.5.101，表 performance_suggested；权重/阈值建议值待 Q-201 确认） -->
<template>
  <div class="ops-scope min-h bg-wt hr-performance">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">绩效考核</div>
        <div class="ops-page-desc">按周期登记指标得分，系统按规则加权计算总分与等级，确认后锁定</div>
      </div>
      <t-space>
        <t-button variant="outline" @click="showRules = true">查看计分规则</t-button>
        <t-button theme="primary" @click="handleAdd">新增绩效</t-button>
      </t-space>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="员工姓名" clearable class="wt-180" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="考核周期">
          <t-date-picker v-model="query.period" mode="month" :placeholder="'yyyy-MM'" clearable class="wt-160" />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.perfStatus" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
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
      <template #staffId="{ row }">{{ row.staffName || '--' }}</template>
      <template #period="{ row }"><span class="ops-num">{{ row.period || '--' }}</span></template>
      <template #score="{ row }"><span class="ops-num">{{ row.score ?? '--' }}</span></template>
      <template #grade="{ row }">
        <t-tag v-if="row.grade" :theme="GRADE_THEME[row.grade] || 'default'" variant="light">{{ row.grade }}</t-tag>
        <span v-else>--</span>
      </template>
      <template #perfStatus="{ row }">
        <t-tag :theme="row.perfStatus === '1' ? 'success' : 'default'" variant="light">
          {{ row.perfStatus === '1' ? '已确认' : '未确认' }}
        </t-tag>
      </template>
      <template #confirmTime="{ row }"><span class="ops-num">{{ row.confirmTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link v-if="row.perfStatus !== '1'" theme="success" @click="handleConfirm(row)">确认</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无绩效记录</div>
          <div class="ops-empty-desc">点击右上角「新增绩效」，为员工的某个考核周期登记指标得分</div>
        </div>
      </template>
    </t-table>

    <!-- 计分规则说明 -->
    <t-dialog v-model:visible="showRules" header="绩效计分规则" :footer="false" width="560px">
      <div v-if="rules" class="rules-box">
        <div class="rules-title">指标权重</div>
        <t-table :data="ruleItems" :columns="RULE_COLUMNS" row-key="code" size="small" />
        <div class="rules-title">等级阈值（总分 ≥ 阈值）</div>
        <t-descriptions :column="4" bordered size="small">
          <t-descriptions-item v-for="(v, k) in rules.thresholds || {}" :key="k" :label="k">{{ v }}</t-descriptions-item>
        </t-descriptions>
        <div class="rules-tip">权重与阈值来自运营配置中心（hr.performance.*），可在后台调整。</div>
      </div>
      <div v-else class="rules-tip">未配置计分规则，请联系管理员在运营配置中心维护 hr.performance.weights / thresholds。</div>
    </t-dialog>

    <!-- 新增 / 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="520px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑绩效' : '新增绩效' }}</div>
        <div class="drawer-sub">同一员工同一周期只允许一条记录</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rulesForm" :label-width="96" @submit="onSubmit">
        <t-form-item label="员工" name="staffId">
          <t-select v-model="form.staffId" placeholder="请选择员工" filterable class="wt-340">
            <t-option v-for="item in staffOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="考核周期" name="period">
          <t-date-picker v-model="form.period" mode="month" :placeholder="'yyyy-MM'" clearable class="wt-340" />
        </t-form-item>

        <t-form-item label="计分方式">
          <t-radio-group v-model="manualMode" @change="onModeChange">
            <t-radio :value="false">按指标加权</t-radio>
            <t-radio :value="true">手工总分</t-radio>
          </t-radio-group>
        </t-form-item>

        <template v-if="!manualMode">
          <div v-if="ruleItems.length" class="perf-items">
            <div v-for="item in ruleItems" :key="item.code" class="perf-row">
              <span class="perf-name">{{ item.name }}</span>
              <span class="perf-weight">权重 {{ item.weight }}</span>
              <t-input-number v-model="itemScores[item.code]" :min="0" :max="100" theme="normal" class="wt-120" />
            </div>
            <div class="perf-total">
              预估总分：<b class="ops-num">{{ previewTotal }}</b>
              <span class="perf-grade">等级 {{ previewGrade || '--' }}</span>
            </div>
          </div>
          <t-alert v-else theme="warning" message="未配置指标权重，请改用「手工总分」或先在运营配置中心配置 hr.performance.weights。" />
        </template>

        <t-form-item v-if="manualMode" label="手工总分" name="score">
          <t-input-number v-model="form.score" :min="0" :max="100" theme="normal" class="wt-340" />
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
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  confirmPerformance,
  getPerformanceInfo,
  getPerformancePage,
  getPerformanceRules,
  getStaffList,
  savePerformance,
  updatePerformance
} from '@/api/hr'

const STATUS_OPTIONS = [
  { value: '0', label: '未确认' },
  { value: '1', label: '已确认' }
]
const GRADE_THEME: Record<string, string> = {
  A: 'success',
  B: 'primary',
  C: 'warning',
  D: 'danger'
}

const COLUMNS = [
  { colKey: 'staffId', title: '员工', width: 120 },
  { colKey: 'period', title: '考核周期', width: 110 },
  { colKey: 'score', title: '总分', width: 90 },
  { colKey: 'grade', title: '等级', width: 80 },
  { colKey: 'perfStatus', title: '状态', width: 90 },
  { colKey: 'confirmTime', title: '确认时间', width: 170 },
  { colKey: 'remark', title: '备注', minWidth: 140 },
  { colKey: 'op', title: '操作', width: 140, fixed: 'right' }
]

const RULE_COLUMNS = [
  { colKey: 'code', title: '指标编码', width: 180 },
  { colKey: 'name', title: '指标名称', width: 160 },
  { colKey: 'weight', title: '权重', width: 100 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const formRef = ref<any>(null)
const showRules = ref(false)

const staffOptions = ref<Array<{ value: number | string; label: string }>>([])
const rules = ref<any>(null)
const ruleItems = ref<Array<{ code: string; name: string; weight: number }>>([])
const itemScores = ref<Record<string, number>>({})
const manualMode = ref(false)

const query = reactive<Record<string, any>>({
  keyword: '',
  period: undefined,
  perfStatus: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const form = reactive<Record<string, any>>({
  id: undefined,
  staffId: undefined,
  period: undefined,
  score: undefined,
  remark: ''
})

const rulesForm = {
  staffId: [{ required: true, message: '请选择员工', trigger: 'change' }],
  period: [{ required: true, message: '请选择考核周期', trigger: 'change' }]
}

const loadRules = async () => {
  try {
    const res: any = await getPerformanceRules()
    rules.value = res?.data || null
    ruleItems.value = (rules.value?.weights as any[]) || []
    itemScores.value = {}
    ruleItems.value.forEach((w: any) => {
      itemScores.value[w.code] = 0
    })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '计分规则加载失败')
  }
}

const thresholdEntries = computed(() => Object.entries(rules.value?.thresholds || {}))

const previewTotal = computed(() => {
  let sum = 0
  ruleItems.value.forEach((w: any) => {
    sum += Number(itemScores.value[w.code] || 0) * Number(w.weight || 0)
  })
  return Math.round(sum * 100) / 100
})

const previewGrade = computed(() => {
  const entries = [...thresholdEntries.value].sort((a: any, b: any) => Number(b[1]) - Number(a[1]))
  for (const [grade, threshold] of entries) {
    if (previewTotal.value >= Number(threshold)) {
      return grade
    }
  }
  return ''
})

watch(ruleItems, (items) => {
  const next: Record<string, number> = {}
  ;(items || []).forEach((w: any) => {
    next[w.code] = itemScores.value[w.code] ?? 0
  })
  itemScores.value = next
})

const onModeChange = () => {
  // 切换计分方式不清空用户已填数据，返回时保留
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getPerformancePage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      period: query.period || undefined,
      perfStatus: query.perfStatus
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
  query.period = undefined
  query.perfStatus = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.staffId = undefined
  form.period = undefined
  form.score = undefined
  form.remark = ''
  manualMode.value = false
  const next: Record<string, number> = {}
  ruleItems.value.forEach((w: any) => {
    next[w.code] = 0
  })
  itemScores.value = next
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  resetForm()
  try {
    const res: any = await getPerformanceInfo(row.id)
    const data = res?.data || {}
    form.id = data.id
    form.staffId = data.staffId
    form.period = data.period || undefined
    form.remark = data.remark || ''
    const items: any[] = Array.isArray(data.indicatorItems) ? data.indicatorItems : []
    if (items.length) {
      manualMode.value = false
      items.forEach((it: any) => {
        if (ruleItems.value.some((w: any) => w.code === it.code)) {
          itemScores.value[it.code] = Number(it.score) || 0
        }
      })
      // 配置中缺失的指标补零行，便于对照
      ruleItems.value.forEach((w: any) => {
        if (!(w.code in itemScores.value)) {
          itemScores.value[w.code] = 0
        }
      })
    } else {
      manualMode.value = true
      form.score = data.score ?? undefined
    }
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取绩效明细失败')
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
      staffId: form.staffId,
      period: form.period,
      remark: form.remark || undefined
    }
    if (manualMode.value) {
      payload.score = form.score ?? undefined
    } else {
      payload.items = ruleItems.value.map((w: any) => ({
        code: w.code,
        name: w.name,
        score: itemScores.value[w.code] ?? 0
      }))
    }
    if (form.id) {
      payload.id = form.id
      await updatePerformance(payload)
      MessagePlugin.success('已保存')
    } else {
      await savePerformance(payload)
      MessagePlugin.success('已新增')
    }
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleConfirm = async (row: any) => {
  try {
    await confirmPerformance(row.id)
    MessagePlugin.success('已确认')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '确认失败')
  }
}

onMounted(async () => {
  try {
    const staffRes: any = await getStaffList()
    ;(staffOptions as any).value = (staffRes?.data || []).map((s: any) => ({ value: s.id, label: s.name }))
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '员工列表加载失败')
  }
  await loadRules()
  await loadList()
})
</script>

<style lang="less" scoped>
.perf-items {
  margin-bottom: 12px;
}
.perf-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px dashed var(--td-border-level-1-color, #e7e7e7);

  .perf-name {
    width: 120px;
    font-size: 13px;
  }

  .perf-weight {
    color: var(--td-text-color-secondary, #888);
    font-size: 12px;
  }
}
.perf-total {
  padding-top: 10px;
  font-size: 13px;

  .perf-grade {
    margin-left: 16px;
  }
}
.rules-box {
  .rules-title {
    font-weight: 600;
    margin: 8px 0;
  }

  .rules-tip {
    margin-top: 12px;
    color: var(--td-text-color-secondary, #888);
    font-size: 12px;
  }
}
</style>
