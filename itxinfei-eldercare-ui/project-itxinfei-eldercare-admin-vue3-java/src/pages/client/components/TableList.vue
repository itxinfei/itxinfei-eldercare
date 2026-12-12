<!-- 基础表格组件 -->
<template>
  <div class="baseList itxinfei-eldercare-card client-list">
    <div class="tableBoxs">
      <t-table
        class="itxinfei-eldercare-table"
        :data="listData"
        :columns="COLUMNS"
        :row-key="rowKey"
        vertical-align="middle"
        :hover="true"
        :loading="dataLoading"
        table-layout="fixed"
      >
        <!-- 序号 -->
        <template #rowIndex="{ rowIndex }">{{ rowIndex + 1 }}</template>
        <!-- end -->
        <!-- 绑定老人-->
        <template #elderNames="{ row }">
          {{ row.elderNames ? row.elderNames : '--' }}
        </template>
        <!-- end -->
        <!-- 暂无数据 -->
        <template #empty>
          <NoData></NoData>
        </template>
        <!-- end -->
      </t-table>
      <!-- 分页 -->
      <t-pagination
        v-if="total > 10"
        v-model="pagination.pageNum"
        v-model:pageSize="pagination.pageSize"
        :total="total"
        @change="onPageChange"
      />
      <!-- end -->
    </div>
  </div>
</template>

<script setup lang="ts">
import { COLUMNS } from '../constants' // 表格列
// 组件
import NoData from '@/components/noData/index.vue'

// 获取父级数据
const props = defineProps({
  // 列表数据
  listData: {
    type: Object,
    default: () => {
      return []
    }
  },
  // 总条数
  total: {
    type: Number,
    default: 0
  },
  // 分页
  pagination: {
    type: Object,
    default: () => ({})
  },
  // 加载状态
  dataLoading: {
    type: Boolean,
    default: false
  }
})
// ------定义变量------
// 行的key
const rowKey = 'index'
const emit = defineEmits(['getCurrent'])
// 点击翻页
const onPageChange = (pageInfo) => {
  emit('getCurrent', pageInfo)
}
</script>

<style lang="less" scoped>
/* 宽度链：防止表格列宽把整页顶宽；超出预算时表格区域内部横滚（见 CLAUDE.md 7.6） */
.client-list {
  width: 100%;
  max-width: 100%;
  min-width: 0;

  .tableBoxs {
    width: 100%;
    max-width: 100%;
    min-width: 0;
    overflow-x: auto;
  }
}
</style>
