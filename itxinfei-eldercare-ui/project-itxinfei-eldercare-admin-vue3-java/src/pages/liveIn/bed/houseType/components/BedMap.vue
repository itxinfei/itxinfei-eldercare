<!-- 房位示意图（FR-3.27：列表/示意图切换中的示意图视图） -->
<template>
  <div class="bed-map">
    <!-- 图例 -->
    <div class="legend">
      <span v-for="item in statusMeta" :key="item.value" class="legend-item">
        <i class="dot" :class="'dot-' + item.value"></i>{{ item.label }}
      </span>
    </div>
    <!-- 房间卡片 -->
    <div v-if="roomList.length" class="room-grid">
      <div v-for="room in roomList" :key="room.id" class="room-card">
        <div class="room-head">
          <span class="room-code">{{ room.code }}</span>
          <span class="room-type">{{ room.typeName }}</span>
          <span class="room-count">{{ room.bedVoList.length }} 张床位</span>
        </div>
        <div class="bed-grid">
          <div
            v-for="bed in room.bedVoList"
            :key="bed.id"
            class="bed-cell"
            :class="'st-' + bed.bedStatus"
          >
            <div class="bed-top">
              <span class="bed-no">{{ bed.bedNumber }}</span>
              <span class="bed-status">{{ statusLabel(bed.bedStatus) }}</span>
            </div>
            <t-popconfirm
              v-if="bed.bedStatus === 3"
              content="确认该床位已清洁完成？确认后恢复为空闲。"
              @confirm="handleConfirmClean(bed)"
            >
              <t-button theme="danger" variant="text" size="small">确认清洁</t-button>
            </t-popconfirm>
          </div>
          <div v-if="!room.bedVoList.length" class="room-empty">
            当前房间没有安排床位
          </div>
        </div>
      </div>
    </div>
    <div v-else class="map-empty">未找到匹配的房间或床位</div>
  </div>
</template>
<script setup lang="ts">
import { MessagePlugin } from 'tdesign-vue-next'
import { bedCleanConfirm } from '@/api/liveIn'

// ------定义 props / emit------
const props = defineProps({
  // 楼层下的房间（含床位），由父层按搜索词过滤后传入
  roomList: {
    type: Array<Object | any>,
    default: () => []
  }
})
const emit = defineEmits(['refresh'])

// 状态口径：0 空闲 / 1 已入住 / 2 预定中 / 3 待打扫（FR-3.27）
const statusMeta = [
  { value: 0, label: '空闲' },
  { value: 1, label: '已入住' },
  { value: 2, label: '预定中' },
  { value: 3, label: '待打扫' }
]
const statusLabel = (status: number) =>
  statusMeta.find((m) => m.value === status)?.label || '未知'

// 确认清洁完成（后端 CAS：仅待打扫可恢复空闲）
const handleConfirmClean = async (bed: any) => {
  try {
    const res: any = await bedCleanConfirm(bed.id)
    if (res.code === 200) {
      MessagePlugin.success(`床位 ${bed.bedNumber} 已确认清洁，恢复空闲`)
      emit('refresh')
    } else {
      MessagePlugin.error(res.msg || '操作失败，请稍后重试')
    }
  } catch (e) {
    MessagePlugin.error('网络异常，请稍后重试')
  }
}
</script>
<style scoped lang="less">
.legend {
  display: flex;
  gap: var(--space-4);
  margin-bottom: var(--space-3);
  font-size: 12px;
  color: var(--text-caption);
}
.legend-item {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
}
.dot {
  width: 12px;
  height: 12px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--line);
  background: var(--surface-page);
}
.dot-1 {
  background: var(--state-info);
  border-color: var(--state-info);
}
.dot-2 {
  background: var(--state-warning);
  border-color: var(--state-warning);
}
.dot-3 {
  background: var(--state-danger);
  border-color: var(--state-danger);
}

.room-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: var(--space-3);
}
.room-card {
  padding: var(--space-4);
  background: var(--surface-card);
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-card);
}
.room-head {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
}
.room-code {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-title);
}
.room-type {
  font-size: 12px;
  color: var(--text-caption);
}
.room-count {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-caption);
}

.bed-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: var(--space-2);
}
.bed-cell {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-2);
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--surface-page);
}
.bed-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
}
.bed-no {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-title);
  font-variant-numeric: tabular-nums;
}
.bed-status {
  font-size: 12px;
  color: var(--text-caption);
}

.st-1,
.st-2,
.st-3 {
  color: var(--text-inverse);
}
.st-1 .bed-no,
.st-1 .bed-status,
.st-2 .bed-no,
.st-2 .bed-status,
.st-3 .bed-no,
.st-3 .bed-status {
  color: var(--text-inverse);
}
.st-1 {
  background: var(--state-info);
  border-color: var(--state-info);
}
.st-2 {
  background: var(--state-warning);
  border-color: var(--state-warning);
}
.st-3 {
  background: var(--state-danger);
  border-color: var(--state-danger);
}

.room-empty,
.map-empty {
  padding: var(--space-5);
  text-align: center;
  font-size: 13px;
  color: var(--text-caption);
}
.room-empty {
  grid-column: 1 / -1;
}
</style>
