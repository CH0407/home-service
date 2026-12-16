<script setup>
import AppNavbar from '@/components/AppNavbar.vue'
import AppFooter from '@/components/AppFooter.vue'
</script>

<template>
  <div class="public-layout">
    <AppNavbar />
    <main class="public-layout__main">
      <RouterView />
    </main>
    <AppFooter />
  </div>
</template>

<style scoped>
.public-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.public-layout__main {
  flex: 1;
}

/* 公开页（首页 / 服务项目 / 服务人员）顶部与页脚内容宽度与首页 1200px 对齐 */
.public-layout :deep(.navbar__inner),
.public-layout :deep(.footer__inner) {
  max-width: 1200px;
}
</style>
