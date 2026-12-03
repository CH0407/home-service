<script setup>
import { useRouter } from 'vue-router'

/** 404：对应旧版 error.html 的 404 场景 */
const router = useRouter()
</script>

<template>
  <el-result icon="warning" title="404" sub-title="页面不存在或已被移除">
    <template #extra>
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
    </template>
  </el-result>
</template>
