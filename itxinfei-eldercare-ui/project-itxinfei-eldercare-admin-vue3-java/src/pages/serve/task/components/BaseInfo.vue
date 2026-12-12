<!-- 护理信息 -->
<template>
  <!-- 基本信息 -->
  <t-card title="基本信息">
    <div class="info-block">
      <div class="info-item">
        <h1 class="label-wt-long">老人姓名：</h1>
        <span>{{ baseData.elderName || '--' }}</span>
      </div>
      <div class="info-item">
        <h1 class="label-wt-long">护理等级：</h1>
        <span>{{ baseData.lname || '--' }}</span>
      </div>
      <div class="info-item">
        <h1 class="label-wt-long">性别：</h1>
        <span>{{ baseData.sex ? '女' : '男' }}</span>
      </div>
      <div class="info-item">
        <h1 class="label-wt-long">年龄：</h1>
        <span>{{ baseData.age || '--' }}</span>
      </div>
      <div class="info-item">
        <h1 class="label-wt-long">床位号：</h1>
        <span>{{ baseData.bedNumber }}</span>
      </div>
      <div class="info-item">
        <h1 class="label-wt-long">护理员姓名：</h1>
        <span>{{
          baseData.nursingName ? baseData.nursingName.join(',') : '--'
        }}</span>
      </div>
      <div class="info-item headImg">
        <span class="img">
          <t-image-viewer :images="[imageSrc]">
            <template #trigger="{ open }">
              <div class="tdesign-demo-image-viewer__ui-image">
                <img
                  alt="老人照片"
                  :src="imageSrc"
                  class="tdesign-demo-image-viewer__ui-image--img"
                  @error="onImageError"
                />
                <div
                  class="tdesign-demo-image-viewer__ui-image--hover"
                  @click="open"
                >
                  <span><ZoomInIcon size="1.8em" /></span>
                </div>
              </div>
            </template>
          </t-image-viewer>
        </span>
      </div>
    </div>
  </t-card>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ZoomInIcon } from 'tdesign-icons-vue-next'
// 修改点：默认头像改用本地资源，避免外链失效导致破图
import defaultAvatar from '@/assets/test-img/pic-touxiang.png'
// 获取父组件值、方法
const props = defineProps({
  // 基本信息数据
  baseData: {
    type: Object,
    default: () => {
      return {}
    }
  }
})
// 修改点：业务图为空时回退本地默认头像；业务图加载失败同样回退（避免循环触发 error）
const imageSrc = computed(() => props.baseData?.image || defaultAvatar)
const onImageError = (e) => {
  if (e.target.src !== defaultAvatar) e.target.src = defaultAvatar
}
// ------定义变量------
// 触发父级事件
</script>
<style lang="less" scoped>
.info-block {
  position: relative;
  .headImg {
    position: absolute;
    right: 0;
    width: auto;
    // padding-bottom: 12px;
    padding-top: 10px;
  }
  :deep(.tdesign-demo-image-viewer__ui-image),
  :deep(.img) {
    width: 90px;
    height: 90px;
  }
}
</style>
