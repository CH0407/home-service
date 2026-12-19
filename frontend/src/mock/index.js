/**
 * 前端 Mock 适配器（仅开发演示用）
 * 目的：后端 /api/v1 业务接口尚未实现时，让 SPA 的路由、布局与交互可以完整走通。
 * 开关：.env.development 中 VITE_USE_MOCK=true；接真实后端时改为 false 即可，业务代码无需改动。
 * 约定：响应结构与真实后端一致 —— { code, message, data }。
 */

const now = () => new Date().toISOString().slice(0, 19).replace('T', ' ')
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

const users = [
  { id: 1, phone: '13800000001', username: 'user', password: 'user123', nickname: '小周', role: 'USER' },
  { id: 2, phone: '13900000002', username: 'staff', password: 'staff123', nickname: '李阿姨', role: 'STAFF' },
  { id: 3, phone: '13700000003', username: 'admin', password: 'admin123', nickname: '平台管理员', role: 'ADMIN' },
]

const categories = [
  { id: 1, name: '保洁清洗', sortOrder: 1, enabled: true },
  { id: 2, name: '家电维修', sortOrder: 2, enabled: true },
  { id: 3, name: '母婴护理', sortOrder: 3, enabled: true },
]

const items = [
  { id: 1, categoryId: 1, category: '保洁清洗', name: '日常保洁 3 小时', priceFen: 19900, unit: '次', durationMinutes: 180, status: 'ON_SALE', salesCount: 42 },
  { id: 2, categoryId: 1, category: '保洁清洗', name: '开荒保洁', priceFen: 49900, unit: '次', durationMinutes: 300, status: 'ON_SALE', salesCount: 18 },
  { id: 3, categoryId: 1, category: '保洁清洗', name: '玻璃清洗', priceFen: 8900, unit: '小时', durationMinutes: 120, status: 'ON_SALE', salesCount: 25 },
  { id: 4, categoryId: 2, category: '家电维修', name: '空调深度清洗', priceFen: 25900, unit: '次', durationMinutes: 120, status: 'ON_SALE', salesCount: 31 },
  { id: 5, categoryId: 2, category: '家电维修', name: '洗衣机检修', priceFen: 12900, unit: '次', durationMinutes: 90, status: 'OFF_SHELF', salesCount: 9 },
  { id: 6, categoryId: 3, category: '母婴护理', name: '月嫂上门', priceFen: 39900, unit: '天', durationMinutes: 480, status: 'ON_SALE', salesCount: 12 },
]

const staff = [
  { id: 1, userId: 2, name: '李阿姨', gender: 'FEMALE', phone: '13900000002', serviceType: '保洁清洗', yearsOfExperience: 6, rating: 4.9, servedCount: 128, status: 'IDLE' },
  { id: 2, userId: 1, name: '王师傅', gender: 'MALE', phone: '13800000011', serviceType: '家电维修', yearsOfExperience: 9, rating: 4.7, servedCount: 96, status: 'BOOKED' },
  { id: 3, userId: 3, name: '张阿姨', gender: 'FEMALE', phone: '13800000012', serviceType: '母婴护理', yearsOfExperience: 4, rating: 4.8, servedCount: 51, status: 'IDLE' },
]

const orders = [
  { id: 1, orderNo: 'HS20261201001', userId: 1, itemId: 1, itemNameSnapshot: '日常保洁 3 小时', staffId: 1, staffName: '李阿姨', contactName: '小周', contactPhone: '13800000001', addressText: '上海市浦东新区张江路 100 号', unitPriceFen: 19900, quantity: 1, totalAmountFen: 19900, status: 'CONFIRMED', serviceStartAt: '2026-12-04 10:00:00' },
  { id: 2, orderNo: 'HS20261201002', userId: 1, itemId: 4, itemNameSnapshot: '空调深度清洗', staffId: 2, staffName: '王师傅', contactName: '小周', contactPhone: '13800000001', addressText: '上海市徐汇区漕溪路 8 号', unitPriceFen: 25900, quantity: 2, totalAmountFen: 51800, status: 'PENDING_CONFIRM', serviceStartAt: '2026-12-05 14:00:00' },
  { id: 3, orderNo: 'HS20261128003', userId: 1, itemId: 3, itemNameSnapshot: '玻璃清洗', staffId: 1, staffName: '李阿姨', contactName: '小周', contactPhone: '13800000001', addressText: '上海市静安区南京西路 200 号', unitPriceFen: 8900, quantity: 3, totalAmountFen: 26700, status: 'COMPLETED', serviceStartAt: '2026-11-29 09:00:00' },
  { id: 4, orderNo: 'HS20261126004', userId: 1, itemId: 6, itemNameSnapshot: '月嫂上门', staffId: 3, staffName: '张阿姨', contactName: '小周', contactPhone: '13800000001', addressText: '上海市闵行区莘庄路 66 号', unitPriceFen: 39900, quantity: 1, totalAmountFen: 39900, status: 'CANCELLED', serviceStartAt: '2026-11-27 08:00:00' },
]

