<!-- 运营规则 · 变更历史抽屉（FR-3.21.04） -->
<template>
  <t-drawer
    :visible="visible"
    :header="false"
    :footer="false"
    size="520px"
    placement="right"
    :close-on-overlay-click="true"
    @close="handleClose"
  >
    <div class="history-head">
      <div>
        <div class="history-title">变更历史</div>
        <div class="ops-mono history-code">{{ ruleCode }}</div>
      </div>
      <t-link theme="primary" @click="loadHistory">刷新</t-link>
    </div>

    <t-table
      :data="list"
      :columns="columns"
      :loading="loading"
      row-key="id"
      size="small"
    >
      <template #operateTime="{ row }">
        <span class="ops-num">{{ row.operateTime || '--' }}</span>
      </template>
      <template #operator="{ row }">
        <span>{{ row.operator || '--' }}</span>
      </template>
      <template #beforeValue="{ row }">
        <span class="ops-value" :title="row.beforeValue">{{
          row.beforeValue || '（空）'
        }}</span>
      </template>
      <template #afterValue="{ row }">
        <span class="ops-value" :title="row.afterValue">{{
          row.afterValue || '（空）'
        }}</span>
      </template>
      <template #reason="{ row }">
        <span class="ops-value" :title="row.reason">{{
          row.reason || '--'
        }}</span>
      </template>
      <template #empty>
        <div class="history-empty">暂无变更记录</div>
      </template>
    </t-table>
  </t-drawer>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { getRuleHistory } from '@/api/opsConfig/rule'

const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  ruleCode: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['close'])

const loading = ref(false)
const list = ref<any[]>([])
const columns = [
  { colKey: 'operateTime', title: '时间', width: 150, slot: 'operateTime' },
  { colKey: 'operator', title: '操作人', width: 90, slot: 'operator' },
  {
    colKey: 'beforeValue',
    title: '变更前',
    minWidth: 150,
    slot: 'beforeValue'
  },
  { colKey: 'afterValue', title: '变更后', minWidth: 150, slot: 'afterValue' },
  { colKey: 'reason', title: '变更原因', minWidth: 160, slot: 'reason' }
]

const loadHistory = async () => {
  if (!props.ruleCode) {
    list.value = []
    return
  }
  loading.value = true
  try {
    const res: any = await getRuleHistory(props.ruleCode)
    list.value = res?.data || []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.visible,
  (val) => {
    if (val) {
      loadHistory()
    } else {
      list.value = []
    }
  }
)

const handleClose = () => {
  emit('close')
}
</script>

<style lang="less" scoped>
.history-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 14px;

  .history-title {
    font-size: 16px;
    font-weight: 600;
    color: var(--td-text-color-primary);
  }

  .history-code {
    margin-top: 2px;
    color: var(--td-text-color-secondary);
  }
}

.history-empty {
  padding: 40px 0;
  text-align: center;
  color: var(--td-text-color-placeholder);
  font-size: 13px;
}
</style>
