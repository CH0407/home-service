import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一请求实例
 * 后端统一返回 { code, message, data }，code === 0 表示成功。
 * 拦截器把 data 直接返回给调用方；code !== 0 时弹出 ElMessage 并 reject。
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
})

// 开发演示：只接管 /v1/** 业务接口，/health 等基础接口仍走真实后端（VITE_USE_MOCK=true 时生效）
if (import.meta.env.VITE_USE_MOCK === 'true') {
  let mockAdapter = null
  const realAdapter = axios.getAdapter(axios.defaults.adapter)

  request.defaults.adapter = async (config) => {
    if (!String(config.url || '').startsWith('/v1')) {
      return realAdapter(config)
    }
    if (!mockAdapter) {
      const { createMockAdapter } = await import('@/mock')
      mockAdapter = createMockAdapter()
    }
    return mockAdapter(config)
  }
}

request.interceptors.request.use(
  (config) => {
    // 与 stores/auth.js 的 TOKEN_KEY 保持一致
    const token = localStorage.getItem('hs.token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

/**
 * 登录失效统一处理：清 Pinia + localStorage，跳回登录页并保留回跳地址。
 * 使用动态 import 避免 router → store → api → router 的循环依赖。
 */
let redirecting = false
async function expireSession(message = '登录已失效，请重新登录') {
  if (redirecting) return
  redirecting = true
  try {
    const [{ useAuthStore }, { default: router }] = await Promise.all([
      import('@/stores/auth'),
      import('@/router'),
    ])
    useAuthStore().clear()
    const current = router.currentRoute.value
    if (current.name !== 'login') {
      await router.replace({ name: 'login', query: { redirect: current.fullPath, required: '1' } })
    }
  } catch {
    window.location.href = '/login'
  } finally {
    ElMessage.error(message)
    setTimeout(() => { redirecting = false }, 1500)
  }
}

const AUTH_ENDPOINT = /\/v1\/auth\/(tokens|accounts|login|register)|\/auth\/(login|register)/

request.interceptors.response.use(
  (response) => {
    const body = response.data

    // 非标准响应（如静态资源、空响应）原样返回
    if (!body || typeof body !== 'object' || !('code' in body)) {
      return body
    }

    // 业务层登录失效（HTTP 200 但 code 1002）
    if (body.code === 1002) {
      expireSession()
      return Promise.reject(new Error(body.message || '登录已失效'))
    }

    if (body.code !== 0) {
      const message = body.message || '请求失败'
      ElMessage.error(message)
      return Promise.reject(new Error(message))
    }

    return body.data
  },
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }

    const status = error.response?.status
    const businessCode = error.response?.data?.code
    const isAuthRequest = AUTH_ENDPOINT.test(error.config?.url || '')

    // 登录接口自身的 401 不能触发"退出并跳转"，否则会把密码错误提示覆盖掉
    if ((status === 401 || businessCode === 1002) && !isAuthRequest) {
      expireSession()
      return Promise.reject(error)
    }

    const serverMessage = error.response?.data?.message
    let message = serverMessage

    if (!message) {
      if (error.code === 'ECONNABORTED') {
        message = '请求超时，请稍后重试'
      } else if (status === 401) {
        message = '登录已失效，请重新登录'
      } else if (status === 403) {
        message = '没有访问权限'
      } else if (status) {
        message = `请求失败（HTTP ${status}）`
      } else {
        message = '网络异常，请确认后端服务已启动'
      }
    }

    ElMessage.error(message)
    return Promise.reject(error)
  },
)

export default request
