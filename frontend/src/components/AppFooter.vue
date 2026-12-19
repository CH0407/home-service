<script setup>
import BackendStatus from '@/components/BackendStatus.vue'
</script>

<template>
  <footer class="footer">
    <div class="footer__inner">
      <span>家政上门服务平台</span>
      <span class="footer__divider">·</span>
      <span>在线客服工单 · 24 小时内首次响应</span>
      <span class="footer__divider">·</span>
      <BackendStatus />
    </div>
  </footer>
</template>

<style scoped>
.footer {
  border-top: 1px solid #e5e7eb;
  background: #fff;
}

.footer__inner {
  max-width: 1240px;
  margin: 0 auto;
  padding: 16px clamp(16px, 4vw, 32px);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.footer__divider {
  opacity: 0.5;
}
</style>
