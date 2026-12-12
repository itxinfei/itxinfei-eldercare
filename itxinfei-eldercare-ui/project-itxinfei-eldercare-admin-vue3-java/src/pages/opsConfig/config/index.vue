<!-- 运营配置中心 · 系统参数（FR-3.21.02 / 14.5.91） -->
<template>
  <div class="ops-scope min-h bg-wt ops-config">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">系统参数</div>
        <div class="ops-page-desc">
          系统名称、开关等运行参数集中维护，保存后运行时即时读取
        </div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增参数</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="参数名">
          <t-input
            v-model="query.configName"
            placeholder="请输入参数名"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="参数键">
          <t-input
            v-model="query.configKey"
            placeholder="如 system.name"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="参数类型">
          <t-select
            v-model="query.configType"
            placeholder="全部"
            clearable
            class="wt-140"
          >
            <t-option
              v-for="item in CONFIG_TYPE_OPTIONS"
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
      :pagination="paginationProp"
      @page-change="handlePageChange"
    >
      <template #configName="{ row }">
        <span>{{ row.configName || '--' }}</span>
      </template>
      <template #configKey="{ row }">
        <span class="ops-mono">{{ row.configKey || '--' }}</span>
      </template>
      <template #configValue="{ row }">
        <t-space :size="6">
          <span v-if="row.isEncrypted === '1'" class="ops-mono ops-mask"
            >******</span
          >
          <span v-else class="ops-value" :title="row.configValue">{{
            row.configValue || '--'
          }}</span>
          <t-tag v-if="row.isEncrypted === '1'" theme="warning" variant="light">
            加密
          </t-tag>
        </t-space>
      </template>
      <template #configType="{ row }">
        <t-tag
          :theme="row.configType === '系统' ? 'primary' : 'success'"
          variant="light"
        >
          {{ row.configType || '--' }}
        </t-tag>
      </template>
      <template #status="{ row }">
        <t-tag
          :theme="row.status === '0' ? 'success' : 'default'"
          variant="light"
        >
          {{ row.status === '0' ? '正常' : '停用' }}
        </t-tag>
      </template>
      <template #updateTime="{ row }">
        <span class="ops-num">{{ row.updateTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无系统参数</div>
          <div class="ops-empty-desc">新增一条参数，或调整查询条件</div>
          <t-button theme="primary" variant="outline" @click="handleAdd">
            新增参数
          </t-button>
        </div>
      </template>
    </t-table>

    <!-- 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :footer="false"
      size="460px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div>
          <div class="drawer-title">{{ isEdit ? '编辑参数' : '新增参数' }}</div>
          <div v-if="form.configKey" class="ops-mono drawer-code">
            {{ form.configKey }}
          </div>
        </div>
      </div>

      <t-form
        ref="formRef"
        :data="form"
        :rules="rules"
        :label-width="88"
        @submit="onSubmit"
      >
        <t-form-item label="参数键" name="configKey">
          <t-input
            v-model="form.configKey"
            :disabled="isEdit"
            placeholder="如 system.name"
            class="wt-300"
          />
          <div v-if="isEdit" class="field-help">键名创建后不可修改</div>
        </t-form-item>
        <t-form-item label="参数名称" name="configName">
          <t-input
            v-model="form.configName"
            placeholder="请输入参数名称"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item label="参数值" name="configValue">
          <t-textarea
            v-model="form.configValue"
            :autosize="{ minRows: 2, maxRows: 6 }"
            placeholder="按参数含义填写，可为文本或 JSON 串"
            class="wt-300"
          />
        </t-form-item>
        <t-form-item label="参数类型" name="configType">
          <t-select v-model="form.configType" class="wt-300">
            <t-option
              v-for="item in CONFIG_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
        </t-form-item>
        <t-form-item label="加密存储" name="isEncrypted">
          <t-radio-group v-model="form.isEncrypted">
            <t-radio value="0">否</t-radio>
            <t-radio value="1">是</t-radio>
          </t-radio-group>
          <div class="field-help">加密存储能力待 Q-175 落地，当前仅作标记</div>
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="form.status">
            <t-radio value="0">正常</t-radio>
            <t-radio value="1">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea
            v-model="form.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-300"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false"
            >取消</t-button
          >
          <t-button theme="primary" type="submit" :loading="saving">
            保存并生效
          </t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除参数【${deleteName}】吗？删除后不可恢复。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addConfig,
  editConfig,
  getConfigInfo,
  getConfigPage,
  removeConfig
} from '@/api/opsConfig/config'

const STATUS_OPTIONS = [
  { label: '正常', value: '0' },
  { label: '停用', value: '1' }
]

const CONFIG_TYPE_OPTIONS = [
  { label: '系统', value: '系统' },
  { label: '业务', value: '业务' }
]

const COLUMNS = [
  { colKey: 'configName', title: '参数名', minWidth: 140, ellipsis: true },
  { colKey: 'configKey', title: '参数键', minWidth: 180, slot: 'configKey' },
  {
    colKey: 'configValue',
    title: '参数值',
    minWidth: 200,
    slot: 'configValue'
  },
  { colKey: 'configType', title: '类型', width: 90, slot: 'configType' },
  { colKey: 'status', title: '状态', width: 84, slot: 'status' },
  { colKey: 'updateTime', title: '更新时间', width: 160, slot: 'updateTime' },
  { colKey: 'op', title: '操作', width: 140, slot: 'op', fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const query = reactive<Record<string, any>>({
  configName: '',
  configKey: '',
  configType: '',
  status: ''
})

const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const paginationProp = computed(() => ({
  current: pagination.pageNum,
  pageSize: pagination.pageSize,
  total: pagination.total,
  showSizeChanger: true,
  size: 'small'
}))

const drawerVisible = ref(false)
const isEdit = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  configKey: '',
  configName: '',
  configValue: '',
  configType: '系统',
  isEncrypted: '0',
  status: '0',
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteName = ref('')

const rules = {
  configKey: [{ required: true, message: '请输入参数键', trigger: 'blur' }],
  configName: [{ required: true, message: '请输入参数名称', trigger: 'blur' }]
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getConfigPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      configName: query.configName || undefined,
      configKey: query.configKey || undefined,
      configType: query.configType || undefined,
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
  query.configName = ''
  query.configKey = ''
  query.configType = ''
  query.status = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.configKey = ''
  form.configName = ''
  form.configValue = ''
  form.configType = '系统'
  form.isEncrypted = '0'
  form.status = '0'
  form.remark = ''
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
    const res: any = await getConfigInfo(row.id)
    const data = res?.data || row
    form.id = data.id
    form.configKey = data.configKey
    form.configName = data.configName
    form.configValue = data.configValue
    form.configType = data.configType || '系统'
    form.isEncrypted = data.isEncrypted || '0'
    form.status = data.status || '0'
    form.remark = data.remark || ''
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取参数详情失败')
  }
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    if (isEdit.value) {
      await editConfig({ ...form })
    } else {
      await addConfig({ ...form })
    }
    MessagePlugin.success('参数已保存 · 运行时即时生效')
    drawerVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteName.value = row.configName || row.configKey
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeConfig([deleteId.value])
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
.ops-config {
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

.ops-mask {
  color: var(--td-text-color-placeholder);
  letter-spacing: 2px;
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
