<!-- 运营配置中心 · 运营规则配置（FR-3.21.03 / 14.5.112） -->
<template>
  <div class="ops-scope min-h bg-wt ops-rule">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">运营规则</div>
        <div class="ops-page-desc">
          计费口径 / 单价折扣 / 评估映射 / 审批节点 /
          数据范围，后台可改、保存即生效
        </div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增规则</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="规则名">
          <t-input
            v-model="query.ruleName"
            placeholder="请输入规则名"
            clearable
            class="wt-180"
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
        <t-form-item label="状态">
          <t-select
            v-model="query.status"
            placeholder="全部"
            clearable
            class="wt-120"
          >
            <t-option
              v-for="item in STATUS_OPTIONS"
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
      <template #ruleName="{ row }">
        <span>{{ row.ruleName || '--' }}</span>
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
      <template #ruleValue="{ row }">
        <span class="ops-value" :title="row.ruleValue">{{
          row.ruleValue || '--'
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
      <template #status="{ row }">
        <t-tag
          :theme="row.status === '0' ? 'success' : 'default'"
          variant="light"
        >
          {{ row.status === '0' ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #updateTime="{ row }">
        <span class="ops-num">{{ row.updateTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="primary" @click="handleHistory(row)">历史</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无运营规则</div>
          <div class="ops-empty-desc">新增一条规则，或调整查询条件</div>
          <t-button theme="primary" variant="outline" @click="handleAdd"
            >新增规则</t-button
          >
        </div>
      </template>
    </t-table>

    <!-- 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="460px"
      placement="right"
      @close="handleDrawerClose"
    >
      <div class="drawer-head">
        <div>
          <div class="drawer-title">{{ isEdit ? '编辑规则' : '新增规则' }}</div>
          <div v-if="form.ruleCode" class="ops-mono drawer-code">
            {{ form.ruleCode }}
          </div>
        </div>
      </div>

      <div v-if="isHighRisk" class="ops-alert">
        <t-icon name="error-circle" />
        <span
          >该规则涉及资金 / 审批口径，保存后立即生效；请确认变更原因属实。</span
        >
      </div>

      <t-form
        ref="formRef"
        :data="form"
        :rules="rules"
        :label-width="88"
        @submit="onSubmit"
      >
        <t-form-item label="规则键" name="ruleCode">
          <t-input
            v-model="form.ruleCode"
            :disabled="isEdit"
            placeholder="如 bill.prorate.bed"
            class="wt-300"
          />
          <div v-if="isEdit" class="field-help">键名创建后不可修改</div>
        </t-form-item>
        <t-form-item label="规则名称" name="ruleName">
          <t-input
            v-model="form.ruleName"
            placeholder="请输入规则名称"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item label="规则类型" name="ruleType">
          <t-select
            v-model="form.ruleType"
            placeholder="请选择规则类型"
            class="wt-300"
          >
            <t-option
              v-for="item in RULE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="规则值" name="ruleValue">
          <t-textarea
            v-model="form.ruleValue"
            :autosize="{ minRows: 3, maxRows: 6 }"
            placeholder="按规则类型填写，可为 JSON 串"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item label="生效范围" name="effectiveScope">
          <t-select v-model="form.effectiveScope" class="wt-300">
            <t-option
              v-for="item in SCOPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="form.status">
            <t-radio value="0">启用</t-radio>
            <t-radio value="1">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="变更原因" name="reason">
          <t-textarea
            v-model="form.reason"
            :autosize="{ minRows: 2, maxRows: 4 }"
            :placeholder="isHighRisk ? '高风险规则必填' : '请填写本次变更原因'"
            class="wt-300"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="handleDrawerClose">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving"
            >保存并生效</t-button
          >
        </div>
      </t-form>
    </t-drawer>

    <!-- 变更历史 -->
    <history-drawer
      :visible="historyVisible"
      :rule-code="historyCode"
      @close="historyVisible = false"
    />

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除规则【${deleteName}】吗？删除后不可恢复。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addRule,
  editRule,
  removeRule,
  getRuleInfo,
  getRulePage
} from '@/api/opsConfig/rule'
import {
  COLUMNS,
  HIGH_RISK_RULES,
  RULE_TYPE_LABEL,
  RULE_TYPE_OPTIONS,
  RULE_TYPE_THEME,
  SCOPE_LABEL,
  SCOPE_OPTIONS,
  SCOPE_THEME,
  STATUS_OPTIONS
} from './constants'
import HistoryDrawer from './components/HistoryDrawer.vue'

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const query = reactive<Record<string, any>>({
  ruleName: '',
  ruleCode: '',
  ruleType: '',
  status: ''
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const drawerVisible = ref(false)
const isEdit = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  ruleCode: '',
  ruleName: '',
  ruleType: '',
  ruleValue: '',
  effectiveScope: 'global',
  status: '0',
  reason: ''
})

const historyVisible = ref(false)
const historyCode = ref('')

const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteName = ref('')

const isHighRisk = computed(() => HIGH_RISK_RULES.includes(form.ruleCode))

const rules = {
  ruleCode: [{ required: true, message: '请输入规则键', trigger: 'blur' }],
  ruleName: [{ required: true, message: '请输入规则名称', trigger: 'blur' }],
  ruleType: [{ required: true, message: '请选择规则类型', trigger: 'change' }],
  ruleValue: [{ required: true, message: '请填写规则值', trigger: 'blur' }],
  reason: [{ required: true, message: '请填写变更原因', trigger: 'blur' }]
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getRulePage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      ruleName: query.ruleName || undefined,
      ruleCode: query.ruleCode || undefined,
      ruleType: query.ruleType || undefined,
      status: query.status || undefined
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
  query.ruleName = ''
  query.ruleCode = ''
  query.ruleType = ''
  query.status = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.ruleCode = ''
  form.ruleName = ''
  form.ruleType = ''
  form.ruleValue = ''
  form.effectiveScope = 'global'
  form.status = '0'
  form.reason = ''
}

const handleAdd = () => {
  isEdit.value = false
  resetForm()
  drawerVisible.value = true
}

const handleEdit = async (row: any) => {
  isEdit.value = true
  resetForm()
  drawerVisible.value = true
  try {
    const res: any = await getRuleInfo(row.id)
    const data = res?.data || row
    form.id = data.id
    form.ruleCode = data.ruleCode
    form.ruleName = data.ruleName
    form.ruleType = data.ruleType
    form.ruleValue = data.ruleValue
    form.effectiveScope = data.effectiveScope || 'global'
    form.status = data.status || '0'
    form.reason = ''
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取规则详情失败')
  }
}

const handleDrawerClose = () => {
  drawerVisible.value = false
  formRef.value?.reset?.()
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload = { ...form }
    if (isEdit.value) {
      await editRule(payload)
    } else {
      await addRule(payload)
    }
    MessagePlugin.success('配置已更新 · 立即生效')
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleHistory = (row: any) => {
  historyCode.value = row.ruleCode
  historyVisible.value = true
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.ruleName || row.ruleCode
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeRule([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(() => {
  loadList()
})
</script>

<style lang="less" scoped>
.ops-rule {
  padding: 24px 28px 48px;
}

.search-box {
  padding: 0 0 16px;
}

.wt-120 {
  width: 120px;
}

.wt-140 {
  width: 140px;
}

.wt-180 {
  width: 180px;
}

.wt-300 {
  width: 300px;
}

.field-help {
  width: 100%;
  margin-top: 2px;
  font-size: 12px;
  color: var(--td-text-color-placeholder);
}

.drawer-head {
  margin-bottom: 14px;

  .drawer-title {
    font-size: 16px;
    font-weight: 600;
    color: var(--td-text-color-primary);
  }

  .drawer-code {
    margin-top: 2px;
    color: var(--td-text-color-secondary);
  }
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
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
    margin: 6px 0 16px;
    font-size: 13px;
    color: var(--td-text-color-secondary);
  }
}
</style>
