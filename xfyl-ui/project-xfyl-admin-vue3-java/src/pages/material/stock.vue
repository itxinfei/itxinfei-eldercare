<!-- 物资与仓库 · 库存查询与预警（FR-3.19.03 / 14.5.89；阈值口径待 Q-171） -->
<template>
  <div class="ops-scope min-h bg-wt material-stock">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">库存查询</div>
        <div class="ops-page-desc">实时库存（仓库 + 库位粒度）、低库存预警与汇总统计</div>
      </div>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-cards">
      <div class="stat-card warn">
        <div class="stat-label">当前预警条数</div>
        <div class="stat-value">{{ statistics.warningCount ?? 0 }}</div>
        <div class="stat-sub">quantity &le; 安全库存</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">涉及仓库</div>
        <div class="stat-value">{{ warehouseStat.length }}</div>
        <div class="stat-sub">按仓库汇总</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">涉及分类</div>
        <div class="stat-value">{{ categoryStat.length }}</div>
        <div class="stat-sub">按分类汇总</div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="物资编码">
          <t-input v-model="query.materialCode" placeholder="编码" clearable class="wt-160" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="物资名称">
          <t-input v-model="query.materialName" placeholder="名称" clearable class="wt-160" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="仓库">
          <t-select v-model="query.warehouseId" placeholder="全部" clearable filterable class="wt-180">
            <t-option v-for="item in warehouseOptions" :key="item.id" :label="item.warehouseName" :value="item.id" />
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

    <t-tabs v-model="activeTab">
      <!-- 实时库存 -->
      <t-tab-panel value="stock" label="实时库存">
        <t-table :data="list" :columns="STOCK_COLUMNS" :loading="loading" row-key="id" size="small" :pagination="pagination" @page-change="handlePageChange">
          <template #warnLevel="{ row }">
            <t-tag :theme="WARN_THEME[row.warnLevel] || 'default'" variant="light">
              {{ WARN_LABEL[row.warnLevel] ?? '正常' }}
            </t-tag>
          </template>
          <template #warehouseId="{ row }">{{ row.warehouseName }} / {{ row.locationCode }}</template>
          <template #quantity="{ row }">
            <span class="ops-num" :class="{ 'qty-low': Number(row.quantity) <= Number(row.safetyStock || 0) }">{{ row.quantity }}</span>
          </template>
          <template #updateTime="{ row }">
            <span class="ops-num">{{ row.updateTime || '--' }}</span>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无库存记录</div>
              <div class="ops-empty-desc">入库质检通过或出库审批通过后，这里会显示实时库存</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>

      <!-- 低库存预警 -->
      <t-tab-panel value="warning" label="低库存预警">
        <t-alert theme="warning" message="口径：quantity &lt;= safety_stock 即列入预警（等级：缺货 / 低库存），阈值待业务确认（Q-171）。" class="mb-12" />
        <t-table :data="warningList" :columns="WARN_COLUMNS" :loading="loadingWarning" row-key="id" size="small" :pagination="warningPagination" @page-change="handleWarnPageChange">
          <template #warnLevel="{ row }">
            <t-tag :theme="WARN_THEME[row.warnLevel] || 'default'" variant="light">
              {{ WARN_LABEL[row.warnLevel] ?? '正常' }}
            </t-tag>
          </template>
          <template #warehouseId="{ row }">{{ row.warehouseName }} / {{ row.locationCode }}</template>
          <template #quantity="{ row }">
            <span class="ops-num qty-low">{{ row.quantity }}</span>
            <span class="ops-num">/ {{ row.safetyStock ?? 0 }}</span>
          </template>
          <template #empty>
            <div class="ops-empty">
              <div class="ops-empty-title">暂无预警</div>
              <div class="ops-empty-desc">库存均高于安全库存时不会出现在这里</div>
            </div>
          </template>
        </t-table>
      </t-tab-panel>

      <!-- 汇总统计 -->
      <t-tab-panel value="stat" label="汇总统计">
        <div class="stat-panels">
          <div class="stat-panel">
            <div class="panel-title">按仓库汇总</div>
            <t-table :data="warehouseStat" :columns="SUM_COLUMNS" row-key="dimensionName" size="small" :pagination="false">
              <template #totalQty="{ row }"><span class="ops-num">{{ row.totalQty ?? 0 }}</span></template>
              <template #kindCount="{ row }"><span class="ops-num">{{ row.kindCount ?? 0 }}</span></template>
            </t-table>
          </div>
          <div class="stat-panel">
            <div class="panel-title">按分类汇总</div>
            <t-table :data="categoryStat" :columns="SUM_COLUMNS" row-key="dimensionName" size="small" :pagination="false">
              <template #totalQty="{ row }"><span class="ops-num">{{ row.totalQty ?? 0 }}</span></template>
              <template #kindCount="{ row }"><span class="ops-num">{{ row.kindCount ?? 0 }}</span></template>
            </t-table>
          </div>
        </div>
      </t-tab-panel>
    </t-tabs>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { getStockPage, getStockStatistics, getStockWarning, getWarehouseEnabledList } from '@/api/stock'

