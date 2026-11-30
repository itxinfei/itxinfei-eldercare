<!-- 合同管理 · 合同续签（FR-3.20.02 / 14.5.95，表 contract_renewal_suggested，口径待业务确认 Q-184/Q-185/Q-186） -->
<template>
  <div class="ops-scope min-h bg-wt contract-renewal">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">合同续签</div>
        <div class="ops-page-desc">按到期日提前扫描生成续签单；仅登记续签结果，不改动原合同（拍板：no_change）</div>
      </div>
      <t-button theme="primary" :loading="scanning" @click="handleScan">立即扫描</t-button>
    </div>

    <t-alert theme="info" class="mb-12">
      扫描范围：生效中且到期日落在「今天 ~ 今天 + 提前天数」窗口内的合同；提前天数默认 30 天，
      可在后台字典 contract_renewal_config 配置（建议值待业务确认）。已过期合同不再生成续签单。
    </t-alert>

    <t-tabs v-model="activeTab">
      <!-- 待确认 -->
      <t-tab-panel value="pending" label="待确认">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="handleSearch">
            <t-form-item label="合同名称">
              <t-input v-model="query.contractName" placeholder="请输入合同名称" clearable class="wt-180" @enter="handleSearch" />
            </t-form-item>
            <t-form-item label="合同编号">
              <t-input v-model="query.contractNo" placeholder="请输入编号" clearable class="wt-180" @enter="handleSearch" />
            </t-form-item>
            <t-form-item>
              <t-space>
                <t-button theme="primary" @click="handleSearch">查询</t-button>
                <t-button theme="default" @click="handleReset">重置</t-button>
              </t-space>
            </t-form-item>
          </t-form>
        </div>

        <t-table
          :data="list"
          :columns="PENDING_COLUMNS"
          :loading="loading"
          row-key="id"
          size="small"
          :pagination="pagination"
          @page-change="handlePageChange"
        >
          <template #renewRange="{ row }">
            <span class="ops-num">{{ row.renewStartDate }} ~ {{ row.renewEndDate }}</span>
          </template>
          <template #createTime="{ row }">
            <span class="ops-num">{{ row.createTime || '--' }}</span>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
              <t-link theme="success" @click="handleConfirm(row)">确认</t-link>
              <t-link theme="danger" @click="handleClose(row)">关闭</t-link>
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无待确认续签单</div>
              <div class="ops-empty-desc">点击右上角「立即扫描」，系统将按启用模板为窗口内到期合同生成续签单</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>

      <!-- 全部 -->
      <t-tab-panel value="all" label="全部">
        <div class="search-box">
          <t-form layout="inline" @submit.prevent="handleSearch">
            <t-form-item label="合同名称">
              <t-input v-model="query.contractName" placeholder="请输入合同名称" clearable class="wt-180" @enter="handleSearch" />
            </t-form-item>
            <t-form-item label="状态">
              <t-select v-model="query.status" placeholder="全部" clearable class="wt-140">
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

        <t-table
          :data="list"
          :columns="ALL_COLUMNS"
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
          <template #renewRange="{ row }">
            <span class="ops-num">{{ row.renewStartDate }} ~ {{ row.renewEndDate }}</span>
          </template>
          <template #createTime="{ row }">
            <span class="ops-num">{{ row.createTime || '--' }}</span>
          </template>
          <template #op="{ row }">
            <t-space :size="8">
              <t-link theme="primary" @click="handleDetail(row)">详情</t-link>
              <t-link v-if="row.status !== 1" theme="danger" @click="handleDelete(row)">删除</t-link>
            </t-space>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无续签记录</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>
    </t-tabs>

    <!-- 详情抽屉 -->
    <t-drawer :visible="detailVisible" header="续签单详情" :footer="false" size="640px" placement="right" @close="detailVisible = false">
      <div class="detail-block">
        <div class="detail-item"><span>合同名称</span>{{ current.contractName || '--' }}</div>
        <div class="detail-item"><span>合同编号</span>{{ current.contractNo || '--' }}</div>
        <div class="detail-item"><span>老人</span>{{ current.elderName || '--' }}</div>
        <div class="detail-item"><span>引用模板</span>{{ current.templateName || '--' }}</div>
        <div class="detail-item"><span>续签区间</span>{{ current.renewStartDate }} ~ {{ current.renewEndDate }}</div>
        <div class="detail-item"><span>提前天数</span>{{ current.advanceDays }} 天</div>
        <div class="detail-item"><span>触发条件</span>{{ current.triggerCondition || '--' }}</div>
        <div class="detail-item"><span>状态</span>
          <t-tag :theme="STATUS_THEME[current.status] || 'default'" variant="light">
            {{ STATUS_LABEL[current.status] || '未知' }}
          </t-tag>
        </div>
        <div class="detail-item col">
          <span>续签文本快照</span>
          <pre class="detail-text">{{ current.renewContentText || '--' }}</pre>
        </div>
        <div class="detail-item col">
          <span>备注</span>
          <pre class="detail-text">{{ current.remark || '--' }}</pre>
        </div>
      </div>
    </t-drawer>

    <!-- 关闭原因 -->
    <t-dialog v-model:visible="closeVisible" header="关闭续签单" @confirm="handleCloseConfirm">
      <t-textarea
        v-model="closeRemark"
        :autosize="{ minRows: 3, maxRows: 6 }"
        placeholder="请填写关闭原因（必填）"
        class="wt-420"
      />
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  confirmContractRenewal,
  getContractRenewalPage,
  getContractRenewalPending,
  removeContractRenewal,
  scanContractRenewal
} from '@/api/contractRenewal'

