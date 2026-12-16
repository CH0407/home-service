/**
 * 本地登录态存储与「登录失效」事件桥接。
 *
 * <p>由 api/request.js、stores/auth.js、main.js 共用，避免 request → store → router 的循环依赖，
 * 也不再需要动态 import 拆分。</p>
 */
export const TOKEN_KEY = 'hs.token'
export const USER_KEY = 'hs.user'

let expiredHandler = null

/** 由 main.js 注册：清理 Pinia 登录态并跳回登录页。 */
export function setSessionExpiredHandler(handler) {
  expiredHandler = handler
}

export function readToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function clearSessionStorage() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function notifySessionExpired(message) {
  if (expiredHandler) expiredHandler(message)
}
