<template>
  <div class="login-wrapper">
    <div class="login-container">
      <div class="title-container">
        <h1 class="title">
          <img src="@/assets/test-img/assets-logo-light.svg?url" alt="" class="logo" />
        </h1>
      </div>
      <login />
    </div>
    <div class="companyFooter">
      Copyright @ 2026 心飞养老. All Rights Reserved
    </div>
  </div>
</template>

<script setup lang="ts">
import Login from './components/Login.vue'
</script>

<style lang="less" scoped>
@import url('./index.less');
.login-wrapper {
  position: relative;
  .companyFooter {
    position: absolute;
    bottom: 0;
    background-color: transparent;
    left: 50%;
    transform: translateX(-50%);
    color: rgba(122, 84, 56, 0.85);
    font-size: 13px;
    letter-spacing: 1px;
  }
}
.logo {
  width: 218px;
  height: 52px;
}

// 修改点：小视口下隐藏页脚，避免与登录卡片正文重叠（实测视口高 <645px 时重叠）
@media screen and (max-height: 700px) {
  .companyFooter {
    display: none;
  }
}
</style>
