<!-- 配置值差异展示：前值 / 后值逐行对照，变化行高亮（新增绿、删除红） -->
<template>
  <div class="diff">
    <div v-for="(row, index) in rows" :key="index" class="diff-row">
      <div class="diff-cell diff-old" :class="{ changed: row.changed }">
        {{ row.left || '（空）' }}
      </div>
      <div class="diff-cell diff-new" :class="{ changed: row.changed }">
        {{ row.right || '（空）' }}
      </div>
    </div>
    <div v-if="!rows.length" class="diff-empty">无差异</div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps({
  before: {
    type: String,
    default: ''
  },
  after: {
    type: String,
    default: ''
  }
})

// 尝试按 JSON 美化后逐行对照；非 JSON 则按原文一行
const pretty = (value: string) => {
  if (!value) {
    return ''
  }
  const text = String(value).trim()
  if (!text) {
    return ''
  }
  if (text.startsWith('{') || text.startsWith('[')) {
    try {
      return JSON.stringify(JSON.parse(text), null, 2)
    } catch (e) {
      return text
    }
  }
  return text
}

const rows = computed(() => {
  const left = pretty(props.before).split('\n')
  const right = pretty(props.after).split('\n')
  if (!left.length && !right.length) {
    return []
  }
  const max = Math.max(left.length, right.length, 1)
  const result: Array<{ left: string; right: string; changed: boolean }> = []
  for (let i = 0; i < max; i += 1) {
    const l = left[i] ?? ''
    const r = right[i] ?? ''
    result.push({ left: l, right: r, changed: l !== r })
  }
  return result
})
</script>

<style lang="less" scoped>
.diff {
  border: 1px solid var(--td-border-level-1-color);
  border-radius: var(--td-radius-small);
  overflow: hidden;
  font-family: 'Fira Code', SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  line-height: 20px;
}

.diff-row {
  display: flex;
  border-bottom: 1px solid var(--td-border-level-1-color);

  &:last-child {
    border-bottom: none;
  }
}

.diff-cell {
  flex: 1;
  padding: 1px 10px;
  white-space: pre-wrap;
  word-break: break-word;
  color: var(--td-text-color-secondary);

  &.diff-old {
    border-right: 1px solid var(--td-border-level-1-color);
  }

  &.changed {
    &.diff-old {
      background: var(--td-error-color-light);
      color: var(--td-error-color);
    }

    &.diff-new {
      background: var(--td-success-color-light);
      color: var(--td-success-color);
    }
  }
}

.diff-empty {
  padding: 12px;
  text-align: center;
  color: var(--td-text-color-placeholder);
}
</style>
