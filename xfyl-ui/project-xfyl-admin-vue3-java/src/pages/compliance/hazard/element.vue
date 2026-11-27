<!-- 合规监管 · 隐患判定 · 要素库（14.5 FR-3.30.07；子集种子，全部后台可配、可停用） -->
<template>
  <div class="ops-scope min-h bg-wt hazard-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">隐患要素库</div>
        <div class="page-desc">重大事故隐患判定要素先子集后扩展；系统只留痕与提示，不替代监管执法</div>
      </div>
      <t-button theme="primary" @click="openEdit(null)">新增要素</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="要素名称 / 编码" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="类型">
          <t-select v-model="query.elementType" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in ELEMENT_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.enabled" placeholder="全部" clearable class="wt-120">
            <t-option value="0" label="启用" />
            <t-option value="1" label="停用" />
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
      <template #elementCode="{ row }"><span class="mono">{{ row.elementCode || '--' }}</span></template>
      <template #elementName="{ row }">
        <div class="cell-name" :title="row.elementName">{{ row.elementName || '--' }}</div>
      </template>
      <template #elementType="{ row }">
        <t-tag :theme="TYPE_THEME[row.elementType] || 'default'" variant="light">{{ typeName(row.elementType) }}</t-tag>
      </template>
      <template #category="{ row }">{{ row.category || '--' }}</template>
      <template #checkCycleDays="{ row }"><span class="num">{{ row.checkCycleDays != null ? `${row.checkCycleDays} 天` : '--' }}</span></template>
      <template #enabled="{ row }">
        <t-tag :theme="row.enabled === '0' ? 'success' : 'default'" variant="light">
          {{ row.enabled === '0' ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="openEdit(row)">编辑</t-link>
          <t-link :theme="row.enabled === '0' ? 'warning' : 'success'" @click="toggleEnabled(row)">
            {{ row.enabled === '0' ? '停用' : '启用' }}
          </t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无隐患要素</div>
          <div class="empty-desc">点击右上角「新增要素」维护判定要素；种子数据见 docs/sql/fr33007_hazard.sql</div>
        </div>
      </template>
    </t-table>

    <!-- 新增 / 编辑 -->
    <t-dialog
      v-model:visible="editVisible"
      :header="form.id ? '编辑隐患要素' : '新增隐患要素'"
      width="560px"
      @confirm="confirmSave"
    >
      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96">
        <t-form-item label="要素编码" name="elementCode">
          <t-input
            v-model="form.elementCode"
            placeholder="如 HZ-DAY-01（创建后不可改）"
            :disabled="!!form.id"
            class="wt-280"
          />
        </t-form-item>
        <t-form-item label="要素名称" name="elementName">
          <t-input v-model="form.elementName" placeholder="请输入要素名称" class="wt-280" />
        </t-form-item>
        <t-form-item label="类型" name="elementType">
          <t-select v-model="form.elementType" placeholder="请选择类型" class="wt-280">
            <t-option v-for="item in ELEMENT_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="分类">
          <t-select v-model="form.category" placeholder="请选择分类" clearable class="wt-280">
            <t-option v-for="item in CATEGORY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="核查周期" name="checkCycleDays">
          <t-input-number v-model="form.checkCycleDays" :min="1" :max="3650" class="wt-280" />
          <span class="form-tip">单位：天</span>
        </t-form-item>
        <t-form-item label="排序">
          <t-input-number v-model="form.sortNo" :min="0" :max="9999" class="wt-280" />
        </t-form-item>
        <t-form-item label="状态">
          <t-radio-group v-model="form.enabled">
            <t-radio value="0">启用</t-radio>
            <t-radio value="1">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="依据出处">
          <t-input v-model="form.sourceBasis" placeholder="标准条款，待复核" class="wt-280" />
        </t-form-item>
        <t-form-item label="备注">
          <t-textarea
            v-model="form.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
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
  ELEMENT_TYPE_OPTIONS,
  getHazardElementPage,
  saveHazardElement
} from '@/api/hazard'

const TYPE_THEME: Record<string, string> = {
  '1': 'danger',
  '2': 'warning',
  '3': 'default'
}

const CATEGORY_OPTIONS = [
  { value: '管理类', label: '管理类' },
  { value: '设施类', label: '设施类' },
  { value: '消防类', label: '消防类' },
  { value: '食品类', label: '食品类' },
  { value: '建筑类', label: '建筑类' },
  { value: '其他', label: '其他' }
]

const COLUMNS = [
  { colKey: 'elementCode', title: '编码', width: 156 },
  { colKey: 'elementName', title: '要素名称', minWidth: 240 },
  { colKey: 'elementType', title: '类型', width: 88 },
  { colKey: 'category', title: '分类', width: 80 },
  { colKey: 'checkCycleDays', title: '周期', width: 82 },
  { colKey: 'sort_no', title: '排序', width: 64 },
  { colKey: 'enabled', title: '状态', width: 72 },
  { colKey: 'op', title: '操作', width: 112 }
]

const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const query = reactive<Record<string, any>>({
  keyword: '',
  elementType: undefined,
  enabled: undefined
})

// 编辑
const editVisible = ref(false)
const formRef = ref<any>(null)
const saving = ref(false)
const blankForm = () => ({
  id: undefined as number | undefined,
  elementCode: '',
  elementName: '',
  elementType: '2',
  category: '管理类',
  checkCycleDays: 90,
  sortNo: 100,
  enabled: '0',
  sourceBasis: '',
  remark: ''
})
const form = reactive<Record<string, any>>(blankForm())
const rules = {
  elementCode: [{ required: true, message: '请填写要素编码', trigger: 'blur' }],
  elementName: [{ required: true, message: '请填写要素名称', trigger: 'blur' }],
  elementType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  checkCycleDays: [{ required: true, message: '请填写核查周期', trigger: 'blur' }]
}

const typeName = (code?: string) => ELEMENT_TYPE_OPTIONS.find((s) => s.value === code)?.label || code || '--'

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getHazardElementPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      elementType: query.elementType,
      enabled: query.enabled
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
  query.elementType = undefined
  query.enabled = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const openEdit = (row: any) => {
  Object.assign(form, blankForm())
  if (row?.id) {
    Object.assign(form, {
      id: row.id,
      elementCode: row.elementCode,
      elementName: row.elementName,
      elementType: row.elementType,
      category: row.category || '管理类',
      checkCycleDays: row.checkCycleDays ?? 90,
      sortNo: row.sortNo ?? 100,
      enabled: row.enabled ?? '0',
      sourceBasis: row.sourceBasis || '',
      remark: row.remark || ''
    })
  }
  editVisible.value = true
}

const confirmSave = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    await saveHazardElement({ ...form })
    MessagePlugin.success(form.id ? '已保存' : '已新增')
    editVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

/** 启停：按当前状态取反保存 */
const toggleEnabled = async (row: any) => {
  const nextEnabled = row.enabled === '0' ? '1' : '0'
  try {
    await saveHazardElement({
      id: row.id,
      elementName: row.elementName,
      elementType: row.elementType,
      category: row.category || '管理类',
      checkCycleDays: row.checkCycleDays ?? 90,
      sortNo: row.sortNo ?? 100,
      enabled: nextEnabled,
      sourceBasis: row.sourceBasis || '',
      remark: row.remark || ''
    })
    MessagePlugin.success(nextEnabled === '1' ? '已停用' : '已启用')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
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

.cell-name {
  color: var(--text-body);
  word-break: break-all;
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