const appointments = [
  { id: 1, itemId: 1, itemName: '日常保洁 3 小时', serviceDate: '2026-12-06', timeSlot: '上午（08:00-12:00）', status: 'PENDING_CONFIRM', customerName: '小周', customerPhone: '13800000001', address: '上海市浦东新区张江路 100 号', note: '家里有宠物' },
  { id: 2, itemId: 4, itemName: '空调深度清洗', serviceDate: '2026-12-07', timeSlot: '下午（12:00-18:00）', status: 'CONFIRMED', customerName: '陈女士', customerPhone: '13600000022', address: '上海市长宁区仙霞路 12 号', note: '' },
  { id: 3, itemId: 6, itemName: '月嫂上门', serviceDate: '2026-12-01', timeSlot: '晚上（18:00-21:00）', status: 'COMPLETED', customerName: '刘先生', customerPhone: '13500000033', address: '上海市黄浦区西藏南路 5 号', note: '' },
]

const notifications = [
  { id: 1, title: '入驻申请审核通过', content: '恭喜！你的入驻申请已通过审核，现已获得接单能力。', type: 'AUDIT', relatedType: 'APPLICATION', relatedId: 1, readFlag: false, createdAt: '2026-12-02 10:20:00' },
  { id: 2, title: '订单已确认', content: '订单 HS20261201001 已由李阿姨确认接单，请按时在家等候。', type: 'ORDER', relatedType: 'ORDER', relatedId: 1, readFlag: false, createdAt: '2026-12-02 09:05:00' },
  { id: 3, title: '改约提醒', content: '订单 HS20261128003 的上门时间已调整为 11-29 09:00。', type: 'RESCHEDULE', relatedType: 'ORDER', relatedId: 2, readFlag: true, createdAt: '2026-11-28 16:40:00' },
  { id: 4, title: '系统维护通知', content: '平台将于 12-10 凌晨 02:00-04:00 进行例行维护。', type: 'SYSTEM', relatedType: null, relatedId: null, readFlag: true, createdAt: '2026-11-27 18:00:00' },
]

const applications = [
  { id: 1, userId: 1, name: '小周', gender: 'FEMALE', phone: '13800000001', idCardMasked: '3101**********1234', serviceType: '保洁清洗', yearsOfExperience: 3, qualifications: '家政服务三级证书', intro: '从事保洁工作 3 年', status: 'PENDING', submittedAt: '2026-12-01 11:00:00', reviewedAt: null, reviewNote: '' },
  { id: 2, userId: 2, name: '李阿姨', gender: 'FEMALE', phone: '13900000002', idCardMasked: '3101**********5678', serviceType: '保洁清洗', yearsOfExperience: 6, qualifications: '家政服务二级证书', intro: '服务过 100+ 家庭', status: 'APPROVED', submittedAt: '2026-11-20 09:30:00', reviewedAt: '2026-11-21 10:00:00', reviewNote: '资质齐全' },
  { id: 3, userId: 3, name: '张阿姨', gender: 'FEMALE', phone: '13800000012', idCardMasked: '3101**********9012', serviceType: '母婴护理', yearsOfExperience: 4, qualifications: '母婴护理证书', intro: '', status: 'REJECTED', submittedAt: '2026-11-18 14:10:00', reviewedAt: '2026-11-19 09:20:00', reviewNote: '证书照片模糊，请重新提交' },
]

