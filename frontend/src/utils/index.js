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

export { fenToYuan, yuanToFen, statusText, statusType } from './format'
