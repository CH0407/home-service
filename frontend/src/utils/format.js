/** 金额：数据库/接口统一用「分」，展示时转元 */
export function fenToYuan(fen, { withSymbol = true, digits = 2 } = {}) {
  if (fen === null || fen === undefined || fen === '') return '--'
  const value = Number(fen) / 100
  if (Number.isNaN(value)) return '--'
  const text = value.toLocaleString('zh-CN', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  })
  return withSymbol ? `¥${text}` : text
}

/** 元 → 分（表单提交前调用，避免浮点误差） */
export function yuanToFen(yuan) {
  if (yuan === null || yuan === undefined || yuan === '') return 0
  return Math.round(Number(yuan) * 100)
}

/** 状态码 → 中文文案 */
export function statusText(dict, code, fallback = '--') {
  return dict?.[code]?.text ?? fallback
}

/** 状态码 → el-tag 的 type */
export function statusType(dict, code, fallback = 'info') {
  return dict?.[code]?.type ?? fallback
}
