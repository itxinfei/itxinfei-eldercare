<!-- 合同管理 · 合同模板（FR-3.20.01 / 14.5.94，表 contract_template_suggested，口径待业务确认 Q-181/Q-182） -->
<template>
  <div class="ops-scope min-h bg-wt contract-template">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">合同模板</div>
        <div class="ops-page-desc">维护合同文本模板与变量清单，发布后供到期续签扫描引用；发布时校验正文变量均已声明</div>
      </div>
      <t-button theme="primary" @click="handleAdd">新增模板</t-button>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="模板名称">
          <t-input
            v-model="query.templateName"
            placeholder="请输入模板名称"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="模板编码">
          <t-input
            v-model="query.templateCode"
            placeholder="请输入编码"
            clearable
            class="wt-180"
            @enter="handleSearch"
          />
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="query.status" placeholder="全部" clearable class="wt-140">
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
      <template #status="{ row }">
        <t-tag :theme="STATUS_THEME[row.status] || 'default'" variant="light">
          {{ STATUS_LABEL[row.status] || '未知' }}
        </t-tag>
      </template>
      <template #contentText="{ row }">
        <span class="ops-ellipsis">{{ row.contentText ? String(row.contentText).slice(0, 40) : '--' }}</span>
      </template>
      <template #createTime="{ row }">
        <span class="ops-num">{{ row.createTime || '--' }}</span>
      </template>
      <template #op="{ row }">
        <t-space :size="8">
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link v-if="row.status !== 1" theme="primary" @click="handlePublish(row)">发布</t-link>
          <t-link v-if="row.status === 1" theme="warning" @click="handleDisable(row)">停用</t-link>
          <t-link v-if="row.status === 2" theme="success" @click="handleEnable(row)">启用</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
      <template #empty>
        <div class="ops-empty">
          <div class="ops-empty-title">暂无合同模板</div>
          <div class="ops-empty-desc">点击右上角「新增模板」，先填写正文与变量清单，再发布启用</div>
        </div>
      </template>
    </t-table>

    <!-- 新增 / 编辑抽屉 -->
    <t-drawer
      :visible="drawerVisible"
      :header="false"
      :footer="false"
      size="560px"
      placement="right"
      @close="drawerVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">{{ form.id ? '编辑合同模板' : '新增合同模板' }}</div>
        <div class="drawer-sub">新增后为草稿；发布时校验正文/附件至少一项且 ${变量} 均已声明，版本末位 +1</div>
      </div>

      <t-form ref="formRef" :data="form" :rules="rules" :label-width="96" @submit="onSubmit">
        <t-form-item label="模板名称" name="templateName">
          <t-input v-model="form.templateName" placeholder="如 入住协议续签模板" class="wt-320" />
        </t-form-item>
        <t-form-item label="模板编码" name="templateCode">
          <t-input v-model="form.templateCode" placeholder="如 RENEWAL_TPL_01（唯一）" class="wt-320" />
        </t-form-item>
        <t-form-item label="模板正文" name="contentText">
          <t-textarea
            v-model="form.contentText"
            :autosize="{ minRows: 6, maxRows: 12 }"
            placeholder="支持 ${elderName} ${memberName} ${contractNo} ${startTime} ${endTime} ${renewStartDate} ${renewEndDate} 变量"
            class="wt-420"
          />
        </t-form-item>
        <t-form-item label="附件地址" name="fileUrl">
          <t-input v-model="form.fileUrl" placeholder="选填，与正文至少填一项" class="wt-420" />
        </t-form-item>
        <t-form-item label="变量清单" name="variables">
          <t-textarea
            v-model="form.variables"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder='JSON 数组或逗号分隔，如 ["elderName","memberName"]'
            class="wt-420"
          />
        </t-form-item>
        <t-form-item label="备注" name="remark">
          <t-textarea
            v-model="form.remark"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="选填"
            class="wt-420"
          />
        </t-form-item>
        <div class="drawer-footer">
          <t-button theme="default" @click="drawerVisible = false">取消</t-button>
          <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
        </div>
      </t-form>
    </t-drawer>

    <!-- 删除确认 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除合同模板【${deleteName}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    />

    <!-- 二次确认（发布/停用/启用） -->
    <t-dialog
      v-model:visible="actionVisible"
      :header="actionTitle"
      :body="actionBody"
      confirm-btn="确定"
      @confirm="handleActionConfirm"
    />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  addContractTemplate,
  disableContractTemplate,
  editContractTemplate,
  enableContractTemplate,
  getContractTemplatePage,
  publishContractTemplate,
  removeContractTemplate
} from '@/api/contractRenewal'

