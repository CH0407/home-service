<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** 404：对应旧版 error.html 的 404 场景 */
const router = useRouter()
const auth = useAuthStore()
</script>

<template>
  <el-result icon="warning" title="404" sub-title="页面不存在或已被移除">
    <template #extra>
      <el-button type="primary" @click="router.push(auth.homePath)">返回首页</el-button>
    </template>
  </el-result>
</template>
