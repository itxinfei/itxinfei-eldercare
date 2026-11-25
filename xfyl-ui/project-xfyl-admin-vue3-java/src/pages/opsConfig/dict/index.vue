<!-- 运营配置中心 · 数据字典（FR-3.21.01 / 14.5.90） -->
<template>
  <div class="ops-scope min-h bg-wt ops-dict">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">数据字典</div>
        <div class="ops-page-desc">
          字典类型与取值集中维护，供床位状态、费用项目等下拉复用
        </div>
      </div>
    </div>

    <div class="ops-dict-layout">
      <!-- 左：字典类型 -->
      <section class="ops-panel">
        <div class="ops-panel-head">
          <div class="ops-panel-title">字典类型</div>
          <t-button
            theme="primary"
            variant="outline"
            size="small"
            @click="handleAddType"
          >
            新增类型
          </t-button>
        </div>
        <div class="ops-panel-search">
          <t-input
            v-model="typeQuery.dictType"
            placeholder="类型键，如 bed_status"
            clearable
            class="wt-100"
            @enter="handleTypeSearch"
          />
          <t-button
            theme="primary"
            variant="text"
            size="small"
            @click="handleTypeSearch"
          >
            查询
          </t-button>
        </div>
        <t-table
          :data="typeList"
          :columns="TYPE_COLUMNS"
          :loading="typeLoading"
          row-key="id"
          size="small"
          :pagination="typePaginationProp"
          :row-class-name="typeRowClass"
          @page-change="handleTypePageChange"
          @row-click="handleTypeSelect"
        >
          <template #dictType="{ row }">
            <div class="type-cell">
              <div class="ops-mono type-key">{{ row.dictType }}</div>
              <div class="type-name">{{ row.dictName || '--' }}</div>
            </div>
          </template>
          <template #status="{ row }">
            <t-tag
              :theme="row.status === '0' ? 'success' : 'default'"
              variant="light"
            >
              {{ row.status === '0' ? '正常' : '停用' }}
            </t-tag>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click.stop="handleEditType(row)"
                >编辑</t-link
              >
              <t-link theme="danger" @click.stop="handleDeleteType(row)"
                >删除</t-link
              >
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty ops-empty-sm">
              <div class="ops-empty-title">暂无字典类型</div>
              <div class="ops-empty-desc">点击右上角「新增类型」创建</div>
            </div>
          </template>
        </t-table>
      </section>

      <!-- 右：字典数据 -->
      <section class="ops-panel">
        <div class="ops-panel-head">
          <div>
            <div class="ops-panel-title">字典数据</div>
            <div class="ops-panel-sub">
              {{
                currentType
                  ? `当前类型：${currentType.dictType}`
                  : '请先在左侧选择字典类型'
              }}
            </div>
          </div>
          <t-button
            theme="primary"
            size="small"
            :disabled="!currentType"
            @click="handleAddData"
          >
            新增数据
          </t-button>
        </div>
        <div class="ops-panel-search">
          <t-input
            v-model="dataQuery.dictLabel"
            placeholder="展示文案"
            clearable
            class="wt-160"
            @enter="handleDataSearch"
          />
          <t-select
            v-model="dataQuery.status"
            placeholder="全部"
            clearable
            class="wt-100"
          >
            <t-option
              v-for="item in STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </t-select>
          <t-button
            theme="primary"
            variant="text"
            size="small"
            @click="handleDataSearch"
          >
            查询
          </t-button>
        </div>
        <t-table
          :data="dataList"
          :columns="DATA_COLUMNS"
          :loading="dataLoading"
          row-key="id"
          size="small"
          :pagination="dataPaginationProp"
          @page-change="handleDataPageChange"
        >
          <template #dictValue="{ row }">
            <span class="ops-mono">{{ row.dictValue || '--' }}</span>
          </template>
          <template #dictSort="{ row }">
            <span class="ops-num">{{ row.dictSort ?? '--' }}</span>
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
              <t-link theme="primary" @click="handleEditData(row)">编辑</t-link>
              <t-link theme="danger" @click="handleDeleteData(row)"
                >删除</t-link
              >
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">
                {{ currentType ? '该类型下暂无字典数据' : '请先选择字典类型' }}
              </div>
              <div class="ops-empty-desc">
                {{
                  currentType
                    ? '点击右上角「新增数据」创建'
                    : '在左侧字典类型列表中选择一项'
                }}
              </div>
            </div>
          </template>
        </t-table>
      </section>
    </div>

    <!-- 字典类型编辑抽屉 -->
    <t-drawer
      :visible="typeDrawerVisible"
      :footer="false"
      size="420px"
      placement="right"
      @close="typeDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">
          {{ isTypeEdit ? '编辑字典类型' : '新增字典类型' }}
        </div>
        <div v-if="typeForm.dictType" class="ops-mono drawer-code">
          {{ typeForm.dictType }}
        </div>
      </div>
      <t-form
        ref="typeFormRef"
        :data="typeForm"
        :rules="typeRules"
        :label-width="88"
        @submit="onTypeSubmit"
      >
        <t-form-item label="类型键" name="dictType">
          <t-input
            v-model="typeForm.dictType"
            :disabled="isTypeEdit"
            placeholder="如 bed_status"
            class="wt-260"
          />
          <div v-if="isTypeEdit" class="field-help">类型键创建后不可修改</div>
        </t-form-item>
        <t-form-item label="类型名称" name="dictName">
          <t-input
            v-model="typeForm.dictName"
            placeholder="请输入类型名称"
            class="wt-260"
          />
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="typeForm.status">
            <t-radio value="0">正常</t-radio>
            <t-radio value="1">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea
            v-model="typeForm.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-260"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="typeDrawerVisible = false"
            >取消</t-button
          >
          <t-button theme="primary" type="submit" :loading="typeSaving"
            >保存</t-button
          >
        </div>
      </t-form>
    </t-drawer>

    <!-- 字典数据编辑抽屉 -->
    <t-drawer
      :visible="dataDrawerVisible"
      :footer="false"
      size="420px"
      placement="right"
      @close="dataDrawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">
          {{ isDataEdit ? '编辑字典数据' : '新增字典数据' }}
        </div>
        <div v-if="dataForm.dictType" class="ops-mono drawer-code">
          {{ dataForm.dictType }}
        </div>
      </div>
      <t-form
        ref="dataFormRef"
        :data="dataForm"
        :rules="dataRules"
        :label-width="88"
        @submit="onDataSubmit"
      >
        <t-form-item label="类型键" name="dictType">
          <t-input v-model="dataForm.dictType" disabled class="wt-260" />
          <div class="field-help">由左侧所选字典类型决定，不可修改</div>
        </t-form-item>
        <t-form-item label="字典值" name="dictValue">
          <t-input
            v-model="dataForm.dictValue"
            placeholder="如 0 / 1"
            class="wt-260"
          />
        </t-form-item>
        <t-form-item label="展示文案" name="dictLabel">
          <t-input
            v-model="dataForm.dictLabel"
            placeholder="如 空闲 / 在住"
            class="wt-260"
          />
        </t-form-item>
        <t-form-item label="排序" name="dictSort">
          <t-input-number v-model="dataForm.dictSort" :min="0" class="wt-120" />
        </t-form-item>
        <t-form-item label="状态" name="status">
          <t-radio-group v-model="dataForm.status">
            <t-radio value="0">正常</t-radio>
            <t-radio value="1">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea
            v-model="dataForm.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-260"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="dataDrawerVisible = false"
            >取消</t-button
          >
          <t-button theme="primary" type="submit" :loading="dataSaving"
            >保存</t-button
          >
        </div>
      </t-form>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除【${deleteName}】吗？删除后不可恢复。`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addDictData,
  addDictType,
  editDictData,
  editDictType,
  getDictDataInfo,
  getDictDataPage,
  getDictTypeInfo,
  getDictTypePage,
  removeDictData,
  removeDictType
} from '@/api/opsConfig/dict'

const STATUS_OPTIONS = [
  { label: '正常', value: '0' },
  { label: '停用', value: '1' }
]

const TYPE_COLUMNS = [
  { colKey: 'dictType', title: '字典类型', minWidth: 180, slot: 'dictType' },
  { colKey: 'status', title: '状态', width: 76, slot: 'status' },
  { colKey: 'op', title: '操作', width: 110, slot: 'op', fixed: 'right' }
]

const DATA_COLUMNS = [
  { colKey: 'dictValue', title: '字典值', minWidth: 120, slot: 'dictValue' },
  { colKey: 'dictLabel', title: '展示文案', minWidth: 140, ellipsis: true },
  { colKey: 'dictSort', title: '排序', width: 76, slot: 'dictSort' },
  { colKey: 'status', title: '状态', width: 80, slot: 'status' },
  { colKey: 'updateTime', title: '更新时间', width: 150, slot: 'updateTime' },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]

// ---------- 字典类型 ----------
const typeList = ref<any[]>([])
const typeLoading = ref(false)
const typeQuery = reactive<{ dictType: string }>({ dictType: '' })
const typePagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const typePaginationProp = computed(() => ({
  current: typePagination.pageNum,
  pageSize: typePagination.pageSize,
  total: typePagination.total,
  showSizeChanger: false,
  size: 'small'
}))

const currentType = ref<any>(null)

const typeRowClass = ({ row }: any) =>
  currentType.value && row.id === currentType.value.id ? 'row-active' : ''

const loadTypes = async () => {
  typeLoading.value = true
  try {
    const res: any = await getDictTypePage({
      pageNum: typePagination.pageNum,
      pageSize: typePagination.pageSize,
      dictType: typeQuery.dictType || undefined
    })
    const data = res?.data || {}
    typeList.value = data?.records || []
    typePagination.total = Number(data?.total || 0)
    if (!currentType.value && typeList.value.length) {
      handleTypeSelect({ row: typeList.value[0] })
    }
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询字典类型失败')
  } finally {
    typeLoading.value = false
  }
}

const handleTypeSearch = () => {
  typePagination.pageNum = 1
  loadTypes()
}

const handleTypePageChange = (pageInfo: any) => {
  typePagination.pageNum = pageInfo.current || 1
  loadTypes()
}

const handleTypeSelect = ({ row }: any) => {
  currentType.value = row
  dataPagination.pageNum = 1
  loadData()
}

// ---------- 字典数据 ----------
const dataList = ref<any[]>([])
const dataLoading = ref(false)
const dataQuery = reactive<{ dictLabel: string; status: string }>({
  dictLabel: '',
  status: ''
})
const dataPagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const dataPaginationProp = computed(() => ({
  current: dataPagination.pageNum,
  pageSize: dataPagination.pageSize,
  total: dataPagination.total,
  showSizeChanger: false,
  size: 'small'
}))

const loadData = async () => {
  if (!currentType.value) {
    dataList.value = []
    dataPagination.total = 0
    return
  }
  dataLoading.value = true
  try {
    const res: any = await getDictDataPage({
      pageNum: dataPagination.pageNum,
      pageSize: dataPagination.pageSize,
      dictType: currentType.value.dictType,
      dictLabel: dataQuery.dictLabel || undefined,
      status: dataQuery.status || undefined
    })
    const data = res?.data || {}
    dataList.value = data?.records || []
    dataPagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询字典数据失败')
  } finally {
    dataLoading.value = false
  }
}

const handleDataSearch = () => {
  dataPagination.pageNum = 1
  loadData()
}

const handleDataPageChange = (pageInfo: any) => {
  dataPagination.pageNum = pageInfo.current || 1
  loadData()
}

// ---------- 类型抽屉 ----------
const typeDrawerVisible = ref(false)
const isTypeEdit = ref(false)
const typeSaving = ref(false)
const typeFormRef = ref<any>(null)
const typeForm = reactive<Record<string, any>>({
  id: undefined,
  dictType: '',
  dictName: '',
  status: '0',
  remark: ''
})
const typeRules = {
  dictType: [{ required: true, message: '请输入类型键', trigger: 'blur' }],
  dictName: [{ required: true, message: '请输入类型名称', trigger: 'blur' }]
}

const resetTypeForm = () => {
  typeForm.id = undefined
  typeForm.dictType = ''
  typeForm.dictName = ''
  typeForm.status = '0'
  typeForm.remark = ''
}

const handleAddType = () => {
  isTypeEdit.value = false
  resetTypeForm()
  typeDrawerVisible.value = true
}

const handleEditType = async (row: any) => {
  isTypeEdit.value = true
  resetTypeForm()
  typeDrawerVisible.value = true
  try {
    const res: any = await getDictTypeInfo(row.id)
    const data = res?.data || row
    typeForm.id = data.id
    typeForm.dictType = data.dictType
    typeForm.dictName = data.dictName
    typeForm.status = data.status || '0'
    typeForm.remark = data.remark || ''
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取字典类型失败')
  }
}

const onTypeSubmit = async () => {
  const validate = await typeFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  typeSaving.value = true
  try {
    if (isTypeEdit.value) {
      await editDictType({ ...typeForm })
    } else {
      await addDictType({ ...typeForm })
    }
    MessagePlugin.success('保存成功')
    typeDrawerVisible.value = false
    loadTypes()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    typeSaving.value = false
  }
}

// ---------- 数据抽屉 ----------
const dataDrawerVisible = ref(false)
const isDataEdit = ref(false)
const dataSaving = ref(false)
const dataFormRef = ref<any>(null)
const dataForm = reactive<Record<string, any>>({
  id: undefined,
  dictType: '',
  dictValue: '',
  dictLabel: '',
  dictSort: 0,
  status: '0',
  remark: ''
})
const dataRules = {
  dictType: [{ required: true, message: '缺少字典类型', trigger: 'change' }],
  dictValue: [{ required: true, message: '请输入字典值', trigger: 'blur' }],
  dictLabel: [{ required: true, message: '请输入展示文案', trigger: 'blur' }]
}

const resetDataForm = () => {
  dataForm.id = undefined
  dataForm.dictType = currentType.value?.dictType || ''
  dataForm.dictValue = ''
  dataForm.dictLabel = ''
  dataForm.dictSort = 0
  dataForm.status = '0'
  dataForm.remark = ''
}

const handleAddData = () => {
  if (!currentType.value) {
    return
  }
  isDataEdit.value = false
  resetDataForm()
  dataDrawerVisible.value = true
}

const handleEditData = async (row: any) => {
  isDataEdit.value = true
  resetDataForm()
  dataDrawerVisible.value = true
  try {
    const res: any = await getDictDataInfo(row.id)
    const data = res?.data || row
    dataForm.id = data.id
    dataForm.dictType = data.dictType
    dataForm.dictValue = data.dictValue
    dataForm.dictLabel = data.dictLabel
    dataForm.dictSort = data.dictSort ?? 0
    dataForm.status = data.status || '0'
    dataForm.remark = data.remark || ''
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取字典数据失败')
  }
}

const onDataSubmit = async () => {
  const validate = await dataFormRef.value?.validate()
  if (validate !== true) {
    return
  }
  dataSaving.value = true
  try {
    if (isDataEdit.value) {
      await editDictData({ ...dataForm })
    } else {
      await addDictData({ ...dataForm })
    }
    MessagePlugin.success('保存成功')
    dataDrawerVisible.value = false
    loadData()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '保存失败')
  } finally {
    dataSaving.value = false
  }
}

// ---------- 删除 ----------
const deleteVisible = ref(false)
const deleteTarget = ref<'type' | 'data'>('type')
const deleteId = ref<number | null>(null)
const deleteName = ref('')

const handleDeleteType = (row: any) => {
  deleteTarget.value = 'type'
  deleteId.value = row.id
  deleteName.value = row.dictName || row.dictType
  deleteVisible.value = true
}

const handleDeleteData = (row: any) => {
  deleteTarget.value = 'data'
  deleteId.value = row.id
  deleteName.value = row.dictLabel || row.dictValue
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    if (deleteTarget.value === 'type') {
      await removeDictType([deleteId.value])
      if (currentType.value && currentType.value.id === deleteId.value) {
        currentType.value = null
        dataList.value = []
        dataPagination.total = 0
      }
    } else {
      await removeDictData([deleteId.value])
    }
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    if (deleteTarget.value === 'type') {
      loadTypes()
    } else {
      loadData()
    }
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

onMounted(() => {
  loadTypes()
})
</script>

<style lang="less" scoped>
.ops-dict {
  padding: 24px 28px 48px;
}

.ops-dict-layout {
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr);
  gap: 16px;
  align-items: start;

  @media (max-width: 1200px) {
    grid-template-columns: minmax(0, 1fr);
  }
}

.ops-panel {
  min-width: 0;
  border: 1px solid var(--td-border-level-1-color);
  border-radius: var(--td-radius-medium);
  background: var(--td-bg-color-container);
  padding: 16px;
}

.ops-panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.ops-panel-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--td-text-color-primary);
}

.ops-panel-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--td-text-color-secondary);
}

.ops-panel-search {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.wt-100 {
  width: 100%;
}

.wt-120 {
  width: 120px;
}

.wt-160 {
  width: 160px;
}

.wt-260 {
  width: 260px;
}

.type-cell {
  min-width: 0;

  .type-key {
    color: var(--td-text-color-primary);
  }

  .type-name {
    margin-top: 2px;
    font-size: 12px;
    color: var(--td-text-color-secondary);
  }
}

:deep(.row-active) {
  background: var(--td-brand-color-light);

  > td {
    background: var(--td-brand-color-light);
  }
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

  &.ops-empty-sm {
    padding: 36px 0;
  }

  .ops-empty-title {
    font-size: 15px;
    font-weight: 600;
    color: var(--td-text-color-primary);
  }

  .ops-empty-desc {
    margin: 6px 0 0;
    font-size: 13px;
    color: var(--td-text-color-secondary);
  }
}
</style>
