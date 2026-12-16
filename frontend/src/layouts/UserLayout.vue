<script setup>
import AppNavbar from '@/components/AppNavbar.vue'
import AppFooter from '@/components/AppFooter.vue'
import UserSidebar from '@/components/UserSidebar.vue'
import MobileTabBar from '@/components/MobileTabBar.vue'
</script>

<template>
  <div class="user-layout">
    <AppNavbar />
    <div class="user-layout__body">
      <UserSidebar />
      <main class="user-layout__main">
        <RouterView />
      </main>
    </div>
    <AppFooter />
    <MobileTabBar />
  </div>
</template>

<style scoped>
.user-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.user-layout__body {
  flex: 1;
  width: 100%;
  display: flex;
}

.user-layout__main {
  flex: 1;
  min-width: 0;
  width: 100%;
  max-width: 1400px;
  margin: 0 auto;
  padding: 26px 32px 40px;
}

@media (max-width: 900px) {
  .user-layout__body {
    flex-direction: column;
  }
}

@media (max-width: 768px) {
  .user-layout__main {
    padding: 16px 14px calc(84px + env(safe-area-inset-bottom, 0px));
  }

  /* 移动端由底部 TabBar 承担导航，页脚让位 */
  .user-layout :deep(.footer) {
    display: none;
  }
}
</style>
