<script setup>
import { useRouter } from 'vue-router'

/** 403：对应旧版 /admin/access-denied */
const router = useRouter()
</script>

<template>
  <el-result icon="error" title="403" sub-title="当前账号无权访问该页面">
    <template #extra>
      <el-button type="primary" @click="router.push('/')">返回首页</el-button>
      <el-button @click="router.push('/login')">切换账号</el-button>
    </template>
  </el-result>
</template>
