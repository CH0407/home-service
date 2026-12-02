import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getHealth } from '@/api/health'

export const useAppStore = defineStore('app', () => {
  /** idle | loading | online | offline */
  const backendStatus = ref('idle')
  const backendTime = ref('')
  const lastCheckedAt = ref('')

  async function checkBackend() {
    backendStatus.value = 'loading'
    try {
      const data = await getHealth()
      backendStatus.value = data?.status === 'up' ? 'online' : 'offline'
      backendTime.value = data?.time || ''
    } catch {
      // 错误提示已由 axios 拦截器统一弹出，这里只更新连接状态
      backendStatus.value = 'offline'
      backendTime.value = ''
    } finally {
      lastCheckedAt.value = new Date().toLocaleString('zh-CN')
    }
    return backendStatus.value
  }

  return { backendStatus, backendTime, lastCheckedAt, checkBackend }
})
