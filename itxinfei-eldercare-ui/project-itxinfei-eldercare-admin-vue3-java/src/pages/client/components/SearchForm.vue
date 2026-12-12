<!-- 搜索框区域 -->
<template>
  <div class="itxinfei-eldercare-toolbar client-search">
    <t-form layout="inline" :label-width="98" @submit.prevent="handleSearch">
      <t-form-item label="客户昵称：">
        <t-input
          v-model="searchData.nickname"
          type="search"
          placeholder="请输入"
          clearable
          @enter="handleSearch"
          @clear="handleClear('nickname')"
        />
      </t-form-item>
      <t-form-item label="客户手机号：">
        <t-input
          v-model="searchData.phone"
          type="search"
          placeholder="请输入"
          clearable
          @enter="handleSearch"
          @clear="handleClear('phone')"
        />
      </t-form-item>
      <!-- 按钮区域 -->
      <t-form-item>
        <t-space>
          <t-button theme="default" @click="handleReset">重置</t-button>
          <t-button theme="primary" @click="handleSearch">搜索</t-button>
        </t-space>
      </t-form-item>
    </t-form>
  </div>
</template>

<script setup lang="ts">
// 获取父组件值、方法
const props = defineProps({
  // 搜索对象
  searchData: {
    type: Object,
    default: () => ({})
  }
})
// 触发父组件的方法
const emit: Function = defineEmits([
  'handleSearch',
  'handleReset',
  'handleClear'
])
// 重置：字段清空由父组件 handleReset 统一重置，这里只转发事件
const handleReset = () => {
  emit('handleReset')
}
// 搜索表单
const handleSearch = () => {
  emit('handleSearch')
}
// 清空
const handleClear = (v) => {
  emit('handleClear', v)
}
</script>

<style lang="less" scoped>
/* 筛选条限宽：避免 inline 表单项总宽超出内容区被裁 */
.client-search {
  width: 100%;

  .t-form {
    width: 100%;
    flex-wrap: wrap;
    row-gap: var(--space-3);
  }
}
</style>
