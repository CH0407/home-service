<script setup>
import AppNavbar from '@/components/AppNavbar.vue'
import AppFooter from '@/components/AppFooter.vue'
import UserSidebar from '@/components/UserSidebar.vue'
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
  display: flex;
}

.user-layout__main {
  flex: 1;
  padding: 24px clamp(16px, 3vw, 32px) 40px;
  min-width: 0;
}

@media (max-width: 900px) {
  .user-layout__body {
    flex-direction: column;
  }
}
</style>
