/**
 * 与旧版 Thymeleaf 页面保持一致的下拉选项与状态文案。
 * 注意：新后端 /api/v1 使用英文状态码（见 docs/03-数据库.md），
 * 这里只负责「英文码 → 中文文案」的展示映射，不要用中文码回写接口。
 */

/** 角色 */
export const ROLES = {
  USER: '客户',
  STAFF: '认证服务人员',
  ADMIN: '管理员',
  SUPER_ADMIN: '超级管理员',
}

/** 服务人员状态（旧页面：空闲/已预订/已成交/待审核/已驳回） */
export const STAFF_STATUS = {
  PENDING_REVIEW: { text: '待审核', type: 'info' },
  REJECTED: { text: '已驳回', type: 'danger' },
  IDLE: { text: '空闲', type: 'success' },
  BOOKED: { text: '已预订', type: 'warning' },
  SERVED: { text: '已成交', type: 'primary' },
}

/** 订单状态（旧页面：待服务/服务中/已完成/已取消，新版增加待确认/已拒绝/服务中） */
export const ORDER_STATUS = {
  PENDING_CONFIRM: { text: '待确认', type: 'warning' },
  CONFIRMED: { text: '已确认', type: 'primary' },
  IN_SERVICE: { text: '服务中', type: 'warning' },
  COMPLETION_PENDING: { text: '待确认完成', type: 'warning' },
  COMPLETED: { text: '已完成', type: 'success' },
  CANCELLED: { text: '已取消', type: 'info' },
  REJECTED: { text: '已拒绝', type: 'danger' },
}

/** 投诉工单状态 */
export const COMPLAINT_STATUS = {
  PENDING: { text: '待处理', type: 'warning' },
  PROCESSING: { text: '处理中', type: 'primary' },
  RESOLVED: { text: '已解决', type: 'success' },
  CLOSED: { text: '已关闭', type: 'info' },
}

/** 投诉类型 */
export const COMPLAINT_TYPE = {
  SERVICE_QUALITY: '服务质量',
  SERVICE_ATTITUDE: '服务态度',
  LATE_ARRIVAL: '迟到爽约',
  PRICE_DISPUTE: '费用争议',
  OTHER: '其他问题',
}

/** 投诉补偿方式：只走线上红包或优惠券，不提供线下转账 */
export const COMPENSATION_TYPE = {
  NONE: '不补偿',
  RED_PACKET: '现金红包',
  COUPON: '优惠券',
}

/** 入驻申请状态（旧页面：待审核/已通过/已驳回） */
export const APPLICATION_STATUS = {
  PENDING: { text: '待审核', type: 'warning' },
  APPROVED: { text: '已通过', type: 'success' },
  REJECTED: { text: '已驳回', type: 'danger' },
}

/** 结算状态（T+1 生成明细，出款渠道待接入） */
export const INCOME_STATUS = {
  PENDING: { text: '待打款', type: 'warning' },
  SETTLED: { text: '已登记打款', type: 'success' },
}

/** 预约单状态（旧页面硬编码：待确认/已确认/已完成/已取消） */
export const APPOINTMENT_STATUS = {
  PENDING_CONFIRM: { text: '待确认', type: 'warning' },
  CONFIRMED: { text: '已确认', type: 'primary' },
  COMPLETED: { text: '已完成', type: 'success' },
  CANCELLED: { text: '已取消', type: 'info' },
  CONVERTED: { text: '已转订单', type: 'success' },
}

/** 服务项目状态 */
export const ITEM_STATUS = {
  DRAFT: { text: '草稿', type: 'info' },
  PENDING_REVIEW: { text: '待审核', type: 'warning' },
  REJECTED: { text: '已驳回', type: 'danger' },
  ON_SALE: { text: '上架', type: 'success' },
  OFF_SHELF: { text: '下架', type: 'info' },
}

/** 服务人员信用等级（对应后端 staff_scores.level） */
export const SCORE_LEVEL = {
  EXCELLENT: { text: '优秀', type: 'danger' },
  GOOD: { text: '良好', type: 'warning' },
  PASS: { text: '合格', type: 'success' },
  IMPROVING: { text: '新手', type: 'info' },
}

/** 等级对应的可视化色调（与服务项目 / 服务人员卡片共用） */
const LEVEL_TONES = { EXCELLENT: 'amber', GOOD: 'blue', PASS: 'green', IMPROVING: 'slate' }

export function scoreLevelTone(level) {
  return LEVEL_TONES[level] || 'slate'
}

/** 支付渠道 */
export const PAYMENT_CHANNEL = {
  WECHAT: { text: '微信支付' },
  ALIPAY: { text: '支付宝' },
  MOCK: { text: '模拟支付' },
}

/** 退款状态 */
export const REFUND_STATUS = {
  PROCESSING: { text: '处理中', type: 'warning' },
  SUCCESS: { text: '退款成功', type: 'success' },
  FAILED: { text: '退款失败', type: 'danger' },
}

