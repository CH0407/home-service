<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

/** 登录页：对应旧版 auth/login.html（?required 提示、?logout 成功提示、登录后按角色分流） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({ account: '', password: '' })

const rules = {
  account: [{ required: true, message: '请输入用户名或手机号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const isMock = import.meta.env.VITE_USE_MOCK === 'true'

const notice = computed(() => {
  if (route.query.logout) return { type: 'success', text: '您已安全退出登录' }
  if (route.query.required) return { type: 'warning', text: '请先登录后再访问该功能' }
  return null
})

function safeRedirect(path) {
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) return null
  return path
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await auth.login({ account: form.account.trim(), password: form.password })
    ElMessage.success('登录成功')
    const target = safeRedirect(route.query.redirect)
    const canUseTarget = target
      && (auth.isAdmin ? target.startsWith('/admin') : !target.startsWith('/admin'))
    if (canUseTarget) {
      router.replace(target)
    } else {
      router.replace(auth.isAdmin ? '/admin' : '/dashboard')
    }
  } catch {
    // 错误提示已由 axios 拦截器统一弹出
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  if (route.query.required) ElMessage.warning('请先登录后再访问该功能')
})
</script>

<template>
  <div class="auth">
    <el-card class="auth__card" shadow="never">
      <h2>登录</h2>
      <p class="auth__sub">使用用户名或手机号登录家政上门服务平台</p>

      <el-alert v-if="notice" :title="notice.text" :type="notice.type" :closable="false" show-icon class="auth__alert" />

      <el-alert
        v-if="isMock"
        type="info"
        :closable="false"
        show-icon
        title="演示模式：客户 user/user123，管理员 admin/admin123"
        class="auth__alert"
      />

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <el-form-item label="用户名 / 手机号" prop="account">
          <el-input v-model="form.account" autocomplete="username" placeholder="请输入用户名或手机号" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password autocomplete="current-password" placeholder="请输入密码" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" class="auth__submit" :loading="loading" @click="submit">登录</el-button>
      </el-form>

      <p class="auth__foot">
        还没有账号？<RouterLink to="/register">立即注册</RouterLink>
      </p>
    </el-card>
  </div>
</template>

<style scoped>
.auth {
  display: grid;
  place-items: center;
  padding: 56px 16px 72px;
}

.auth__card {
  width: min(420px, 100%);
  border-radius: 18px;
  border: 1px solid #e5e7eb;
  padding: 8px;
}

.auth__card h2 {
  margin: 8px 0 6px;
  font-size: 22px;
}

.auth__sub {
  margin: 0 0 16px;
  color: var(--hs-text-muted);
  font-size: 13px;
}

.auth__alert {
  margin-bottom: 14px;
}

.auth__submit {
  width: 100%;
  margin-top: 4px;
}

.auth__foot {
  margin: 16px 0 0;
  text-align: center;
  font-size: 13px;
  color: var(--hs-text-muted);
}
</style>