const WARN_LABEL: Record<number, string> = { 0: '正常', 1: '低库存', 2: '缺货' }
const WARN_THEME: Record<number, string> = { 0: 'success', 1: 'warning', 2: 'danger' }

const STOCK_COLUMNS = [
  { colKey: 'materialCode', title: '物资编码', width: 120 },
  { colKey: 'materialName', title: '物资名称', width: 180 },
  { colKey: 'warehouseId', title: '仓库 / 库位', width: 200 },
  { colKey: 'quantity', title: '库存数量', width: 110 },
  { colKey: 'safetyStock', title: '安全库存', width: 100 },
  { colKey: 'warnLevel', title: '预警等级', width: 100 },
  { colKey: 'updateTime', title: '更新时间', width: 170 }
]
const WARN_COLUMNS = [
  { colKey: 'materialCode', title: '物资编码', width: 120 },
  { colKey: 'materialName', title: '物资名称', width: 180 },
  { colKey: 'warehouseId', title: '仓库 / 库位', width: 200 },
  { colKey: 'quantity', title: '当前 / 安全库存', width: 140 },
  { colKey: 'warnLevel', title: '预警等级', width: 100 },
  { colKey: 'updateTime', title: '更新时间', width: 170 }
]
const SUM_COLUMNS = [
  { colKey: 'dimensionName', title: '维度', minWidth: 200 },
  { colKey: 'totalQty', title: '库存总量', width: 140 },
  { colKey: 'kindCount', title: '物品种类', width: 140 }
]

const activeTab = ref('stock')

const list = ref<any[]>([])
const loading = ref(false)
const query = reactive<Record<string, any>>({ materialCode: '', materialName: '', warehouseId: undefined })
const pagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const warningList = ref<any[]>([])
const loadingWarning = ref(false)
const warningPagination = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const warehouseOptions = ref<any[]>([])

const statistics = ref<Record<string, any>>({})
const warehouseStat = ref<any[]>([])
const categoryStat = ref<any[]>([])

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getStockPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      materialCode: query.materialCode || undefined,
      materialName: query.materialName || undefined,
      warehouseId: query.warehouseId || undefined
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

const loadWarning = async () => {
  loadingWarning.value = true
  try {
    const res: any = await getStockWarning({
      pageNum: warningPagination.pageNum,
      pageSize: warningPagination.pageSize,
      materialCode: query.materialCode || undefined,
      materialName: query.materialName || undefined,
      warehouseId: query.warehouseId || undefined
    })
    const data = res?.data || {}
    warningList.value = data?.records || []
    warningPagination.total = Number(data?.total || 0)
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '查询失败')
  } finally {
    loadingWarning.value = false
  }
}

const loadStatistics = async () => {
  try {
    const res: any = await getStockStatistics()
    const data = res?.data || {}
    statistics.value = data
    warehouseStat.value = data?.byWarehouse || []
    categoryStat.value = data?.byCategory || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取统计失败')
  }
}

const handleSearch = () => {
  pagination.pageNum = 1
  warningPagination.pageNum = 1
  loadList()
  if (activeTab.value === 'warning') loadWarning()
}
const handleReset = () => {
  query.materialCode = ''
  query.materialName = ''
  query.warehouseId = undefined
  handleSearch()
}
const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 20
  loadList()
}
const handleWarnPageChange = (pageInfo: any) => {
  warningPagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  warningPagination.pageSize = pageInfo.pageSize || 20
  loadWarning()
}

onMounted(async () => {
  try {
    const w = await getWarehouseEnabledList()
    warehouseOptions.value = w?.data || []
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取仓库列表失败')
  }
  loadList()
  loadStatistics()
})
</script>

<style lang="less" scoped>
.stat-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-bottom: 12px;

  .stat-card {
    background: var(--color-white);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-md);
    padding: 14px 16px;

    &.warn {
      border-color: var(--color-aux2);
      background: var(--color-aux3);
    }
    .stat-label {
      color: var(--color-font2);
      font-size: 13px;
    }
    .stat-value {
      font-size: 26px;
      font-weight: 600;
      line-height: 1.4;
    }
    .stat-sub {
      color: var(--color-bk9);
      font-size: 12px;
    }
  }
}
.qty-low {
  color: var(--color-error);
}
.stat-panels {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;

  .stat-panel {
    background: var(--color-white);
    border: 1px solid var(--color-border);
    border-radius: var(--radius-md);
    padding: 12px;

    .panel-title {
      font-weight: 600;
      margin-bottom: 8px;
    }
  }
}
.mb-12 {
  margin-bottom: 12px;
}
</style>
