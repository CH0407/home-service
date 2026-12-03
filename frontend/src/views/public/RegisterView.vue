<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

/** 注册页：对应旧版 auth/register.html（注册成功后自动登录，跳工作台） */
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({
  username: '',
  nickname: '',
  phone: '',
  password: '',
  confirmPassword: '',
})

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度 3-20 个字符', trigger: 'blur' },
  ],
  nickname: [{ max: 50, message: '昵称不超过 50 个字符', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度 6-64 个字符', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await auth.register({
      username: form.username.trim(),
      nickname: form.nickname.trim() || form.username.trim(),
      phone: form.phone.trim(),
      password: form.password,
    })
    // 旧版注册即登录：这里用刚注册的账号换取 Token
    await auth.login({ account: form.username.trim(), password: form.password })
    ElMessage.success('注册成功，已为你登录')
    router.replace('/dashboard')
  } catch {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <el-card class="auth__card" shadow="never">
      <h2>注册</h2>
      <p class="auth__sub">注册后即可预约上门服务</p>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="3-20 个字符" />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="选填，默认使用用户名" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="11" placeholder="用于登录与联系" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="6-64 个字符" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" show-password placeholder="再次输入密码" />
        </el-form-item>
        <el-button type="primary" class="auth__submit" :loading="loading" @click="submit">注册并登录</el-button>
      </el-form>

      <p class="auth__foot">
        已有账号？<RouterLink to="/login">直接登录</RouterLink>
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
  width: min(460px, 100%);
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
