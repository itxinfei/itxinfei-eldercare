<!-- 合规监管 · 能力评估台账（14.5 FR-3.30.01 / FR-3.30.02；口径待业务确认项见需求文档 Q-233/Q-234） -->
<template>
  <div class="ops-scope min-h bg-wt assessment-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">评估台账</div>
        <div class="page-desc">入院 / 出院 / 周期复评记录；提交后生成版本快照，确认后按配置周期自动生成复评计划</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新建评估</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="老人姓名 / 评估单号" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="评估类型">
          <t-select v-model="query.assessmentType" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="创建日期">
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
      <template #assessmentNo="{ row }"><span class="mono">{{ row.assessmentNo || '--' }}</span></template>
      <template #elderName="{ row }">{{ row.elderName || '--' }}</template>
      <template #assessmentType="{ row }">
        <t-tag variant="light">{{ typeName(row.assessmentType) }}</t-tag>
      </template>
      <template #totalScore="{ row }"><span class="num">{{ row.totalScore ?? '--' }}</span></template>
      <template #careLevel="{ row }">{{ row.careLevel || '--' }}</template>
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ statusName(row.status) }}
        </t-tag>
      </template>
      <template #assessorName="{ row }">{{ row.assessorName || '--' }}</template>
      <template #nextReviewDate="{ row }"><span class="num">{{ row.nextReviewDate || '--' }}</span></template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
          <t-link v-if="row.status === '0'" @click="handleEdit(row)">编辑</t-link>
          <t-link v-if="row.status === '0'" theme="success" @click="handleSubmit(row)">提交</t-link>
          <t-link v-if="row.status === '1'" theme="success" @click="handleConfirm(row)">确认</t-link>
          <t-link v-if="row.status === '0'" theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无评估记录</div>
          <div class="empty-desc">点击右上角「新建评估」为老人建立第一份能力评估</div>
        </div>
      </template>
    </t-table>

    <!-- 新建 / 编辑草稿抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="560px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑评估草稿' : '新建评估' }}</div>
        <div class="drawer-sub">带 * 为必填；提交时校验维度齐全与分值域，确认后自动生成复评计划</div>
      </div>
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="评估对象" name="elderId">
          <t-select v-model="form.elderId" placeholder="请选择老人" filterable class="wt-400">
            <t-option v-for="item in elderOptions" :key="item.id" :label="item.name" :value="item.id" />
          </t-select>
        </t-form-item>
        <t-form-item label="评估类型" name="assessmentType">
          <t-select v-model="form.assessmentType" placeholder="请选择" class="wt-400">
            <t-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="评估总分" name="totalScore">
          <t-input-number v-model="form.totalScore" :min="0" :max="50" theme="normal" placeholder="0–50，提交时必填" class="wt-120" />
          <span class="form-tip">既有口径 0–50，用于反算护理等级</span>
        </t-form-item>
        <t-form-item label="评估结论" name="conclusion">
          <t-textarea v-model="form.conclusion" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="选填；出院类型建议填写出院小结" class="wt-400" />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea v-model="form.remark" :autosize="{ minRows: 2, maxRows: 3 }" placeholder="选填" class="wt-400" />
        </t-form-item>
        <t-form-item label="维度得分">
          <div class="dim-box">
            <div v-if="!dimensionConfigs.length" class="dim-empty">
              未配置评估维度，请先在「运营配置中心」维护字典 assessment_dimension
            </div>
            <div v-for="cfg in dimensionConfigs" :key="cfg.dimensionCode" class="dim-row">
              <span class="dim-name">{{ cfg.dimensionName }}</span>
              <t-input-number
                v-model="dimensionScore[cfg.dimensionCode]"
                :min="cfg.minScore"
                :max="cfg.maxScore"
                theme="normal"
                class="wt-120"
              />
              <span class="form-tip">{{ cfg.minScore }}–{{ cfg.maxScore }} 分</span>
            </div>
          </div>
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存草稿</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 详情抽屉 -->
    <t-drawer
      :visible="detailVisible"
      :header="false"
      :footer="false"
      size="720px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">评估详情</div>
        <div class="drawer-sub">历史版本只读；如需修改请新建评估</div>
      </div>
      <template v-if="detail">
        <div class="section-title">基本信息</div>
        <!-- 自绘描述网格：tdesign-vue-next@0.25.0 未提供 Descriptions 组件，不能用 t-descriptions -->
        <div class="desc-grid">
          <div class="desc-item">
            <span class="desc-label">评估单号</span>
            <span class="desc-value">{{ detail.assessmentNo || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">评估对象</span>
            <span class="desc-value">{{ detail.elderName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">评估类型</span>
            <span class="desc-value">{{ typeName(detail.assessmentType) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">版本号</span>
            <span class="desc-value">{{ detail.versionNo ?? '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">评估总分</span>
            <span class="desc-value">{{ detail.totalScore ?? '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">护理等级</span>
            <span class="desc-value">{{ detail.careLevel || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">状态</span>
            <span class="desc-value">{{ statusName(detail.status) }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">评估人</span>
            <span class="desc-value">{{ detail.assessorName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">确认人</span>
            <span class="desc-value">{{ detail.confirmOperatorName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">确认时间</span>
            <span class="desc-value">{{ detail.confirmTime || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">复评周期</span>
            <span class="desc-value">{{ detail.reviewCycleDays != null ? `${detail.reviewCycleDays} 天` : '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">下次复评</span>
            <span class="desc-value">{{ detail.nextReviewDate || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">创建时间</span>
            <span class="desc-value">{{ detail.createTime || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">评估结论</span>
            <span class="desc-value">{{ detail.conclusion || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">备注</span>
            <span class="desc-value">{{ detail.remark || '--' }}</span>
          </div>
        </div>

        <div class="section-title">维度取值</div>
        <t-table :data="detail.dimensions || []" :columns="DIM_COLUMNS" row-key="id" size="small" :pagination="false">
          <template #score="{ row }">{{ row.score ?? '--' }}</template>
          <template #nationalCode="{ row }">{{ row.nationalCode || '待配置' }}</template>
          <template #empty>
            <div class="detail-empty">暂无维度取值（草稿尚未填写）</div>
          </template>
        </t-table>

        <div class="section-title">版本快照（只读）</div>
        <div v-if="detail.versions && detail.versions.length" class="version-list">
          <div v-for="v in detail.versions" :key="v.id" class="version-row">
            <div class="version-meta">
              <span class="version-no">v{{ v.versionNo }}</span>
              <span>{{ v.operatorName || '--' }} · {{ v.createTime || '--' }}</span>
            </div>
            <pre class="snapshot">{{ v.snapshot }}</pre>
          </div>
        </div>
        <div v-else class="detail-empty">暂无版本快照（提交后生成）</div>

        <!-- FR-3.30.03 结论联动：建议制 + 状态留痕，不落既有护理计划表 -->
        <div class="section-title">联动建议</div>
        <div v-if="linkLoading" class="detail-empty">联动留痕加载中…</div>
        <div v-else-if="!currentLink" class="detail-empty">
          <p class="link-empty-text">暂无联动建议<span v-if="detail.status === '2'">，可按评估结论生成护理计划建议与巡查频次</span></p>
          <t-button
            v-if="detail.status === '2'"
            size="small"
            theme="primary"
            variant="outline"
            :disabled="linkOperating"
            @click="handleLinkPlan"
          >
            生成建议
          </t-button>
        </div>
        <div v-else class="link-box">
          <div class="link-head">
            <t-tag :theme="LINK_STATUS_THEME[currentLink.status || '0'] || 'default'" variant="light">
              {{ linkStatusName(currentLink.status) }}
            </t-tag>
            <span class="form-tip">依据评估 v{{ currentLink.versionNo ?? '--' }} · {{ currentLink.createTime || '--' }}</span>
          </div>
          <div class="desc-grid">
            <div class="desc-item">
              <span class="desc-label">护理等级</span>
              <span class="desc-value">{{ currentLink.levelName || '--' }}</span>
            </div>
            <div class="desc-item">
              <span class="desc-label">巡查频次</span>
              <span class="desc-value">{{ currentLink.patrolFreq || '--' }}</span>
            </div>
            <div class="desc-item span-2">
              <span class="desc-label">计划建议项</span>
              <span class="desc-value link-plan-tags">
                <t-tag
                  v-for="(p, idx) in planItemList(currentLink)"
                  :key="idx"
                  variant="light"
                  size="small"
                  class="plan-tag"
                >
                  {{ p.item }}<span v-if="p.freq" class="plan-freq">{{ p.freq }}</span>
                </t-tag>
                <span v-if="!planItemList(currentLink).length" class="form-tip">未配置</span>
              </span>
            </div>
            <div class="desc-item">
              <span class="desc-label">告知授权</span>
              <span class="desc-value">{{ CONSENT_STATUS_NAME[currentLink.consentStatus || '0'] || '--' }}</span>
            </div>
            <div class="desc-item">
              <span class="desc-label">确认人</span>
              <span class="desc-value">{{ currentLink.confirmOperatorName || '--' }}</span>
            </div>
            <div class="desc-item">
              <span class="desc-label">确认时间</span>
              <span class="desc-value">{{ currentLink.confirmTime || '--' }}</span>
            </div>
            <div class="desc-item">
              <span class="desc-label">告知人</span>
              <span class="desc-value">{{ currentLink.notifyOperatorName || '--' }}</span>
            </div>
            <div class="desc-item span-2">
              <span class="desc-label">备注</span>
              <span class="desc-value">{{ currentLink.remark || '--' }}</span>
            </div>
          </div>
          <div class="link-actions">
            <t-button
              v-if="detail.status === '2'"
              size="small"
              theme="primary"
              variant="outline"
              :disabled="linkOperating"
              @click="handleLinkPlan"
            >
              生成建议
            </t-button>
            <t-button
              v-if="currentLink.status === '1'"
              size="small"
              theme="success"
              :loading="linkOperating"
              @click="handleLinkConfirm"
            >
              确认建议
            </t-button>
            <t-button
              v-if="detail.status === '2' && currentLink.status !== '3'"
              size="small"
              theme="warning"
              variant="outline"
              :disabled="linkOperating"
              @click="handleLinkRebuild"
            >
              重新联动
            </t-button>
            <t-button
              v-if="currentLink.status === '2'"
              size="small"
              theme="primary"
              :loading="linkOperating"
              @click="handleLinkNotify"
            >
              标记已告知
            </t-button>
          </div>
        </div>

        <template v-if="historyLinks.length">
          <div class="section-title">留痕（含历史）</div>
          <t-table :data="historyLinks" :columns="LINK_COLUMNS" row-key="id" size="small" :pagination="false">
            <template #status="{ row }">
              <t-tag :theme="LINK_STATUS_THEME[row.status || '0'] || 'default'" variant="light" size="small">
                {{ linkStatusName(row.status) }}
              </t-tag>
            </template>
            <template #levelName="{ row }">{{ row.levelName || '--' }}</template>
            <template #patrolFreq="{ row }">{{ row.patrolFreq || '--' }}</template>
            <template #activeFlag="{ row }">
              <t-tag v-if="row.activeFlag === '0'" variant="light" size="small">历史</t-tag>
            </template>
            <template #createTime="{ row }"><span class="num">{{ row.createTime || '--' }}</span></template>
            <template #empty>
              <div class="detail-empty">暂无历史留痕</div>
            </template>
          </t-table>
        </template>
      </template>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      body="删除后不可恢复，仅草稿态可删除。确定删除该评估吗？"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getOldManList } from '@/api/oldMan'
import { getDictData } from '@/api/hr'
import {
  LINK_STATUS_OPTIONS,
  confirmAssessment,
  confirmAssessmentLink,
  getAssessmentInfo,
  getAssessmentPage,
  getAssessmentTrace,
  getDimensionConfig,
  linkAssessmentPlan,
  notifyAssessmentLink,
  rebuildAssessmentLink,
  removeAssessment,
  saveAssessment,
  submitAssessment,
  updateAssessment,
  type AssessmentLinkItem
} from '@/api/assessment'

const STATUS_OPTIONS = [
  { value: '0', label: '草稿' },
  { value: '1', label: '已提交' },
  { value: '2', label: '已确认' },
  { value: '3', label: '已复评' }
]
const STATUS_THEME: Record<string, string> = {
  '0': 'default',
  '1': 'primary',
  '2': 'success',
  '3': 'warning'
}

// FR-3.30.03 联动状态
const LINK_STATUS_THEME: Record<string, string> = {
  '0': 'default',
  '1': 'primary',
  '2': 'success',
  '3': 'warning'
}
const LINK_STATUS_NAME: Record<string, string> = Object.fromEntries(
  LINK_STATUS_OPTIONS.map((s) => [s.value, s.label])
)
const CONSENT_STATUS_NAME: Record<string, string> = {
  '0': '未校验',
  '1': '已授权',
  '2': '未授权'
}

const COLUMNS = [
  { colKey: 'assessmentNo', title: '评估单号', width: 190 },
  { colKey: 'elderName', title: '老人', width: 90 },
  { colKey: 'assessmentType', title: '类型', width: 84 },
  { colKey: 'totalScore', title: '总分', width: 70 },
  { colKey: 'careLevel', title: '护理等级', width: 96 },
  { colKey: 'status', title: '状态', width: 88 },
  { colKey: 'assessorName', title: '评估人', width: 100 },
  { colKey: 'nextReviewDate', title: '下次复评', width: 110 },
  { colKey: 'op', title: '操作', width: 230, fixed: 'right' }
]

const DIM_COLUMNS = [
  { colKey: 'dimensionName', title: '维度', minWidth: 140 },
  { colKey: 'score', title: '得分', width: 90 },
  { colKey: 'nationalCode', title: '国标映射', width: 140 }
]

// FR-3.30.03 联动留痕表
const LINK_COLUMNS = [
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'levelName', title: '护理等级', width: 100 },
  { colKey: 'patrolFreq', title: '巡查频次', width: 110 },
  { colKey: 'activeFlag', title: '版本', width: 70 },
  { colKey: 'createTime', title: '生成时间', width: 160 },
  { colKey: 'remark', title: '备注', minWidth: 180 }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const detailVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const detail = ref<any>(null)
const formRef = ref<any>(null)
const linkList = ref<AssessmentLinkItem[]>([])
const linkLoading = ref(false)
const linkOperating = ref(false)

const typeOptions = ref<Array<{ value: string; label: string }>>([])
const elderOptions = ref<any[]>([])
const dimensionConfigs = ref<any[]>([])
const dimensionScore = reactive<Record<string, number | undefined>>({})

const query = reactive<Record<string, any>>({
  keyword: '',
  assessmentType: undefined,
  status: undefined
})
const dateRange = ref<string[]>([])
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const emptyForm = () => ({
  id: undefined,
  elderId: undefined,
  assessmentType: '1',
  totalScore: undefined,
  conclusion: '',
  remark: ''
})
const form = reactive<Record<string, any>>(emptyForm())
const rules = {
  elderId: [{ required: true, message: '请选择评估对象', trigger: 'change' }],
  assessmentType: [{ required: true, message: '请选择评估类型', trigger: 'change' }]
}

const statusName = (code: string) => STATUS_OPTIONS.find((s) => s.value === code)?.label || code || '--'
const typeName = (code: string) => typeOptions.value.find((t) => t.value === code)?.label || code || '--'
const linkStatusName = (code?: string) => (code ? LINK_STATUS_NAME[code] || code : '--')

/** 当前有效联动建议（active_flag=1），无则 undefined */
const currentLink = computed(() => linkList.value.find((l) => l.activeFlag === '1'))
/** 历史留痕（active_flag=0） */
const historyLinks = computed(() => linkList.value.filter((l) => l.activeFlag !== '1'))

/** 计划项 JSON 解析：容错降级为原文一行 */
const planItemList = (row?: AssessmentLinkItem): Array<{ item: string; freq: string }> => {
  if (!row?.planItems) {
    return []
  }
  try {
    const parsed = JSON.parse(row.planItems)
    return Array.isArray(parsed) ? parsed : [{ item: row.planItems, freq: '' }]
  } catch {
    return [{ item: row.planItems, freq: '' }]
  }
}

const loadOptions = async () => {
  try {
    const [typeRes, elderRes, dimRes]: any[] = await Promise.all([
      getDictData('assessment_type'),
      getOldManList(),
      getDimensionConfig()
    ])
    typeOptions.value = (typeRes?.data || []).map((d: any) => ({ value: d.dictValue, label: d.dictLabel }))
    const elderData = elderRes?.data || {}
    elderOptions.value = elderData?.records || elderData || []
    dimensionConfigs.value = dimRes?.data || []
    dimensionConfigs.value.forEach((c: any) => {
      dimensionScore[c.dimensionCode] = undefined
    })
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '基础数据加载失败')
  }
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getAssessmentPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      assessmentType: query.assessmentType,
      status: query.status,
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
  query.assessmentType = undefined
  query.status = undefined
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const buildDimensions = () =>
  dimensionConfigs.value.map((c: any) => ({
    dimensionCode: c.dimensionCode,
    score: dimensionScore[c.dimensionCode]
  }))

const resetForm = () => {
  Object.assign(form, emptyForm())
  dimensionConfigs.value.forEach((c: any) => {
    dimensionScore[c.dimensionCode] = undefined
  })
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  resetForm()
  try {
    const res: any = await getAssessmentInfo(row.id)
    const data = res?.data || {}
    Object.assign(form, {
      id: data.id,
      elderId: data.elderId,
      assessmentType: data.assessmentType,
      totalScore: data.totalScore,
      conclusion: data.conclusion || '',
      remark: data.remark || ''
    })
    const filled: Record<string, number> = {}
    ;(data.dimensions || []).forEach((d: any) => {
      if (d.score != null) {
        filled[d.dimensionCode] = d.score
      }
    })
    dimensionConfigs.value.forEach((c: any) => {
      dimensionScore[c.dimensionCode] = filled[c.dimensionCode]
    })
    drawerVisible.value = true
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取评估详情失败')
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
      elderId: form.elderId,
      assessmentType: form.assessmentType,
      totalScore: form.totalScore ?? undefined,
      conclusion: form.conclusion || undefined,
      remark: form.remark || undefined,
      dimensions: buildDimensions()
    }
    if (form.id) {
      payload.id = form.id
      await updateAssessment(payload)
    } else {
      await saveAssessment(payload)
    }
    MessagePlugin.success('草稿已保存')
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleSubmit = async (row: any) => {
  try {
    await submitAssessment(row.id)
    MessagePlugin.success('已提交并生成版本快照')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '提交失败')
  }
}

const handleConfirm = async (row: any) => {
  try {
    await confirmAssessment(row.id)
    MessagePlugin.success('已确认，复评计划已生成')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '确认失败')
  }
}

const handleDetail = async (row: any) => {
  detail.value = null
  linkList.value = []
  linkLoading.value = true
  detailVisible.value = true
  try {
    const [infoRes, traceRes]: any[] = await Promise.all([
      getAssessmentInfo(row.id),
      getAssessmentTrace(row.id)
    ])
    detail.value = infoRes?.data || null
    linkList.value = traceRes?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取评估详情失败')
  } finally {
    linkLoading.value = false
  }
}

// ==================== FR-3.30.03 联动操作 ====================

const reloadTrace = async () => {
  if (!detail.value?.id) {
    return
  }
  try {
    const res: any = await getAssessmentTrace(detail.value.id)
    linkList.value = res?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '联动留痕加载失败')
  }
}

const handleLinkPlan = async () => {
  if (!detail.value?.id || linkOperating.value) {
    return
  }
  linkOperating.value = true
  try {
    await linkAssessmentPlan(detail.value.id)
    MessagePlugin.success('联动建议已生成')
    await reloadTrace()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '生成联动建议失败')
  } finally {
    linkOperating.value = false
  }
}

const handleLinkConfirm = async () => {
  if (!detail.value?.id || linkOperating.value) {
    return
  }
  linkOperating.value = true
  try {
    await confirmAssessmentLink(detail.value.id)
    MessagePlugin.success('联动建议已确认（仅置状态留痕）')
    await reloadTrace()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '确认联动建议失败')
  } finally {
    linkOperating.value = false
  }
}

const handleLinkRebuild = async () => {
  if (!detail.value?.id || linkOperating.value) {
    return
  }
  linkOperating.value = true
  try {
    await rebuildAssessmentLink(detail.value.id)
    MessagePlugin.success('已重新联动，旧建议已保留历史')
    await reloadTrace()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '重新联动失败')
  } finally {
    linkOperating.value = false
  }
}

const handleLinkNotify = async () => {
  if (!detail.value?.id || linkOperating.value) {
    return
  }
  linkOperating.value = true
  try {
    await notifyAssessmentLink(detail.value.id)
    MessagePlugin.success('已标记告知（仅置状态位，不发送消息）')
    await reloadTrace()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '标记已告知失败')
  } finally {
    linkOperating.value = false
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeAssessment(deleteId.value)
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(() => {
  loadOptions()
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

.form-tip {
  margin-left: var(--space-2);
  font-size: 13px;
  color: var(--text-caption);
}

.dim-box {
  width: 100%;

  .dim-empty {
    font-size: 13px;
    color: var(--state-warning);
  }

  .dim-row {
    display: flex;
    align-items: center;
    gap: var(--space-2);
    margin-bottom: var(--space-2);

    &:last-child {
      margin-bottom: 0;
    }

    .dim-name {
      flex: 0 0 96px;
      font-size: 14px;
      color: var(--text-body);
    }
  }
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-4);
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

/* FR-3.30.03 联动建议区 */
.link-empty-text {
  margin: 0 0 var(--space-2);
}

.link-box {
  .link-head {
    display: flex;
    align-items: center;
    gap: var(--space-2);
    margin-bottom: var(--space-2);
  }

  .link-plan-tags {
    display: flex;
    flex-wrap: wrap;
    gap: var(--space-1);

    .plan-tag {
      .plan-freq {
        margin-left: var(--space-1);
        color: var(--text-caption);
      }
    }
  }

  .link-actions {
    display: flex;
    gap: var(--space-2);
    margin-top: var(--space-3);
  }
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

.version-list {
  .version-row {
    margin-bottom: var(--space-3);

    &:last-child {
      margin-bottom: 0;
    }

    .version-meta {
      display: flex;
      align-items: center;
      gap: var(--space-2);
      margin-bottom: var(--space-1);
      font-size: 13px;
      color: var(--text-caption);

      .version-no {
        font-weight: 600;
        color: var(--brand);
      }
    }

    .snapshot {
      max-height: 240px;
      margin: 0;
      padding: var(--space-2);
      overflow: auto;
      border: 1px solid var(--line);
      border-radius: var(--radius-sm);
      background: var(--surface-page);
      font-family: var(--font-num);
      font-size: 12px;
      line-height: 1.6;
      white-space: pre-wrap;
      word-break: break-all;
    }
  }
}
</style>