/** 支付状态 */
export const PAYMENT_STATUS = {
  PENDING: { text: '待支付', type: 'warning' },
  SUCCESS: { text: '支付成功', type: 'success' },
  FAILED: { text: '支付失败', type: 'danger' },
  CLOSED: { text: '已关闭', type: 'info' },
}

/** 服务类型（旧页面 StaffApplicationService.SERVICE_TYPES） */
export const SERVICE_TYPES = [
  '保洁清洗',
  '家电维修',
  '母婴护理',
  '老人陪护',
  '烹饪保姆',
  '搬家搬运',
  '其他',
]

/** 服务项目分类（旧 order/item 表单硬编码） */
export const ITEM_CATEGORIES = [
  '保洁清洗',
  '开荒保洁',
  '家电维修',
  '母婴护理',
  '老人陪护',
  '烹饪保姆',
  '搬家搬运',
  '其他',
]

/** 计价单位（旧页面硬编码） */
export const UNITS = ['次', '小时', '天', '月', '件', '平方米']

/** 标准计价类型 */
export const PRICING_TYPE = {
  FIXED: '固定套餐',
  HOURLY: '按小时',
  AREA: '按面积',
  PIECE: '按件',
  QUOTE: '询价项目',
}

/** 性别（旧页面 GENDERS，表单下拉仍用中文值） */
export const GENDERS = ['女', '男']

/** 性别枚举（后端 Gender：MALE / FEMALE / UNKNOWN） */
export const GENDER = {
  MALE: { text: '男', type: 'primary' },
  FEMALE: { text: '女', type: 'danger' },
  UNKNOWN: { text: '未知', type: 'info' },
}

/** 预约时间段（旧页面硬编码） */
export const TIME_SLOTS = ['上午（08:00-12:00）', '下午（12:00-18:00）', '晚上（18:00-21:00）']

/** 分页：旧页面统一 PAGE_SIZE = 10 */
export const PAGE_SIZE = 10

/** 分类 → 首页服务卡片图（旧 index.html 的三元映射，改为显式映射函数） */
export function categoryImage(category) {
  const map = {
    保洁清洗: 'images/services/cleaning.jpg',
    家电维修: 'images/services/appliance.jpg',
  }
  return map[category] || 'images/services/default.jpg'
}

/**
 * 服务分类可视化元信息：图标名 + 色调。
 * 服务项目卡片与人员技能标签共用同一套映射，保证两个界面视觉一致。
 */
export const CATEGORY_VISUALS = {
  保洁清洗: { icon: 'Brush', tone: 'blue' },
  开荒保洁: { icon: 'House', tone: 'teal' },
  家电维修: { icon: 'Tools', tone: 'amber' },
  母婴护理: { icon: 'FirstAidKit', tone: 'rose' },
  老人陪护: { icon: 'User', tone: 'violet' },
  烹饪保姆: { icon: 'Food', tone: 'orange' },
  搬家搬运: { icon: 'Van', tone: 'cyan' },
  其他: { icon: 'Box', tone: 'slate' },
}

/** 分类 / 技能文本 → 可视化元信息，支持技能多词文本按关键词兜底匹配 */
export function categoryVisual(category) {
  const key = String(category || '').trim()
  if (!key) return CATEGORY_VISUALS.其他
  if (CATEGORY_VISUALS[key]) return CATEGORY_VISUALS[key]

  const rules = [
    { keywords: ['开荒'], visual: CATEGORY_VISUALS.开荒保洁 },
    { keywords: ['保洁', '清洗', '玻璃'], visual: CATEGORY_VISUALS.保洁清洗 },
    { keywords: ['家电', '维修', '空调', '洗衣机'], visual: CATEGORY_VISUALS.家电维修 },
    { keywords: ['母婴', '月嫂', '育婴', '育儿'], visual: CATEGORY_VISUALS.母婴护理 },
    { keywords: ['老人', '养老', '陪护', '护理'], visual: CATEGORY_VISUALS.老人陪护 },
    { keywords: ['烹饪', '保姆', '餐', '厨'], visual: CATEGORY_VISUALS.烹饪保姆 },
    { keywords: ['搬家', '搬运', '运输'], visual: CATEGORY_VISUALS.搬家搬运 },
  ]
  const hit = rules.find((rule) => rule.keywords.some((word) => key.includes(word)))
  return hit ? hit.visual : CATEGORY_VISUALS.其他
}

/** 服务人员技能文本拆分：兼容英文逗号、中文逗号、顿号等分隔 */
export function splitSkills(serviceType) {
  const text = String(serviceType || '').trim()
  if (!text) return []
  return text
    .split(/[,，、/|]+/)
    .map((item) => item.trim())
    .filter(Boolean)
}
