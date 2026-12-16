import axios from 'axios'
import { ElMessage } from 'element-plus'
import { notifySessionExpired, readToken } from '@/utils/session'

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
    const token = readToken()
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

/**
 * 登录失效统一处理：交给 main.js 注册的处理器清理 Pinia 与 localStorage，
 * 跳回登录页并保留回跳地址（处理器在 main.js 初始化，避免循环依赖）。
 */
let redirecting = false
function expireSession() {
  if (redirecting) return
  redirecting = true
  notifySessionExpired('登录已失效，请重新登录')
  setTimeout(() => { redirecting = false }, 1500)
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
