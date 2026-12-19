<script setup>
import { onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { sendPhoneCode } from '@/api/auth'

/** 注册页：手机号（学号）作为登录凭证，注册成功后自动登录并跳工作台 */
const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const loading = ref(false)
const form = reactive({
  nickname: '',
  phone: '',
  password: '',
  confirmPassword: '',
  verificationCode: '',
})
const codeSending = ref(false)
const countdown = ref(0)
let timer = null
onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})

const rules = {
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度 2-20 个字符', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '手机号需为 11 位数字', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/, message: '密码至少 8 位且需包含字母和数字', trigger: 'blur' },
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
  verificationCode: [
    { required: true, message: '请输入手机号验证码', trigger: 'blur' },
    { pattern: /^\d{6}$/, message: '验证码必须为 6 位数字', trigger: 'blur' },
  ],
}

async function requestCode() {
  if (!/^1\d{10}$/.test(form.phone)) {
    ElMessage.warning('请先输入正确的手机号')
    return
  }
  codeSending.value = true
  try {
    const result = await sendPhoneCode({ phone: form.phone, purpose: 'REGISTER' })
    if (result.devCode) {
      form.verificationCode = result.devCode
      ElMessage.info('当前为测试短信，验证码已自动填入')
    } else {
      ElMessage.success('验证码已发送')
    }
    countdown.value = 60
    timer = window.setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) window.clearInterval(timer)
    }, 1000)
  } finally {
    codeSending.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await auth.register({
      nickname: form.nickname.trim(),
      phone: form.phone.trim(),
      password: form.password,
      verificationCode: form.verificationCode.trim(),
    })
    // 注册后使用手机号换取 Token
    await auth.login({ account: form.phone.trim(), password: form.password })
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
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" maxlength="20" placeholder="2-20 个字符" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="11" placeholder="11 位数字，用于登录与联系" />
        </el-form-item>
        <el-form-item label="手机号验证码" prop="verificationCode">
          <div class="code-row">
            <el-input v-model="form.verificationCode" maxlength="6" placeholder="6 位验证码" />
            <el-button :loading="codeSending" :disabled="countdown > 0" @click="requestCode">
              {{ countdown > 0 ? `${countdown}s` : '获取验证码' }}
            </el-button>
          </div>
          <span class="code-tip">没有短信凭证时使用明确标识的测试验证码</span>
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 8 位，含字母和数字" />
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

.code-row { display: flex; gap: 8px; width: 100%; }
.code-tip { color: var(--hs-text-muted); font-size: 12px; }

.auth__foot {
  margin: 16px 0 0;
  text-align: center;
  font-size: 13px;
  color: var(--hs-text-muted);
}
</style>