const STATUS_OPTIONS = [
  { value: 0, label: '草稿' },
  { value: 1, label: '启用' },
  { value: 2, label: '停用' }
]
const STATUS_LABEL: Record<number, string> = { 0: '草稿', 1: '启用', 2: '停用' }
const STATUS_THEME: Record<number, string> = { 0: 'default', 1: 'success', 2: 'warning' }

const COLUMNS = [
  { colKey: 'templateName', title: '模板名称', width: 200 },
  { colKey: 'templateCode', title: '模板编码', width: 160 },
  { colKey: 'version', title: '版本', width: 90 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'contentText', title: '正文摘要', minWidth: 240 },
  { colKey: 'createTime', title: '创建时间', width: 170 },
  { colKey: 'op', title: '操作', width: 220, fixed: 'right' }
]

const list = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)

const query = reactive<Record<string, any>>({
  templateName: '',
  templateCode: '',
  status: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const drawerVisible = ref(false)
const formRef = ref<any>(null)
const form = reactive<Record<string, any>>({
  id: undefined,
  templateName: '',
  templateCode: '',
  contentText: '',
  fileUrl: '',
  variables: '',
  remark: ''
})

const deleteVisible = ref(false)
const deleteId = ref<number | string | null>(null)
const deleteName = ref('')

const actionVisible = ref(false)
const actionTitle = ref('')
const actionBody = ref('')
const actionHandler = ref<(() => Promise<void>) | null>(null)

const rules = {
  templateName: [{ required: true, message: '请输入模板名称', trigger: 'change' }],
  templateCode: [{ required: true, message: '请输入模板编码', trigger: 'change' }]
}

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getContractTemplatePage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      templateName: query.templateName || undefined,
      templateCode: query.templateCode || undefined,
      status: query.status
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
  query.templateName = ''
  query.templateCode = ''
  query.status = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const resetForm = () => {
  form.id = undefined
  form.templateName = ''
  form.templateCode = ''
  form.contentText = ''
  form.fileUrl = ''
  form.variables = ''
  form.remark = ''
}

const handleAdd = () => {
  resetForm()
  drawerVisible.value = true
}

const handleEdit = (row: any) => {
  resetForm()
  form.id = row.id
  form.templateName = row.templateName
  form.templateCode = row.templateCode
  form.contentText = row.contentText || ''
  form.fileUrl = row.fileUrl || ''
  form.variables = row.variables || ''
  form.remark = row.remark || ''
  drawerVisible.value = true
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const payload: Record<string, unknown> = {
      templateName: form.templateName,
      templateCode: form.templateCode.trim(),
      contentText: form.contentText || null,
      fileUrl: form.fileUrl || null,
      variables: form.variables || null,
      remark: form.remark || undefined
    }
    if (form.id) {
      payload.id = form.id
      await editContractTemplate(payload)
      MessagePlugin.success('已保存')
    } else {
      await addContractTemplate(payload)
      MessagePlugin.success('已新增（草稿）')
    }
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
  deleteName.value = row.templateName
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  try {
    await removeContractTemplate([deleteId.value])
    MessagePlugin.success('删除成功')
    deleteVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

const openAction = (title: string, body: string, handler: () => Promise<void>) => {
  actionTitle.value = title
  actionBody.value = body
  actionHandler.value = handler
  actionVisible.value = true
}

const handleActionConfirm = async () => {
  try {
    await actionHandler.value?.()
    actionVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '操作失败')
  }
}

const handlePublish = (row: any) => {
  openAction(
    '发布模板',
    `确定发布【${row.templateName}】吗？发布后将递增版本号并生效。`,
    async () => {
      await publishContractTemplate(row.id)
      MessagePlugin.success('发布成功')
    }
  )
}

const handleDisable = (row: any) => {
  openAction(
    '停用模板',
    `确定停用【${row.templateName}】吗？停用后不再参与续签扫描。`,
    async () => {
      await disableContractTemplate(row.id)
      MessagePlugin.success('已停用')
    }
  )
}

const handleEnable = (row: any) => {
  openAction(
    '启用模板',
    `确定重新启用【${row.templateName}】吗？`,
    async () => {
      await enableContractTemplate(row.id)
      MessagePlugin.success('已启用')
    }
  )
}

onMounted(loadList)
</script>

<style lang="less" scoped></style>
