<!-- 合规监管 · 膳食配餐 · 执行记录（14.5 FR-3.30.10；只读留痕） -->
<template>
  <div class="ops-scope min-h bg-wt meal-page">
    <!-- 页头 -->
    <div class="page-head">
      <div>
        <div class="page-title">执行记录</div>
        <div class="page-desc">按日逐餐登记实际供餐与异常处置，记录追加写、不可改删；详情带计划快照，便于回溯当周配餐口径</div>
      </div>
    </div>

    <!-- 搜索 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="关键字">
          <t-input v-model="query.keyword" placeholder="实际供餐 / 异常说明" clearable class="wt-240" @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="是否异常">
          <t-select v-model="query.abnormal" placeholder="全部" clearable class="wt-120">
            <t-option v-for="item in YES_NO_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="执行日期">
          <t-date-range-picker v-model="dateRange" :placeholder="['开始', '结束']" clearable />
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
      <template #executeDate="{ row }"><span class="num nowrap">{{ row.executeDate || '--' }}</span></template>
      <template #weekStart="{ row }"><span class="num nowrap">{{ row.weekStart || '--' }}</span></template>
      <template #levelName="{ row }">{{ row.levelName || '--' }}</template>
      <template #mealType="{ row }">
        <t-tag theme="primary" variant="light">{{ row.mealType || '--' }}</t-tag>
      </template>
      <template #mealTimeName="{ row }">{{ row.mealTimeName || '--' }}</template>
      <template #actual="{ row }"><span class="cell-main">{{ row.actual || '--' }}</span></template>
      <template #abnormal="{ row }">
        <t-tag v-if="row.abnormal === '1'" theme="danger" variant="light">异常</t-tag>
        <span v-else>正常</span>
      </template>
      <template #operatorName="{ row }">{{ row.operatorName || '--' }}</template>
      <template #executeTime="{ row }"><span class="num nowrap">{{ row.executeTime || '--' }}</span></template>
      <template #op="{ row }">
        <t-link theme="primary" @click="handleDetail(row)">查看</t-link>
      </template>
      <template #empty>
        <div class="empty-box">
          <div class="empty-title">暂无执行记录</div>
          <div class="empty-desc">在「配餐计划」中发布计划后，可在详情里逐餐登记实际供餐情况</div>
        </div>
      </template>
    </t-table>

    <!-- 详情 -->
    <t-drawer
      :visible="detailVisible"
      :footer="false"
      size="640px"
      placement="right"
      @close="detailVisible = false"
    >
      <div class="drawer-head">
        <div class="drawer-title">执行记录详情</div>
        <div class="drawer-sub">记录追加写、不可改删</div>
      </div>
      <div v-if="detailLoading" class="detail-empty">加载中…</div>
      <template v-else-if="detail">
        <div class="section-title">执行信息</div>
        <div class="desc-grid">
          <div class="desc-item">
            <span class="desc-label">执行日期</span>
            <span class="desc-value num">{{ detail.executeDate || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">餐次</span>
            <span class="desc-value">{{ detail.mealTimeName || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">实际供餐</span>
            <span class="desc-value">{{ detail.actual || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">是否异常</span>
            <span class="desc-value">{{ detail.abnormal === '1' ? '异常' : '正常' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">留样</span>
            <span class="desc-value">{{ detail.sampleRetention === '1' ? '留样' : '不留样' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">异常说明</span>
            <span class="desc-value">{{ detail.abnormalDesc || '--' }}</span>
          </div>
          <div class="desc-item span-2">
            <span class="desc-label">证据</span>
            <span class="desc-value">{{ detail.evidence || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">登记人</span>
            <span class="desc-value">{{ detail.operatorName || '--' }}</span>
          </div>
          <div class="desc-item">
            <span class="desc-label">登记时间</span>
            <span class="desc-value num">{{ detail.executeTime || '--' }}</span>
          </div>
        </div>

        <div class="section-title">计划快照</div>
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
            <span class="desc-label">备注</span>
            <span class="desc-value">{{ detail.remark || '--' }}</span>
          </div>
        </div>
      </template>
    </t-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { YES_NO_OPTIONS, getMealRecordInfo, getMealRecordPage } from '@/api/meal'

const COLUMNS = [
  { colKey: 'executeDate', title: '执行日期', width: 104 },
  { colKey: 'weekStart', title: '周起始', width: 104 },
  { colKey: 'levelName', title: '等级', width: 80 },
  { colKey: 'mealType', title: '类别', width: 88 },
  { colKey: 'mealTimeName', title: '餐次', width: 64 },
  { colKey: 'actual', title: '实际供餐', minWidth: 150 },
  { colKey: 'abnormal', title: '异常', width: 64 },
  { colKey: 'operatorName', title: '登记人', width: 96 },
  { colKey: 'executeTime', title: '登记时间', width: 150 },
  { colKey: 'op', title: '操作', width: 64 }
]

const list = ref<any[]>([])
const loading = ref(false)
const pagination = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const query = reactive<Record<string, any>>({
  keyword: '',
  abnormal: undefined
})
const dateRange = ref<string[]>([])

// 详情
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<any>(null)

const loadList = async () => {
  loading.value = true
  try {
    const res: any = await getMealRecordPage({
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
      keyword: query.keyword || undefined,
      abnormal: query.abnormal,
      dateFrom: dateRange.value?.[0] || undefined,
      dateTo: dateRange.value?.[1] || undefined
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
  query.abnormal = undefined
  dateRange.value = []
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleDetail = async (row: any) => {
  detail.value = null
  detailLoading.value = true
  detailVisible.value = true
  try {
    const res: any = await getMealRecordInfo(row.id)
    detail.value = res?.data || null
  } catch (e: any) {
    MessagePlugin.error(e?.msg || '获取详情失败')
  } finally {
    detailLoading.value = false
  }
}

onMounted(() => {
  loadList()
})
</script>

<style lang="less" scoped>
.page-head {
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

.nowrap {
  white-space: nowrap;
}

.cell-main {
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
</style>