const auditLogs = [
  { id: 1, operatorUsername: 'admin', module: 'STAFF', action: 'AUDIT', targetType: 'STAFF_APPLICATION', targetId: 2, targetName: '李阿姨', result: 'SUCCESS', note: '审核通过', createdAt: '2026-11-21 10:00:00' },
  { id: 2, operatorUsername: 'admin', module: 'STAFF', action: 'AUDIT', targetType: 'STAFF_APPLICATION', targetId: 3, targetName: '张阿姨', result: 'SUCCESS', note: '证书照片模糊，请重新提交', createdAt: '2026-11-19 09:20:00' },
  { id: 3, operatorUsername: 'admin', module: 'ITEM', action: 'UPDATE', targetType: 'SERVICE_ITEM', targetId: 5, targetName: '洗衣机检修', result: 'SUCCESS', note: '下架', createdAt: '2026-11-17 15:30:00' },
  { id: 4, operatorUsername: 'admin', module: 'ORDER', action: 'REASSIGN', targetType: 'SERVICE_ORDER', targetId: 2, targetName: 'HS20261201002', result: 'SUCCESS', note: '改派给王师傅', createdAt: '2026-11-16 11:05:00' },
]

const tokens = new Map()

function ok(data) {
  return { code: 0, message: 'ok', data }
}

function fail(message, code = 40000) {
  return { code, message, data: null }
}

function paginate(list, params) {
  const page = Number(params.page || 1)
  const pageSize = Number(params.pageSize || 10)
  const start = (page - 1) * pageSize
  return { records: list.slice(start, start + pageSize), total: list.length, page, pageSize }
}

function keywordMatch(row, keyword, fields) {
  if (!keyword) return true
  const kw = String(keyword).toLowerCase()
  return fields.some((field) => String(row[field] ?? '').toLowerCase().includes(kw))
}

function currentUser(config) {
  const auth = config.headers?.Authorization || ''
  const token = auth.replace('Bearer ', '')
  const id = tokens.get(token)
  return users.find((u) => u.id === id) || null
}

function route(config) {
  const method = (config.method || 'get').toLowerCase()
  const url = (config.url || '').split('?')[0]
  const params = { ...(config.params || {}) }
  let body = {}
  try {
    body = config.data ? JSON.parse(config.data) : {}
  } catch {
    body = {}
  }
  return { method, url, params, body }
}

