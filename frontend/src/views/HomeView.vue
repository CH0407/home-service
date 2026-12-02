<script setup>
import { computed, onMounted } from 'vue'
import { CircleCheckFilled, CircleCloseFilled, Loading } from '@element-plus/icons-vue'
import StatusCard from '@/components/StatusCard.vue'
import { useAppStore } from '@/stores/app'
import { formatDateTime } from '@/utils'

// 与后端 Spring Boot 版本保持一致（见 backend/pom.xml）
const SPRING_BOOT_VERSION = '4.1.3'

const appStore = useAppStore()
const { backendStatus, backendTime, lastCheckedAt } = appStore

const online = computed(() => backendStatus === 'online')
const loading = computed(() => backendStatus === 'loading')

const statusText = computed(() => {
  if (loading.value) return '正在检测后端连接…'
  return online.value
    ? `后端已连接（Spring Boot ${SPRING_BOOT_VERSION}）`
    : '后端未连接'
})

function refresh() {
  appStore.checkBackend()
}

onMounted(() => {
  appStore.checkBackend()
})
</script>

<template>
  <section class="home">
    <div class="hero">
      <el-tag effect="plain" round class="hero__tag">前端骨架已就绪</el-tag>
      <h1>家政上门服务平台</h1>
      <p>
        Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios。
        开发环境通过 <code>/api</code> 代理访问 <code>http://localhost:8080</code> 的 Spring Boot 后端。
      </p>
    </div>

    <StatusCard title="后端连通性" :status="backendStatus" class="home__card">
      <div class="health">
        <el-icon v-if="loading" class="is-loading health__icon"><Loading /></el-icon>
        <el-icon v-else-if="online" class="health__icon health__icon--ok"><CircleCheckFilled /></el-icon>
        <el-icon v-else class="health__icon health__icon--bad"><CircleCloseFilled /></el-icon>
        <span :class="['health__text', online ? 'is-ok' : loading ? '' : 'is-bad']">{{ statusText }}</span>
      </div>

      <el-descriptions :column="1" border size="small" class="health__meta">
        <el-descriptions-item label="接口">GET /api/health</el-descriptions-item>
        <el-descriptions-item label="服务时间">{{ formatDateTime(backendTime) }}</el-descriptions-item>
        <el-descriptions-item label="最近检测">{{ lastCheckedAt || '--' }}</el-descriptions-item>
      </el-descriptions>

      <el-button type="primary" :loading="loading" class="health__btn" @click="refresh">
        重新检测
      </el-button>
    </StatusCard>
  </section>
</template>

<style scoped>
.home {
  max-width: 880px;
  margin: 0 auto;
}

.hero {
  padding: 28px 0 26px;
}

.hero__tag {
  margin-bottom: 14px;
}

.hero h1 {
  margin: 0 0 12px;
  font-size: clamp(26px, 3.4vw, 38px);
  letter-spacing: -0.02em;
}

.hero p {
  margin: 0;
  max-width: 640px;
  color: var(--hs-text-muted);
  line-height: 1.75;
}

.hero code {
  padding: 2px 6px;
  border-radius: 6px;
  background: #eef2ff;
  color: #4338ca;
  font-size: 13px;
}

.home__card {
  margin-top: 6px;
}

.health {
  display: flex;
  align-items: center;
  gap: 10px;
}

.health__icon {
  font-size: 22px;
  color: var(--hs-primary);
}

.health__icon--ok {
  color: #16a34a;
}

.health__icon--bad {
  color: #dc2626;
}

.health__text {
  font-size: 16px;
  font-weight: 600;
}

.health__text.is-ok {
  color: #16a34a;
}

.health__text.is-bad {
  color: #dc2626;
}

.health__meta {
  margin-top: 18px;
}

.health__btn {
  margin-top: 18px;
  border-radius: 10px;
}
</style>
