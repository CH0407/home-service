<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Calendar,
  Clock,
  CircleCheck,
  Service,
  Star,
  Wallet,
  List,
  Plus,
  Location,
  ChatDotRound,
  Box,
  Medal,
  Document,
  ArrowRight,
} from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  listOrders,
  confirmOrder,
  rejectOrder,
  cancelOrder,
  getCancelQuote,
  completeOrder,
  createPayment,
} from '@/api/orders'
import { listAppointments } from '@/api/appointments'
import { listAddresses } from '@/api/addresses'
import { listItems, getMyScore } from '@/api/catalog'
import { listMyIncomes } from '@/api/income'
import { ORDER_STATUS, APPOINTMENT_STATUS, SCORE_LEVEL } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 工作台：按角色呈现客户 / 服务人员各自的待办、日程与快捷入口 */
const router = useRouter()
const auth = useAuthStore()
const isStaff = computed(() => auth.role === 'STAFF')

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

/** 并发请求单独降级，任一接口失败不影响其它区块展示 */
function safe(promise) {
  return promise.catch(() => null)
}

function recordsOf(page) {
  if (Array.isArray(page)) return page
  return page?.records ?? page?.list ?? []
}

function totalOf(page) {
  if (Array.isArray(page)) return page.length
  return Number(page?.total ?? recordsOf(page).length)
}

function formatRange(start, end) {
  if (!start) return '时间待定'
  const startText = formatDateTime(start)
  if (!end) return startText
  const endDate = new Date(String(end).replace(' ', 'T'))
  if (Number.isNaN(endDate.getTime())) return startText
  const endTime = endDate.toLocaleTimeString('zh-CN', { hour12: false, hour: '2-digit', minute: '2-digit' })
  return `${startText} - ${endTime}`
}

function timeOf(value) {
  if (!value) return '--:--'
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return '--:--'
  return date.toLocaleTimeString('zh-CN', { hour12: false, hour: '2-digit', minute: '2-digit' })
}

function isSameDay(value, target = new Date()) {
  if (!value) return false
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return false
  return (
    date.getFullYear() === target.getFullYear() &&
    date.getMonth() === target.getMonth() &&
    date.getDate() === target.getDate()
  )
}

