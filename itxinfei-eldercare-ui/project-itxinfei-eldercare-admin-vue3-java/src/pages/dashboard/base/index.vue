<!-- 首页 -->
<template>
  <div class="container home-wrapper">
    <!-- 顶部 card  -->
    <top-panel
      class="row-container"
      :baseData="baseData"
      :roleListData="roleListData"
    />
    <!-- 中部图表  -->
    <middle-chart class="row-container" />
    <!-- 列表排名 -->
    <rank-list class="row-container" />
    <!-- 出入库概览 -->
    <!-- <output-overview class="row-container" /> -->
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import TopPanel from './components/TopPanel.vue'
import MiddleChart from './components/MiddleChart.vue'
import RankList from './components/RankList.vue'
import OutputOverview from './components/OutputOverview.vue'
import { getpersonal } from '@/api/user'

// 修改点：原 ref({}) 推断为 Ref<{}>，访问 .roleLabels 等子字段报 TS2339，桥接 any
const baseData = ref<any>({}) // 用户信息
const roleListData = ref('') // 角色
const getpersonalData = async () => {
  const res = await getpersonal()
  baseData.value = res.data
  const arr: string[] = []
  // 修改点：roleLabels 可能为空，增加可选链避免 NPE
  if (Array.isArray(baseData.value.roleLabels)) {
    baseData.value.roleLabels.forEach((ele) => {
      arr.push(ele)
    })
  }
  roleListData.value = arr.join(',')
}
onMounted(() => {
  getpersonalData()
})
</script>
<style lang="less" src="./../index.less"></style>
<style scoped>
.row-container:not(:last-child) {
  margin-bottom: 16px;
}
:deep() .t-card__body {
  padding-top: 0;
}
:deep(a) {
  cursor: pointer;
}
:deep(a:active) {
  color: var(--brand-on-active);
}
:deep(a:hover) {
  color: var(--brand-on);
}
</style>
