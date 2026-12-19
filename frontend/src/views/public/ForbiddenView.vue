<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** 403：对应旧版 /admin/access-denied */
const router = useRouter()
const auth = useAuthStore()

/** 切换账号：先退出登录态再跳登录页，避免已登录访问登录页又被弹回 */
async function switchAccount() {
  await auth.logout()
  router.push({ name: 'login', query: { logout: '1' } })
}
</script>

<template>
  <el-result icon="error" title="403" sub-title="当前账号无权访问该页面">
    <template #extra>
      <el-button type="primary" @click="router.push(auth.homePath)">返回首页</el-button>
      <el-button @click="switchAccount">切换账号</el-button>
    </template>
  </el-result>
</template>
