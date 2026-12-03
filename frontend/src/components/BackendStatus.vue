<script setup>
import { onMounted } from 'vue'
import { useAppStore } from '@/stores/app'

/** 后端连通性指示（原首页健康检查逻辑保留，收敛为一个轻量组件） */
const appStore = useAppStore()

onMounted(() => {
  if (appStore.backendStatus === 'idle') {
    appStore.checkBackend()
  }
})
</script>

<template>
  <span class="backend-status">
    <span class="dot" :class="`dot--${appStore.backendStatus}`" />
    <span v-if="appStore.backendStatus === 'online'">后端已连接（Spring Boot 4.1.3）</span>
    <span v-else-if="appStore.backendStatus === 'loading'">正在检测后端…</span>
    <span v-else-if="appStore.backendStatus === 'offline'">后端未连接</span>
    <span v-else>未检测</span>
  </span>
</template>

<style scoped>
.backend-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #9ca3af;
}

.dot--online {
  background: #16a34a;
}

.dot--offline {
  background: #dc2626;
}

.dot--loading {
  background: #f59e0b;
}
</style>
