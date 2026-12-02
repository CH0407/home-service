<script setup>
import { RouterView } from 'vue-router'
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="brand">
        <span class="brand-mark">HS</span>
        <div class="brand-text">
          <strong>家政上门服务平台</strong>
          <small>Home Service Platform</small>
        </div>
      </div>
    </header>

    <main class="app-main">
      <RouterView />
    </main>

    <footer class="app-footer">Vue 3 + Vite + Element Plus · 前端骨架</footer>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100%;
  display: flex;
  flex-direction: column;
}

.app-header {
  padding: 20px clamp(20px, 6vw, 72px);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand-mark {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #3b82f6, #22c55e);
  color: #fff;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text small {
  color: var(--hs-text-muted);
  font-size: 12px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.app-main {
  flex: 1;
  padding: 8px clamp(20px, 6vw, 72px) 40px;
}

.app-footer {
  padding: 16px;
  text-align: center;
  font-size: 12px;
  color: var(--hs-text-muted);
}
</style>