function currentMonthKey() {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`
}

function durationText(order) {
  if (!order?.serviceStartAt || !order?.serviceEndAt) return ''
  const start = new Date(String(order.serviceStartAt).replace(' ', 'T')).getTime()
  const end = new Date(String(order.serviceEndAt).replace(' ', 'T')).getTime()
  if (Number.isNaN(start) || Number.isNaN(end) || end <= start) return ''
  const minutes = Math.round((end - start) / 60000)
  if (minutes >= 60) {
    const hours = minutes / 60
    return `${Number.isInteger(hours) ? hours : hours.toFixed(1)} 小时`
  }
  return `${minutes} 分钟`
}

/* ---------------- 客户工作台 ---------------- */
const customerLoading = ref(false)
const customer = reactive({
  counts: { pending: 0, confirmed: 0, inService: 0, completed: 0 },
  ongoing: [],
  appointments: [],
  addresses: [],
  items: [],
})

const customerBanner = computed(() => {
  const parts = []
  if (customer.counts.confirmed > 0) parts.push(`${customer.counts.confirmed} 个已确认订单待支付或待服务`)
  if (customer.counts.pending > 0) parts.push(`${customer.counts.pending} 个订单等待接单确认`)
  if (customer.counts.inService > 0) parts.push(`${customer.counts.inService} 个服务正在进行中`)
  return parts.join('，')
})

const customerDesc = computed(
  () => customerBanner.value || '这是您今天的服务安排与待办事项',
)

async function loadCustomer() {
  customerLoading.value = true
  try {
    const [pendingPage, confirmedPage, inServicePage, completedPage, apptPage, addresses, itemPage] =
      await Promise.all([
        safe(listOrders({ side: 'customer', status: 'PENDING_CONFIRM', page: 1, pageSize: 5 })),
        safe(listOrders({ side: 'customer', status: 'CONFIRMED', page: 1, pageSize: 5 })),
        safe(listOrders({ side: 'customer', status: 'IN_SERVICE', page: 1, pageSize: 5 })),
        safe(listOrders({ side: 'customer', status: 'COMPLETED', page: 1, pageSize: 1 })),
        safe(listAppointments({ page: 1, pageSize: 2 })),
        safe(listAddresses()),
        safe(listItems({ page: 1, pageSize: 3, sort: 'comprehensive' })),
      ])
    customer.counts = {
      pending: totalOf(pendingPage),
      confirmed: totalOf(confirmedPage),
      inService: totalOf(inServicePage),
      completed: totalOf(completedPage),
    }
    customer.ongoing = [
      ...recordsOf(inServicePage),
      ...recordsOf(confirmedPage),
      ...recordsOf(pendingPage),
    ].slice(0, 5)
    customer.appointments = recordsOf(apptPage).slice(0, 2)
    customer.addresses = (Array.isArray(addresses) ? addresses : recordsOf(addresses)).slice(0, 2)
    customer.items = recordsOf(itemPage).slice(0, 3)
  } finally {
    customerLoading.value = false
  }
}

/* 客户：支付 / 改约 / 取消 / 确认完成 */
const payVisible = ref(false)
const payTarget = ref(null)
const payChannel = ref('MOCK')
const paying = ref(false)

function openPay(row) {
  payTarget.value = row
  payChannel.value = 'MOCK'
  payVisible.value = true
}

async function submitPay() {
  if (!payTarget.value) return
  paying.value = true
  try {
    const payment = await createPayment(payTarget.value.id, payChannel.value)
    ElMessage.success(payment?.status === 'SUCCESS' ? '支付成功' : '支付已创建，请等待渠道结果')
    payVisible.value = false
    loadAll()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    paying.value = false
  }
}

function reschedule(row) {
  router.push(`/orders/${row.id}/edit`)
}

async function cancel(row) {
  let quote = null
  try {
    quote = await getCancelQuote(row.id)
  } catch {
    return
  }
  if (quote && !quote.cancellable) {
    ElMessage.warning(quote.rule)
    return
  }
  const message = quote?.rule
    ? `${quote.rule}。确认取消订单 ${row.orderNo}？`
    : `确认取消订单 ${row.orderNo}？`
  try {
    await ElMessageBox.confirm(message, '取消订单', {
      type: 'warning',
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想',
    })
  } catch {
    return
  }
  await cancelOrder(row.id, { reason: '客户取消' })
  ElMessage.success(
    quote?.refundableFen > 0
      ? `订单已取消，测试退款 ${fenToYuan(quote.refundableFen)} 元已记录`
      : '订单已取消',
  )
  loadAll()
}

async function completeByCustomer(row) {
  try {
    await ElMessageBox.confirm('确认本次服务已完成？', '确认完成', { type: 'info' })
  } catch {
    return
  }
  await completeOrder(row.id)
  ElMessage.success('订单已完成，欢迎评价')
  loadAll()
}

function orderIconClass(status) {
  if (status === 'IN_SERVICE') return 'ico-teal'
  if (status === 'CONFIRMED') return 'ico-blue'
  return 'ico-amber'
}

function recommendedTone(index) {
  return ['ico-blue', 'ico-teal', 'ico-violet'][index % 3]
}

function goItemDetail(item) {
  if (!item?.id) return
  router.push({ name: 'item-detail', params: { id: item.id } })
}

/* ---------------- 服务人员工作台 ---------------- */
const staffLoading = ref(false)
const staff = reactive({
  today: [],
  pendingOrders: [],
  pendingTotal: 0,
  income: {
    monthNetFen: 0,
    pendingFen: 0,
    settledFen: 0,
    pendingCount: 0,
    settledCount: 0,
    monthCount: 0,
  },
  incomeLabel: '本月收入',
  score: null,
})

const staffDesc = computed(() => {
  const count = staff.today.length
  if (count === 0 && staff.pendingTotal === 0) return '今天暂无服务日程，也没有新的待接单'
  if (staff.pendingTotal > 0) return `今天有 ${count} 个服务日程，${staff.pendingTotal} 个新订单等待接单`
  return `今天有 ${count} 个服务日程`
})

const firstScheduleText = computed(() => {
  const first = staff.today.find((order) => order.serviceStartAt)
  return first ? `首单 ${timeOf(first.serviceStartAt)} 开始` : '今日暂无安排'
})

const scorePercent = computed(() => {
  const value = Number(staff.score?.score ?? 0)
  return Math.max(0, Math.min(100, Math.round(value)))
})

const scoreLevelText = computed(() => {
  if (!staff.score) return ''
  return staff.score.levelLabel || SCORE_LEVEL[staff.score.level]?.text || '新手'
})

const incomeProgress = computed(() => {
  const total = staff.income.pendingFen + staff.income.settledFen
  if (!total) return 0
  return Math.round((staff.income.settledFen / total) * 100)
})

async function loadStaff() {
  staffLoading.value = true
  try {
    const [confirmedPage, inServicePage, pendingPage, incomePage, score] = await Promise.all([
      safe(listOrders({ side: 'staff', status: 'CONFIRMED', page: 1, pageSize: 50 })),
      safe(listOrders({ side: 'staff', status: 'IN_SERVICE', page: 1, pageSize: 50 })),
      safe(listOrders({ side: 'staff', status: 'PENDING_CONFIRM', page: 1, pageSize: 5 })),
      safe(listMyIncomes({ page: 1, pageSize: 50 })),
      safe(getMyScore()),
    ])

    const merged = new Map()
    recordsOf(inServicePage).forEach((order) => {
      if (order.status === 'IN_SERVICE' || isSameDay(order.serviceStartAt)) merged.set(order.id, order)
    })
    recordsOf(confirmedPage).forEach((order) => {
      if (isSameDay(order.serviceStartAt)) merged.set(order.id, order)
    })
    staff.today = [...merged.values()].sort((a, b) => {
      if (a.status === 'IN_SERVICE' && b.status !== 'IN_SERVICE') return -1
      if (b.status === 'IN_SERVICE' && a.status !== 'IN_SERVICE') return 1
      return new Date(a.serviceStartAt || 0).getTime() - new Date(b.serviceStartAt || 0).getTime()
    })

    staff.pendingOrders = recordsOf(pendingPage)
    staff.pendingTotal = totalOf(pendingPage)

    const allIncomes = recordsOf(incomePage)
    const monthKey = currentMonthKey()
    const monthRecords = allIncomes.filter((row) => String(row.settleDate || '').startsWith(monthKey))
    const scope = monthRecords.length > 0 ? monthRecords : allIncomes
    staff.incomeLabel = monthRecords.length > 0 ? '本月收入' : '近期收入'
    const pendingRecords = scope.filter((row) => row.status === 'PENDING')
    const settledRecords = scope.filter((row) => row.status === 'SETTLED')
    staff.income = {
      monthNetFen: scope.reduce((sum, row) => sum + Number(row.netAmountFen || 0), 0),
      pendingFen: pendingRecords.reduce((sum, row) => sum + Number(row.netAmountFen || 0), 0),
      settledFen: settledRecords.reduce((sum, row) => sum + Number(row.netAmountFen || 0), 0),
      pendingCount: pendingRecords.length,
      settledCount: settledRecords.length,
      monthCount: scope.length,
    }

    staff.score = score || null
  } finally {
    staffLoading.value = false
  }
}

/* 服务人员：确认接单 / 拒单 / 完成 / 去开始服务 */
async function acceptOrder(row) {
  await confirmOrder(row.id)
  ElMessage.success('已确认接单')
  loadAll()
}

async function rejectStaffOrder(row) {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt('请填写拒单理由', '拒绝订单', {
      inputPattern: /\S+/,
      inputErrorMessage: '理由不能为空',
    })
    reason = result.value
  } catch {
    return
  }
  await rejectOrder(row.id, reason)
  ElMessage.success('已拒绝该订单')
  loadAll()
}

async function completeByStaff(row) {
  try {
    await ElMessageBox.confirm('确认本次服务已完成？完成后收入进入 7 天售后冻结期', '确认完成', {
      type: 'info',
    })
  } catch {
    return
  }
  await completeOrder(row.id)
  ElMessage.success('订单已完成')
  loadAll()
}

function goStartService() {
  // 开始服务需上传现场照片，统一在订单管理页完成
  router.push({ path: '/orders', query: { status: 'CONFIRMED' } })
}

const loading = computed(() => (isStaff.value ? staffLoading.value : customerLoading.value))

function loadAll() {
  return isStaff.value ? loadStaff() : loadCustomer()
}

onMounted(loadAll)
</script>

<template>
  <div v-loading="loading">
    <PageHeader
      :eyebrow="isStaff ? '服务人员工作台' : '客户工作台'"
      :title="`${greeting}，${auth.displayName}`"
      :description="isStaff ? staffDesc : customerDesc"
    >
      <template #actions>
        <template v-if="isStaff">
          <el-button @click="router.push('/my-schedule')">
            <el-icon><Calendar /></el-icon>管理排班
          </el-button>
          <el-button @click="router.push('/my-items')">
            <el-icon><Box /></el-icon>我的服务项目
          </el-button>
        </template>
        <template v-else>
          <el-button @click="router.push('/appointments/new')">
            <el-icon><Calendar /></el-icon>预约登记
          </el-button>
          <el-button type="primary" @click="router.push('/orders/new')">
            <el-icon><Plus /></el-icon>新建订单
          </el-button>
        </template>
      </template>
    </PageHeader>

    <!-- ===================== 客户工作台 ===================== -->
    <template v-if="!isStaff">
      <div v-if="customerBanner" class="banner">
        <el-tag type="warning" effect="light">待处理</el-tag>
        <span class="banner__text">{{ customerBanner }}，请及时处理。</span>
        <el-button
          v-if="customer.counts.confirmed > 0"
          size="small"
          class="banner__btn"
          @click="router.push({ path: '/orders', query: { status: 'CONFIRMED' } })"
        >
          去支付
        </el-button>
      </div>

      <div class="stats">
        <StatCard
          label="待确认订单"
          :value="customer.counts.pending"
          unit="单"
          tone="amber"
          :icon="Clock"
          hint="等待服务人员接单"
        />
        <StatCard
          label="待服务"
          :value="customer.counts.confirmed"
          unit="单"
          tone="blue"
          :icon="Calendar"
          hint="已确认，等待上门服务"
        />
        <StatCard
          label="服务中"
          :value="customer.counts.inService"
          unit="单"
          tone="teal"
          :icon="Service"
          hint="服务完成后请确认"
        />
        <StatCard
          label="待评价"
          :value="customer.counts.completed"
          unit="单"
          tone="green"
          :icon="Star"
          hint="已完成订单可评价"
        />
      </div>

      <div class="two-col">
        <div class="grid">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">进行中的订单</span>
                <el-button text type="primary" size="small" @click="router.push('/orders')">
                  全部订单<el-icon class="el-icon--right"><ArrowRight /></el-icon>
                </el-button>
              </div>
            </template>
            <el-empty
              v-if="customer.ongoing.length === 0"
              description="暂无进行中的订单"
              :image-size="60"
            />
            <div v-else class="list">
              <div v-for="order in customer.ongoing" :key="order.id" class="list-row">
                <div class="row-ico" :class="orderIconClass(order.status)">
                  <el-icon v-if="order.status === 'IN_SERVICE'"><Service /></el-icon>
                  <el-icon v-else-if="order.status === 'CONFIRMED'"><Calendar /></el-icon>
                  <el-icon v-else><Clock /></el-icon>
                </div>
                <div class="row-main">
                  <div class="row-title">
                    {{ order.itemNameSnapshot }}
                    <StatusTag :dict="ORDER_STATUS" :code="order.status" />
                  </div>
                  <div class="row-sub">
                    <span>{{ formatRange(order.serviceStartAt, order.serviceEndAt) }}</span>
                    <span v-if="order.addressText">{{ order.addressText }}</span>
                    <span>{{ order.staffName ? `服务人员：${order.staffName}` : '等待派单' }}</span>
                  </div>
                </div>
                <div class="row-actions">
                  <template v-if="order.status === 'CONFIRMED'">
                    <el-button v-if="!order.paid" size="small" type="primary" @click="openPay(order)">去支付</el-button>
                    <el-tag v-else type="success" effect="plain" size="small">已支付</el-tag>
                    <el-button size="small" @click="reschedule(order)">改约</el-button>
                  </template>
                  <template v-else-if="order.status === 'PENDING_CONFIRM'">
                    <el-button size="small" @click="reschedule(order)">改约</el-button>
                    <el-button size="small" type="danger" plain @click="cancel(order)">取消</el-button>
                  </template>
                  <template v-else-if="order.status === 'COMPLETION_PENDING'">
                    <el-button size="small" type="success" @click="completeByCustomer(order)">
                      确认完成
                    </el-button>
                  </template>
                </div>
              </div>
            </div>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">为你推荐</span>
                <el-button text type="primary" size="small" @click="router.push('/items')">
                  查看更多<el-icon class="el-icon--right"><ArrowRight /></el-icon>
                </el-button>
              </div>
            </template>
            <el-empty v-if="customer.items.length === 0" description="暂无推荐项目" :image-size="60" />
            <div v-else class="rec-grid">
              <div
                v-for="(item, index) in customer.items"
                :key="item.id"
                class="rec"
                role="link"
                tabindex="0"
                :aria-label="`查看 ${item.name} 详情`"
                @click="goItemDetail(item)"
                @keyup.enter="goItemDetail(item)"
              >
                <div class="rec__thumb" :class="recommendedTone(index)">
                  <img v-if="item.coverUrl" :src="item.coverUrl" :alt="item.name" />
                  <el-icon v-else :size="24"><Document /></el-icon>
                </div>
                <p class="rec__name">{{ item.name }}</p>
                <p class="rec__desc">{{ item.summary || item.category || '专业上门服务' }}</p>
                <div class="rec__foot">
                  <span class="rec__price">{{ fenToYuan(item.priceFen) }}<small>/{{ item.unit }}</small></span>
                  <el-button
                    size="small"
                    type="primary"
                    @click.stop="router.push({ path: '/orders/new', query: { itemId: item.id } })"
                  >
                    预约
                  </el-button>
                </div>
              </div>
            </div>
          </el-card>
        </div>

        <div class="grid">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">我的预约</span>
                <el-button size="small" @click="router.push('/appointments/new')">预约登记</el-button>
              </div>
            </template>
            <el-empty
              v-if="customer.appointments.length === 0"
              description="暂无预约记录"
              :image-size="50"
            />
            <div v-else class="list">
              <div v-for="appt in customer.appointments" :key="appt.id" class="list-row">
                <div class="row-ico ico-blue"><el-icon><Calendar /></el-icon></div>
                <div class="row-main">
                  <div class="row-title">
                    {{ appt.itemName || '意向预约' }}
                    <StatusTag :dict="APPOINTMENT_STATUS" :code="appt.status" />
                  </div>
                  <div class="row-sub">
                    <span>{{ appt.serviceDate }} {{ appt.timeSlot }}</span>
                  </div>
                </div>
                <div class="row-actions">
                  <el-button size="small" type="primary" plain @click="router.push('/appointments')">
                    {{ ['PENDING_CONFIRM', 'CONFIRMED'].includes(appt.status) ? '转订单' : '查看' }}
                  </el-button>
                </div>
              </div>
            </div>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">常用地址</span>
                <el-button text type="primary" size="small" @click="router.push('/addresses')">
                  管理地址簿
                </el-button>
              </div>
            </template>
            <el-empty
              v-if="customer.addresses.length === 0"
              description="还没有保存常用地址"
              :image-size="50"
            />
            <div v-else class="addr-list">
              <div v-for="addr in customer.addresses" :key="addr.id" class="addr">
                <el-icon class="addr__ico"><Location /></el-icon>
                <div class="addr__main">
                  <div class="addr__title">
                    {{ addr.remark || addr.contactName }}
                    <el-tag v-if="addr.isDefault" size="small" effect="light">默认</el-tag>
                  </div>
                  <div class="addr__sub">{{ addr.region }} {{ addr.detail }}</div>
                </div>
              </div>
            </div>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">快捷服务</span>
              </div>
            </template>
            <div class="quick-grid">
              <RouterLink to="/orders/new" class="quick">
                <el-icon><Plus /></el-icon>新建订单
              </RouterLink>
              <RouterLink to="/appointments/new" class="quick">
                <el-icon><Calendar /></el-icon>预约登记
              </RouterLink>
              <RouterLink to="/addresses" class="quick">
                <el-icon><Location /></el-icon>地址簿
              </RouterLink>
              <RouterLink to="/my-complaints" class="quick">
                <el-icon><ChatDotRound /></el-icon>我的投诉
              </RouterLink>
            </div>
          </el-card>
        </div>
      </div>
    </template>

    <!-- ===================== 服务人员工作台 ===================== -->
    <template v-else>
      <div class="stats">
        <StatCard
          label="今日待服务"
          :value="staff.today.length"
          unit="单"
          tone="blue"
          :icon="Calendar"
          :hint="firstScheduleText"
        />
        <StatCard
          label="待接单"
          :value="staff.pendingTotal"
          unit="单"
          tone="amber"
          :icon="List"
          hint="请及时确认或拒绝"
        />
        <StatCard
          :label="staff.incomeLabel"
          :value="fenToYuan(staff.income.monthNetFen)"
          tone="teal"
          :icon="Wallet"
        >
          <template #foot>
            待出款 <b>{{ fenToYuan(staff.income.pendingFen) }}</b> · {{ staff.income.pendingCount }} 笔
          </template>
        </StatCard>
        <StatCard
          label="服务评分"
          :value="staff.score ? Number(staff.score.score) : '--'"
          :unit="staff.score ? '分' : ''"
          tone="green"
          :icon="Star"
          :hint="staff.score ? `信用等级：${scoreLevelText}` : '暂无评分数据'"
        />
      </div>

      <div class="two-col">
        <div class="grid">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">今日服务日程</span>
                <el-button text type="primary" size="small" @click="router.push('/orders')">
                  全部订单<el-icon class="el-icon--right"><ArrowRight /></el-icon>
                </el-button>
              </div>
            </template>
            <el-empty
              v-if="staff.today.length === 0"
              description="今天暂无服务日程"
              :image-size="60"
            />
            <div v-else class="schedule">
              <div v-for="order in staff.today" :key="order.id" class="schedule__row">
                <div class="schedule__time">
                  <div class="schedule__range">{{ timeOf(order.serviceStartAt) }}</div>
                  <div class="schedule__dur">{{ durationText(order) || formatDateTime(order.serviceStartAt) }}</div>
                </div>
                <div class="schedule__main">
                  <div class="row-title">
                    {{ order.itemNameSnapshot }}
                    <StatusTag :dict="ORDER_STATUS" :code="order.status" />
                  </div>
                  <div class="row-sub">
                    <span>{{ order.contactName }}</span>
                    <span v-if="order.contactPhone">{{ order.contactPhone }}</span>
                    <span v-if="order.addressText">{{ order.addressText }}</span>
                  </div>
                  <div class="schedule__actions">
                    <el-button
                      v-if="order.status === 'CONFIRMED' && order.paid"
                      size="small"
                      type="primary"
                      @click="goStartService"
                    >
                      开始服务（上传照片）
                    </el-button>
                    <el-button
                      v-if="order.status === 'IN_SERVICE'"
                      size="small"
                      type="success"
                      @click="completeByStaff(order)"
                    >
                      确认完成
                    </el-button>
                    <el-button size="small" @click="router.push('/orders')">查看订单</el-button>
                  </div>
                </div>
              </div>
            </div>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">
                  待接单
                  <el-tag v-if="staff.pendingTotal > 0" type="warning" size="small" effect="light">
                    {{ staff.pendingTotal }} 个新订单
                  </el-tag>
                </span>
                <el-button
                  text
                  type="primary"
                  size="small"
                  @click="router.push({ path: '/orders', query: { status: 'PENDING_CONFIRM' } })"
                >
                  查看全部
                </el-button>
              </div>
            </template>
            <el-empty
              v-if="staff.pendingOrders.length === 0"
              description="暂无待接单"
              :image-size="60"
            />
            <div v-else class="list">
              <div v-for="order in staff.pendingOrders" :key="order.id" class="list-row">
                <div class="row-ico ico-amber"><el-icon><List /></el-icon></div>
                <div class="row-main">
                  <div class="row-title">
                    {{ order.itemNameSnapshot }}
                    <StatusTag :dict="ORDER_STATUS" :code="order.status" />
                  </div>
                  <div class="row-sub">
                    <span>{{ formatRange(order.serviceStartAt, order.serviceEndAt) }}</span>
                    <span>{{ order.contactName }}</span>
                    <span v-if="order.addressText">{{ order.addressText }}</span>
                    <span>{{ fenToYuan(order.totalAmountFen) }}</span>
                  </div>
                </div>
                <div class="row-actions">
                  <el-button size="small" type="primary" @click="acceptOrder(order)">确认接单</el-button>
                  <el-button size="small" type="danger" plain @click="rejectStaffOrder(order)">拒单</el-button>
                </div>
              </div>
            </div>
          </el-card>
        </div>

        <div class="grid">
          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">{{ staff.incomeLabel }}</span>
                <el-button text type="primary" size="small" @click="router.push('/my-incomes')">
                  收入明细
                </el-button>
              </div>
            </template>
            <div class="income-hero">
              <div>
                <p class="muted small">净收入（元）</p>
                <p class="income-hero__num">{{ fenToYuan(staff.income.monthNetFen) }}</p>
              </div>
              <el-tag type="success" effect="light">7 天售后冻结</el-tag>
            </div>
            <div class="progress income-progress">
              <i :style="{ width: `${incomeProgress}%` }" />
            </div>
            <div class="kv">
              <span>待出款</span>
              <b class="c-amber">{{ fenToYuan(staff.income.pendingFen) }}</b>
            </div>
            <div class="kv">
              <span>已出款</span>
              <b>{{ fenToYuan(staff.income.settledFen) }}</b>
            </div>
            <div class="kv">
              <span>结算笔数</span>
              <b>{{ staff.income.monthCount }} 笔</b>
            </div>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">信用与评价</span>
                <el-button text type="primary" size="small" @click="router.push('/my-credit')">
                  我的信用
                </el-button>
              </div>
            </template>
            <el-empty v-if="!staff.score" description="暂无评分数据" :image-size="60" />
            <template v-else>
              <div class="rating-row">
                <div
                  class="score-ring"
                  :style="{
                    background: `conic-gradient(#0d9488 0 ${scorePercent}%, #e2e8f0 ${scorePercent}% 100%)`,
                  }"
                >
                  <span>{{ Number(staff.score.score) }}</span>
                </div>
                <div class="rating-info">
                  <div class="rating-info__title">
                    <el-icon class="star"><Star /></el-icon>
                    信用等级：{{ scoreLevelText }}
                  </div>
                  <p class="muted small">评分由已完成订单与客户评价自动计算</p>
                </div>
              </div>
              <div class="divider" />
              <p class="suggestion">
                <el-icon><CircleCheck /></el-icon>
                <span>{{ staff.score.suggestion || '保持准时与好评，有助于提升搜索排名' }}</span>
              </p>
            </template>
          </el-card>

          <el-card shadow="never" class="panel">
            <template #header>
              <div class="panel__head">
                <span class="panel__title">快捷入口</span>
              </div>
            </template>
            <div class="quick-grid">
              <RouterLink to="/my-schedule" class="quick">
                <el-icon><Calendar /></el-icon>我的排班
              </RouterLink>
              <RouterLink to="/my-items" class="quick">
                <el-icon><Box /></el-icon>服务项目
              </RouterLink>
              <RouterLink to="/my-incomes" class="quick">
                <el-icon><Wallet /></el-icon>我的收入
              </RouterLink>
              <RouterLink to="/my-credit" class="quick">
                <el-icon><Medal /></el-icon>我的信用
              </RouterLink>
            </div>
          </el-card>
        </div>
      </div>
    </template>

    <!-- 客户支付弹窗 -->
    <el-dialog v-model="payVisible" title="订单支付" width="min(420px, 92vw)">
      <el-form label-width="80px">
        <el-form-item label="订单号">
          <span>{{ payTarget?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="应付金额">
          <span>{{ fenToYuan(payTarget?.totalAmountFen) }}</span>
        </el-form-item>
        <el-form-item label="支付渠道">
          <el-tag type="warning" effect="plain">测试支付（MOCK）</el-tag>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="submitPay">确认支付</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 16px;
  border-radius: 12px;
  background: linear-gradient(90deg, #eff6ff, #f0fdfa);
  border: 1px solid #dbeafe;
  margin-bottom: 18px;
  font-size: 13px;
  color: var(--hs-text-2);
}

.banner__text {
  flex: 1;
  min-width: 0;
}

.banner__btn {
  flex: none;
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.two-col {
  display: grid;
  grid-template-columns: 1.62fr 1fr;
  gap: 16px;
  align-items: start;
}

.grid {
  display: grid;
  gap: 16px;
}

.panel :deep(.el-card__header) {
  padding: 15px 18px;
  border-bottom: 1px solid var(--hs-line-soft);
}

.panel :deep(.el-card__body) {
  padding: 16px 18px;
}

.panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.panel__title {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 700;
  font-size: 14px;
  color: var(--hs-text);
}

.rec-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.rec {
  border: 1px solid var(--hs-line);
  border-radius: 12px;
  padding: 12px;
  background: #fff;
  min-width: 0;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.rec:hover {
  transform: translateY(-2px);
  border-color: #dbeafe;
  box-shadow: var(--hs-shadow-hover);
}

.rec:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.rec__thumb {
  height: 64px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  margin-bottom: 10px;
  overflow: hidden;
}

.rec__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.rec__name {
  margin: 0;
  font-weight: 600;
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rec__desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rec__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
}

.rec__price {
  color: var(--hs-red);
  font-weight: 700;
  font-size: 15px;
  white-space: nowrap;
}

.rec__price small {
  color: var(--hs-text-muted);
  font-weight: 400;
  font-size: 11px;
}

.addr-list {
  display: flex;
  flex-direction: column;
}

.addr {
  display: flex;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px dashed var(--hs-line-soft);
  font-size: 13px;
}

.addr:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.addr:first-child {
  padding-top: 0;
}

.addr__ico {
  color: var(--hs-primary);
  margin-top: 2px;
  flex: none;
}

.addr__main {
  min-width: 0;
}

.addr__title {
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 6px;
}

.addr__sub {
  color: var(--hs-text-muted);
  font-size: 12px;
  margin-top: 2px;
}

.schedule {
  display: flex;
  flex-direction: column;
}

.schedule__row {
  display: flex;
  gap: 14px;
  padding: 14px 0;
  border-bottom: 1px dashed var(--hs-line-soft);
}

.schedule__row:first-child {
  padding-top: 2px;
}

.schedule__row:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.schedule__time {
  width: 92px;
  flex: none;
}

.schedule__range {
  font-weight: 700;
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.schedule__dur {
  font-size: 12px;
  color: var(--hs-text-muted);
  margin-top: 2px;
}

.schedule__main {
  flex: 1;
  min-width: 0;
}

.schedule__actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.income-hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.income-hero__num {
  margin: 2px 0 0;
  font-size: 28px;
  font-weight: 750;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
}

.income-progress {
  margin-bottom: 12px;
}

.c-amber {
  color: var(--hs-amber);
}

.rating-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.score-ring {
  width: 74px;
  height: 74px;
  border-radius: 50%;
  flex: none;
  display: grid;
  place-items: center;
  position: relative;
}

.score-ring::after {
  content: '';
  position: absolute;
  inset: 8px;
  border-radius: 50%;
  background: #fff;
}

.score-ring span {
  position: relative;
  z-index: 1;
  font-weight: 750;
  font-size: 20px;
  color: #0f766e;
}

.rating-info {
  min-width: 0;
}

.rating-info__title {
  display: flex;
  align-items: center;
  gap: 5px;
  font-weight: 700;
  font-size: 14px;
  margin-bottom: 4px;
}

.star {
  color: #f59e0b;
}

.suggestion {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin: 0;
  font-size: 12px;
  color: var(--hs-text-muted);
  line-height: 1.6;
}

.suggestion .el-icon {
  color: var(--hs-green);
  margin-top: 2px;
  flex: none;
}

@media (max-width: 1180px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .two-col {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .banner {
    flex-wrap: wrap;
    gap: 8px;
    padding: 12px;
  }

  .banner__btn {
    margin-left: auto;
  }

  .stats {
    gap: 10px;
    margin-bottom: 14px;
  }

  .panel :deep(.el-card__header) {
    padding: 13px 14px;
  }

  .panel :deep(.el-card__body) {
    padding: 14px;
  }

  .rec-grid {
    grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  }

  .list-row {
    flex-wrap: wrap;
    align-items: flex-start;
  }

  .row-actions {
    width: 100%;
    justify-content: flex-end;
  }

  /* 移动端：日程时间列置顶，操作按钮换行 */
  .schedule__row {
    flex-direction: column;
    gap: 6px;
  }

  .schedule__time {
    width: auto;
    display: flex;
    align-items: baseline;
    gap: 8px;
  }

  .schedule__dur {
    margin-top: 0;
  }
}

@media (max-width: 480px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
