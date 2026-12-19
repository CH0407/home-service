/** 统一出口：格式化与状态映射工具 */

/** 把 ISO 时间字符串格式化为本地可读时间 */
export function formatDateTime(value) {
  if (!value) return '--'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return '--'
  return date.toLocaleString('zh-CN', { hour12: false })
}

/** 当前时间字符串，用于展示最近一次检测时间 */
export function nowText() {
  return new Date().toLocaleString('zh-CN', { hour12: false })
}

/** 仅接受站内绝对路径，避免开放重定向；非法值返回空字符串 */
export function safeInternalPath(path) {
  if (typeof path !== 'string') return ''
  if (!path.startsWith('/') || path.startsWith('//')) return ''
  return path
}

/** 解析 query 中的正整数 ID（如 staffId），非法返回 null */
export function parsePositiveId(value) {
  const id = Number(value)
  return Number.isInteger(id) && id > 0 ? id : null
}

/** 投诉提交成功后的直达定位：跳转「我的投诉」并高亮指定工单 */
export function complaintDetailRoute(id) {
  return id ? { path: '/my-complaints', query: { id } } : '/my-complaints'
}

export { fenToYuan, yuanToFen, statusText, statusType } from './format'