const handlers = [
  // ---------- 认证 ----------
  {
    match: (m, u) => m === 'post' && u === '/v1/auth/tokens',
    handle: ({ body }) => {
      const account = String(body.account || '').trim()
      const user = users.find((u) => u.username === account || u.phone === account)
      if (!user || user.password !== body.password) return fail('账号或密码不正确', 20001)
      const token = `mock-${user.id}-${Date.now()}`
      tokens.set(token, user.id)
      return ok({
        token,
        tokenType: 'Bearer',
        expiresIn: 7200,
        expiresAt: now(),
        userId: user.id,
        username: user.username,
        nickname: user.nickname,
        role: user.role,
      })
    },
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/auth/accounts',
    handle: ({ body }) => {
      if (users.some((u) => u.phone === body.phone)) return fail('手机号已注册', 40002)
      if (users.some((u) => u.username === body.username)) return fail('用户名已存在', 40003)
      const created = {
        id: users.length + 1,
        phone: body.phone,
        username: body.username,
        password: body.password,
        nickname: body.nickname || body.username,
        role: 'USER',
      }
      users.push(created)
      return ok({ id: created.id, username: created.username, nickname: created.nickname, role: created.role })
    },
  },
  {
    match: (m, u) => m === 'get' && u === '/v1/users/me',
    handle: ({ config }) => {
      const user = currentUser(config)
      if (!user) return fail('登录已失效', 40100)
      return ok({ id: user.id, username: user.username, nickname: user.nickname, phone: user.phone, role: user.role })
    },
  },
  { match: (m, u) => m === 'delete' && u === '/v1/auth/tokens/current', handle: () => ok(null) },

  // ---------- 分类 / 项目 ----------
  { match: (m, u) => m === 'get' && u === '/v1/service-categories', handle: () => ok(categories.filter((c) => c.enabled)) },
  {
    match: (m, u) => m === 'get' && u === '/v1/service-items',
    handle: ({ params }) => {
      let list = items.filter((item) => !params.status || item.status === params.status)
      list = list.filter((item) => !params.category || item.category === params.category)
      if (params.keyword) list = list.filter((item) => item.name.includes(params.keyword))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && /^\/v1\/service-items\/\d+$/.test(u),
    handle: ({ url }) => ok(items.find((item) => item.id === Number(url.split('/').pop())) || null),
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/admin/service-items',
    handle: ({ body }) => {
      const created = { id: items.length + 1, salesCount: 0, ...body }
      items.unshift(created)
      return ok(created)
    },
  },
  {
    match: (m, u) => m === 'put' && /^\/v1\/admin\/service-items\/\d+$/.test(u),
    handle: ({ url, body }) => {
      const id = Number(url.split('/').pop())
      const target = items.find((item) => item.id === id)
      if (target) Object.assign(target, body)
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'patch' && /^\/v1\/admin\/service-items\/\d+\/status$/.test(u),
    handle: ({ url, body }) => {
      const id = Number(url.split('/')[4])
      const target = items.find((item) => item.id === id)
      if (target) target.status = body.status
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'delete' && /^\/v1\/admin\/service-items\/\d+$/.test(u),
    handle: ({ url }) => {
      const id = Number(url.split('/').pop())
      const index = items.findIndex((item) => item.id === id)
      if (index >= 0) items.splice(index, 1)
      return ok(null)
    },
  },

  // ---------- 人员 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/staff',
    handle: ({ params }) => {
      let list = staff.filter((s) => !params.status || s.status === params.status)
      list = list.filter((s) => !params.serviceType || s.serviceType === params.serviceType)
      list = list.filter((s) => keywordMatch(s, params.keyword, ['name', 'phone', 'serviceType']))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && /^\/v1\/staff\/\d+$/.test(u),
    handle: ({ url }) => ok(staff.find((s) => s.id === Number(url.split('/').pop())) || null),
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/admin/staff',
    handle: ({ body }) => {
      const created = { id: staff.length + 1, servedCount: 0, ...body }
      staff.push(created)
      return ok(created)
    },
  },
  {
    match: (m, u) => m === 'put' && /^\/v1\/admin\/staff\/\d+$/.test(u),
    handle: ({ url, body }) => {
      const target = staff.find((s) => s.id === Number(url.split('/').pop()))
      if (target) Object.assign(target, body)
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'delete' && /^\/v1\/admin\/staff\/\d+$/.test(u),
    handle: ({ url }) => {
      const index = staff.findIndex((s) => s.id === Number(url.split('/').pop()))
      if (index >= 0) staff.splice(index, 1)
      return ok(null)
    },
  },

  // ---------- 订单 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/orders',
    handle: ({ params }) => {
      let list = orders.filter((o) => !params.status || o.status === params.status)
      list = list.filter((o) => keywordMatch(o, params.keyword, ['orderNo', 'contactName']))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && u === '/v1/admin/orders',
    handle: ({ params }) => ok(paginate(orders, params)),
  },
  {
    match: (m, u) => m === 'get' && /^\/v1\/orders\/\d+$/.test(u),
    handle: ({ url }) => ok(orders.find((o) => o.id === Number(url.split('/').pop())) || null),
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/orders',
    handle: ({ body }) => {
      const item = items.find((i) => i.id === body.itemId)
      const created = {
        id: orders.length + 1,
        orderNo: `HS${Date.now()}`,
        itemNameSnapshot: item?.name || '',
        staffName: staff.find((s) => s.id === body.staffId)?.name || '',
        unitPriceFen: item?.priceFen || 0,
        totalAmountFen: (item?.priceFen || 0) * (body.quantity || 1),
        status: 'PENDING_CONFIRM',
        ...body,
      }
      orders.unshift(created)
      return ok(created)
    },
  },
  {
    match: (m, u) => m === 'post' && /^\/v1\/orders\/\d+\/(confirmation|completion|cancellations|rejection)$/.test(u),
    handle: ({ url }) => {
      const id = Number(url.split('/')[3])
      const action = url.split('/').pop()
      const target = orders.find((o) => o.id === id)
      if (target) {
        if (action === 'confirmation') target.status = 'CONFIRMED'
        if (action === 'completion') target.status = 'COMPLETED'
        if (action === 'cancellations') target.status = 'CANCELLED'
        if (action === 'rejection') target.status = 'REJECTED'
      }
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'patch' && /^\/v1\/orders\/\d+\/service-time$/.test(u),
    handle: ({ url, body }) => {
      const target = orders.find((o) => o.id === Number(url.split('/')[3]))
      if (target) target.serviceStartAt = body.serviceStartAt
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'delete' && /^\/v1\/admin\/orders\/\d+$/.test(u),
    handle: ({ url }) => {
      const index = orders.findIndex((o) => o.id === Number(url.split('/').pop()))
      if (index >= 0) orders.splice(index, 1)
      return ok(null)
    },
  },

  // ---------- 预约 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/appointments',
    handle: ({ params }) => {
      let list = appointments.filter((a) => !params.status || a.status === params.status)
      list = list.filter((a) => !params.serviceDate || a.serviceDate === params.serviceDate)
      list = list.filter((a) => keywordMatch(a, params.keyword, ['customerName', 'customerPhone']))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && /^\/v1\/appointments\/\d+$/.test(u),
    handle: ({ url }) => {
      const id = Number(url.split('/').pop())
      const found = appointments.find((a) => a.id === id)
      return ok(found ? { ...found, itemName: items.find((i) => i.id === found.itemId)?.name || found.itemName } : null)
    },
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/appointments',
    handle: ({ body }) => {
      const created = { id: appointments.length + 1, itemName: items.find((i) => i.id === body.itemId)?.name || '', ...body }
      appointments.unshift(created)
      return ok(created)
    },
  },
  {
    match: (m, u) => m === 'put' && /^\/v1\/appointments\/\d+$/.test(u),
    handle: ({ url, body }) => {
      const target = appointments.find((a) => a.id === Number(url.split('/').pop()))
      if (target) Object.assign(target, body)
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'delete' && /^\/v1\/appointments\/\d+$/.test(u),
    handle: ({ url }) => {
      const index = appointments.findIndex((a) => a.id === Number(url.split('/').pop()))
      if (index >= 0) appointments.splice(index, 1)
      return ok(null)
    },
  },

  // ---------- 通知 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/notifications',
    handle: ({ params }) => ok(paginate(notifications, params)),
  },
  { match: (m, u) => m === 'get' && u === '/v1/notifications/unread-count', handle: () => ok({ count: notifications.filter((n) => !n.readFlag).length }) },
  {
    match: (m, u) => m === 'post' && u === '/v1/notifications/read-all',
    handle: () => {
      notifications.forEach((n) => {
        n.readFlag = true
      })
      return ok(null)
    },
  },
  {
    match: (m, u) => m === 'post' && /^\/v1\/notifications\/\d+\/read$/.test(u),
    handle: ({ url }) => {
      const id = Number(url.split('/')[3])
      const target = notifications.find((n) => n.id === id)
      if (target) {
        target.readFlag = true
      }
      return ok(null)
    },
  },

  // ---------- 入驻申请 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/staff-applications/me',
    handle: ({ config }) => {
      const user = currentUser(config)
      const mine = applications.filter((a) => a.userId === (user?.id ?? 1))
      return ok({ latest: mine[0] || null, history: mine })
    },
  },
  {
    match: (m, u) => m === 'post' && u === '/v1/staff-applications',
    handle: ({ body }) => {
      const created = { id: applications.length + 1, userId: 1, status: 'PENDING', submittedAt: now(), reviewedAt: null, reviewNote: '', ...body }
      applications.unshift(created)
      return ok(created)
    },
  },
  {
    match: (m, u) => m === 'get' && u === '/v1/admin/staff-applications',
    handle: ({ params }) => {
      let list = applications.filter((a) => !params.status || a.status === params.status)
      list = list.filter((a) => !params.serviceType || a.serviceType === params.serviceType)
      list = list.filter((a) => keywordMatch(a, params.keyword, ['name', 'phone']))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && /^\/v1\/admin\/staff-applications\/\d+$/.test(u),
    handle: ({ url }) => ok(applications.find((a) => a.id === Number(url.split('/').pop())) || null),
  },
  {
    match: (m, u) => m === 'post' && /^\/v1\/admin\/staff-applications\/\d+\/(approval|rejection)$/.test(u),
    handle: ({ url, body }) => {
      const id = Number(url.split('/')[4])
      const action = url.split('/').pop()
      const target = applications.find((a) => a.id === id)
      if (target) {
        target.status = action === 'approval' ? 'APPROVED' : 'REJECTED'
        target.reviewedAt = now()
        target.reviewNote = body.note || ''
      }
      return ok(target)
    },
  },
  {
    match: (m, u) => m === 'post' && /^\/v1\/admin\/staff-applications\/batch-(approval|rejection)$/.test(u),
    handle: ({ url, body }) => {
      const approve = url.endsWith('batch-approval')
      let success = 0
      ;(body.ids || []).forEach((id) => {
        const target = applications.find((a) => a.id === id)
        if (target && target.status === 'PENDING') {
          target.status = approve ? 'APPROVED' : 'REJECTED'
          target.reviewedAt = now()
          target.reviewNote = body.note || ''
          success += 1
        }
      })
      return ok({ success, failed: (body.ids || []).length - success })
    },
  },

  // ---------- 日志 / 统计 ----------
  {
    match: (m, u) => m === 'get' && u === '/v1/admin/audit-logs',
    handle: ({ params }) => {
      let list = auditLogs.filter((l) => !params.module || l.module === params.module)
      list = list.filter(
        (l) => !params.targetId || (String(l.targetId) === String(params.targetId) && l.targetType === params.targetType),
      )
      list = list.filter((l) => keywordMatch(l, params.keyword, ['operatorUsername', 'targetName']))
      return ok(paginate(list, params))
    },
  },
  {
    match: (m, u) => m === 'get' && u === '/v1/statistics/overview',
    handle: () => {
      const revenueFen = orders.filter((o) => o.status === 'COMPLETED').reduce((sum, o) => sum + o.totalAmountFen, 0)
      const statusDistribution = ['PENDING_CONFIRM', 'CONFIRMED', 'COMPLETED', 'CANCELLED', 'REJECTED'].map((status) => ({
        status,
        count: orders.filter((o) => o.status === status).length,
      }))
      return ok({
        orderCount: orders.length,
        completedCount: orders.filter((o) => o.status === 'COMPLETED').length,
        revenueFen,
        avgOrderFen: revenueFen ? Math.round(revenueFen / Math.max(1, orders.filter((o) => o.status === 'COMPLETED').length)) : 0,
        completeRate: Math.round((orders.filter((o) => o.status === 'COMPLETED').length / Math.max(1, orders.length)) * 100),
        statusDistribution,
        categoryDistribution: categories.map((c) => ({ category: c.name, count: items.filter((i) => i.categoryId === c.id).length })),
        monthlyRevenue: [
          { month: '2026-07', amountFen: 128000 },
          { month: '2026-08', amountFen: 156000 },
          { month: '2026-09', amountFen: 142000 },
          { month: '2026-10', amountFen: 189000 },
          { month: '2026-11', amountFen: 214000 },
          { month: '2026-12', amountFen: 96000 },
        ],
        topItems: [...items].sort((a, b) => b.salesCount - a.salesCount).slice(0, 5).map((i) => ({ name: i.name, salesCount: i.salesCount })),
      })
    },
  },
  {
    match: (m, u) => m === 'get' && u === '/v1/dashboard',
    handle: () =>
      ok({
        itemCount: items.length,
        staffCount: staff.length,
        orderCount: orders.length,
        appointmentCount: appointments.length,
        revenueFen: orders.filter((o) => o.status === 'COMPLETED').reduce((sum, o) => sum + o.totalAmountFen, 0),
        recentOrders: orders.slice(0, 3),
        recentAppointments: appointments.slice(0, 3),
        recentNotifications: notifications.slice(0, 3),
      }),
  },
]

export function createMockAdapter() {
  return async (config) => {
    await sleep(180)
    const parsed = route(config)
    const hit = handlers.find((h) => h.match(parsed.method, parsed.url))

    const body = hit
      ? hit.handle({ ...parsed, config })
      : fail(`Mock 未实现：${parsed.method.toUpperCase()} ${parsed.url}`, 40400)

    return {
      data: body,
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
      request: {},
    }
  }
}
