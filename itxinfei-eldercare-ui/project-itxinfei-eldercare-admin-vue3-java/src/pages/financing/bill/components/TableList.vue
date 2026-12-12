<!-- 基础表格组件 -->
<template>
  <div class="baseList">
    <div class="tableBoxs">
      <t-table
        :data="listData"
        :columns="COLUMNS"
        :row-key="rowKey"
        vertical-align="middle"
        :hover="true"
        :loading="dataLoading"
        table-layout="fixed"
        table-content-width="100%"
      >
        <!-- 序号 -->
        <template #rowIndex="{ rowIndex }">{{ rowIndex + 1 }}</template>
        <!-- end -->
        <!-- 账单编号（超长省略，悬停显示完整值） -->
        <template #billNo="{ row }">
          <div class="itxinfei-eldercare-mono itxinfei-eldercare-ellipsis" :title="row.billNo">{{ row.billNo }}</div>
        </template>
        <!-- end -->
        <!-- 类型 / 月份 -->
        <template #billTypeMonth="{ row }">
          <div class="cell-main">
            <span class="cell-main__text">
              {{ row.billType === 1 ? '费用账单' : '月度账单' }}
            </span>
            <span class="cell-main__sub">{{ row.billMonth || '-' }}</span>
          </div>
        </template>
        <!-- end -->
        <!-- 老人信息（姓名 + 身份证号） -->
        <template #elderInfo="{ row }">
          <div class="cell-main">
            <span class="cell-main__text">{{ row.elderVo?.name || '-' }}</span>
            <span class="cell-main__sub itxinfei-eldercare-mono">
              {{ row.elderVo?.idCardNo || '-' }}
            </span>
          </div>
        </template>
        <!-- end -->
        <!-- 金额（主：应付，副：账单金额） -->
        <template #amountPair="{ row }">
          <div class="cell-main">
            <span class="cell-main__text itxinfei-eldercare-num">
              {{
                isDecimals(row.payableAmount)
                  ? decimalsReplenish(row.payableAmount)
                  : row.payableAmount + '.00'
              }}
            </span>
            <span class="cell-main__sub itxinfei-eldercare-num">
              账单
              {{
                isDecimals(row.billAmount)
                  ? decimalsReplenish(row.billAmount)
                  : row.billAmount + '.00'
              }}
            </span>
          </div>
        </template>
        <!-- end -->
        <!-- 支付截止 / 创建 -->
        <template #timePair="{ row }">
          <div class="cell-main">
            <span class="cell-main__text" :title="row.paymentDeadline">
              {{ row.paymentDeadline }}
            </span>
            <span class="cell-main__sub" :title="row.createTime">
              {{ row.createTime }}
            </span>
          </div>
        </template>
        <!-- end -->
        <!-- 交易状态 -->
        <template #transactionStatus="{ row }">
          <t-tag theme="warning" variant="light" size="small" v-if="row.transactionStatus === 0"
            >待支付</t-tag
          >
          <t-tag
            theme="success"
            variant="light"
            size="small"
            v-else-if="row.transactionStatus === 1"
            >已支付</t-tag
          >
          <t-tag theme="default" variant="light" size="small" v-else
            >已关闭</t-tag
          >
        </template>
        <!-- end -->
        <!-- 操作栏 -->
        <template #op="{ row }">
          <div class="operateCon">
            <!-- 账单状态（0：未支付，1已支付, 2已关闭） -->
            <a
              class="font-bt"
              :class="
                (row.transactionStatus !== 0 && row.billType === 0) ||
                (row.transactionStatus <= 2 && row.billType === 1)
                  ? 'disabled'
                  : ''
              "
              @click="handlePay(row)"
              >支付</a
            >
            <a
              class="font-bt"
              :class="row.transactionStatus !== 0 ? 'disabled' : ''"
              @click="handleCancel(row)"
              >取消</a
            >
            <a class="font-bt" @click="handleOpen(row)">查看</a>
          </div>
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
import { useRouter } from 'vue-router'
import { isDecimals } from '@/utils/validate'
import { COLUMNS } from '../constants' // 表格列
import { decimalsReplenish } from '@/utils/index'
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
const router = useRouter() // 获取全局
// 行的key
const rowKey = 'index'
const emit = defineEmits(['handleOpen', 'getCurrent', 'handleCancelOpen'])
// 打开操作弹窗
const handleOpen = (val) => {
  router.push({
    path: `/finance/billDetails`,
    query: {
      id: val.id
    }
  })
}
// 支付
const handlePay = (row) => {
  if (
    (row.transactionStatus !== 0 && row.billType === 0) ||
    (row.transactionStatus <= 2 && row.billType === 1)
  ) {
    return false
  }
  emit('handleOpen', row.id)
}
// 取消
const handleCancel = (row) => {
  if (row.transactionStatus !== 0) {
    return false
  }
  emit('handleCancelOpen', row)
}
// 点击翻页
const onPageChange = (pageInfo) => {
  emit('getCurrent', pageInfo)
}
</script>