const STATUS_OPTIONS = [
  { value: 0, label: '待确认' },
  { value: 1, label: '已确认' },
  { value: 2, label: '已关闭' }
]
const STATUS_LABEL: Record<number, string> = { 0: '待确认', 1: '已确认', 2: '已关闭' }
const STATUS_THEME: Record<number, string> = { 0: 'warning', 1: 'success', 2: 'default' }

const PENDING_COLUMNS = [
  { colKey: 'contractName', title: '合同名称', width: 180 },
  { colKey: 'contractNo', title: '合同编号', width: 150 },
  { colKey: 'elderName', title: '老人', width: 100 },
  { colKey: 'templateName', title: '引用模板', width: 170 },
  { colKey: 'advanceDays', title: '提前天数', width: 90 },
  { colKey: 'renewRange', title: '续签区间', width: 210 },
  { colKey: 'createTime', title: '生成时间', width: 170 },
  { colKey: 'op', title: '操作', width: 180, fixed: 'right' }
]

const ALL_COLUMNS = [
  { colKey: 'contractName', title: '合同名称', width: 180 },
  { colKey: 'contractNo', title: '合同编号', width: 150 },
  { colKey: 'elderName', title: '老人', width: 100 },
  { colKey: 'templateName', title: '引用模板', width: 160 },
  { colKey: 'status', title: '状态', width: 90 },
  { colKey: 'renewRange', title: '续签区间', width: 210 },
  { colKey: 'createTime', title: '生成时间', width: 170 },
  { colKey: 'op', title: '操作', width: 130, fixed: 'right' }
]

const activeTab = ref('pending')
const list = ref<any[]>([])
const loading = ref(false)
const scanning = ref(false)

const query = reactive<Record<string, any>>({
  contractName: '',
  contractNo: '',
  status: undefined
})

const pagination = reactive({
  pageNum: 1,
  pageSize: 20,
  total: 0
})

const detailVisible = ref(false)
const current = ref<Record<string, any>>({})

const closeVisible = ref(false)
const closeId = ref<number | string | null>(null)
const closeRemark = ref('')

let closeRowName = ''

const loadList = async () => {
  loading.value = true
  try {
    const params: Record<string, unknown> = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      contractName: query.contractName || undefined,
      status: query.status
    }
    let res: any
    if (activeTab.value === 'pending') {
      params.contractNo = query.contractNo || undefined
      res = await getContractRenewalPending(params)
    } else {
      res = await getContractRenewalPage(params)
    }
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
  query.contractName = ''
  query.contractNo = ''
  query.status = undefined
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}

const handleScan = async () => {
  scanning.value = true
  try {
    const res: any = await scanContractRenewal()
    const d = res?.data || {}
    MessagePlugin.success(
      `扫描完成：候选 ${d.scanned ?? 0}，生成 ${d.generated ?? 0}，跳过 ${d.skippedPending ?? 0}`
    )
    pagination.pageNum = 1
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '扫描失败')
  } finally {
    scanning.value = false
  }
}

const handleDetail = (row: any) => {
  current.value = { ...row }
  detailVisible.value = true
}

const handleConfirm = async (row: any) => {
  try {
    await confirmContractRenewal(row.id, true)
    MessagePlugin.success('已确认')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '确认失败')
  }
}

const handleClose = (row: any) => {
  closeId.value = row.id
  closeRowName = row.contractName || row.contractNo || ''
  closeRemark.value = ''
  closeVisible.value = true
}

const handleCloseConfirm = async () => {
  if (!closeRemark.value.trim()) {
    MessagePlugin.warning('请填写关闭原因')
    return
  }
  if (closeId.value == null) {
    return
  }
  try {
    await confirmContractRenewal(closeId.value, false, closeRemark.value.trim())
    MessagePlugin.success(`已关闭【${closeRowName}】`)
    closeVisible.value = false
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '关闭失败')
  }
}

const handleDelete = async (row: any) => {
  try {
    await removeContractRenewal([row.id])
    MessagePlugin.success('删除成功')
    loadList()
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '删除失败')
  }
}

watch(activeTab, () => {
  pagination.pageNum = 1
  query.status = undefined
  loadList()
})

onMounted(loadList)
</script>

<style lang="less" scoped>
.detail-block {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.detail-item {
  display: flex;
  font-size: 13px;

  > span:first-child {
    width: 96px;
    color: var(--color-font2);
    flex: none;
  }
}
.detail-item.col {
  flex-direction: column;

  > span:first-child {
    margin-bottom: 6px;
  }
}
.detail-text {
  margin: 0;
  padding: 10px;
  background: var(--color-surface-subtle);
  border-radius: var(--radius-sm);
  white-space: pre-wrap;
  word-break: break-all;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.6;
}
</style>
