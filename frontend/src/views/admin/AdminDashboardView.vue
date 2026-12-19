<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Document,
  ChatDotRound,
  List,
  Wallet,
  CircleCheck,
  Refresh,
  Calendar,
  Setting,
  Memo,
  Checked,
  ArrowRight,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import { listApplications } from '@/api/applications'
import { listAdminComplaints } from '@/api/complaints'
import { listAllOrders } from '@/api/orders'
import { listAdminIncomes } from '@/api/income'
import { listAuditLogs } from '@/api/admin'
import { APPLICATION_STATUS, COMPLAINT_STATUS, COMPLAINT_TYPE, ORDER_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 运营概览：待办优先，5 项 KPI + 待办中心 + 近 7 日趋势 + 审核分布 + 快捷操作 */
const router = useRouter()
const auth = useAuthStore()
const isSuperAdmin = computed(() => auth.role === 'SUPER_ADMIN')

/** 普通管理员按已授权限点降级加载概览各区块，避免无权限接口返回 403 */
const grantedPermissions = computed(() => auth.user?.permissions ?? [])
function hasPermission(...codes) {
  if (isSuperAdmin.value) return true
  if (!codes.length) return true
  return codes.some((code) => grantedPermissions.value.includes(code))
}
const canApplications = computed(() => hasPermission('staff_application:view'))
const canComplaints = computed(() => hasPermission('complaint:view'))
const canOrders = computed(() => hasPermission('order:view_all'))
const canIncomes = computed(() => hasPermission('order:view_all'))
const canStaffManage = computed(() => hasPermission('staff:manage'))

/** 运营概览各入口跳转目标统一收口，避免多处硬编码同一路由 */
const ADMIN_TARGETS = {
  applicationsPending: { path: '/admin/applications', query: { status: 'PENDING' } },
  applications: { path: '/admin/applications' },
  complaints: { path: '/admin/complaints' },
  orders: { path: '/admin/orders' },
  incomes: { path: '/admin/incomes' },
  staffSchedules: { path: '/admin/staff-schedules' },
  platformConfigs: { path: '/admin/platform-configs' },
  logs: { path: '/admin/logs' },
}

const loading = ref(false)
const activeTab = ref('applications')

const kpi = reactive({
  pendingApplications: 0,
  pendingComplaints: 0,
  pendingOrders: 0,
  pendingIncomeFen: 0,
  pendingIncomeCount: 0,
  todayCompleted: 0,
  todayCompletedFen: 0,
})

const todo = reactive({
  applications: { records: [], total: 0 },
  complaints: { records: [], total: 0 },
  orders: { records: [], total: 0 },
})

const counts = reactive({ pending: 0, approved: 0, rejected: 0, total: 0 })
const trend = ref([])
const trendMeta = reactive({ total: 0, todayNew: 0, todayCancelled: 0 })
const recentLogs = ref([])

const maxTrend = computed(() => Math.max(1, ...trend.value.map((day) => day.count)))
const maxCount = computed(() => Math.max(1, counts.pending, counts.approved, counts.rejected))

const availableTabs = computed(() => [
  { key: 'applications', label: '入驻申请', allowed: canApplications.value },
  { key: 'complaints', label: '投诉工单', allowed: canComplaints.value },
  { key: 'orders', label: '待确认订单', allowed: canOrders.value },
].filter((tab) => tab.allowed))

function tabTotal(key) {
  if (key === 'applications') return todo.applications.total
  if (key === 'complaints') return todo.complaints.total
  return todo.orders.total
}

/** KPI 卡点击直达对应列表：无权限时目标为空，不响应 */
const kpiTargets = computed(() => ({
  applications: canApplications.value ? ADMIN_TARGETS.applicationsPending : null,
  complaints: canComplaints.value ? ADMIN_TARGETS.complaints : null,
  orders: canOrders.value ? ADMIN_TARGETS.orders : null,
  incomes: canIncomes.value ? ADMIN_TARGETS.incomes : null,
}))

function goKpi(target) {
  if (!target) return
  router.push(target)
}

const viewAllTarget = computed(() => {
  if (activeTab.value === 'complaints') return ADMIN_TARGETS.complaints
  if (activeTab.value === 'orders') return ADMIN_TARGETS.orders
  return ADMIN_TARGETS.applicationsPending
})

const quickActions = computed(() => {
  const actions = []
  if (canApplications.value) {
    actions.push(
      {
        label: '审核入驻申请',
        tone: 'ico-amber',
        icon: Document,
        target: ADMIN_TARGETS.applicationsPending,
      },
    )
  }
  if (canComplaints.value) {
    actions.push({ label: '处理投诉工单', tone: 'ico-red', icon: ChatDotRound, target: ADMIN_TARGETS.complaints })
  }
  if (canStaffManage.value) {
    actions.push({ label: '排班管理', tone: 'ico-blue', icon: Calendar, target: ADMIN_TARGETS.staffSchedules })
  }
  actions.push({ label: '平台参数', tone: 'ico-teal', icon: Setting, target: ADMIN_TARGETS.platformConfigs })
  if (canApplications.value) {
    actions.push({ label: '申请列表', tone: 'ico-violet', icon: Checked, target: ADMIN_TARGETS.applications })
  }
  if (isSuperAdmin.value) {
    actions.push({ label: '审核日志', tone: 'ico-blue', icon: Memo, target: ADMIN_TARGETS.logs })
  }
  return actions
})

/* 并发请求单独降级，任一接口失败不阻塞其它区块 */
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

function dateKey(date) {
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function dateKeyOf(value) {
  if (!value) return ''
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return ''
  return dateKey(date)
}

function isToday(value) {
  if (!value) return false
  return dateKeyOf(value) === dateKey(new Date())
}

function barHeight(count) {
  if (!count) return '3%'
  return `${Math.max(10, (count / maxTrend.value) * 100)}%`
}

function percent(count) {
  return `${Math.min(100, (count / maxCount.value) * 100)}%`
}

async function load() {
  loading.value = true
  try {
    if (availableTabs.value.length > 0 && !availableTabs.value.some((tab) => tab.key === activeTab.value)) {
      activeTab.value = availableTabs.value[0].key
    }
    const logRequest = isSuperAdmin.value
      ? safe(listAuditLogs({ page: 1, pageSize: 5 }))
      : Promise.resolve(null)
    const [aPending, aApproved, aRejected, cPending, oPending, incomesPage, completedPage, recentPage, logPage] =
      await Promise.all([
        canApplications.value ? safe(listApplications({ status: 'PENDING', page: 1, pageSize: 4 })) : Promise.resolve(null),
        canApplications.value ? safe(listApplications({ status: 'APPROVED', page: 1, pageSize: 1 })) : Promise.resolve(null),
        canApplications.value ? safe(listApplications({ status: 'REJECTED', page: 1, pageSize: 1 })) : Promise.resolve(null),
        canComplaints.value ? safe(listAdminComplaints({ status: 'PENDING', page: 1, pageSize: 4 })) : Promise.resolve(null),
        canOrders.value ? safe(listAllOrders({ status: 'PENDING_CONFIRM', page: 1, pageSize: 4 })) : Promise.resolve(null),
        canIncomes.value ? safe(listAdminIncomes({ page: 1, pageSize: 50 })) : Promise.resolve(null),
        canOrders.value ? safe(listAllOrders({ status: 'COMPLETED', page: 1, pageSize: 50 })) : Promise.resolve(null),
        canOrders.value ? safe(listAllOrders({ page: 1, pageSize: 50 })) : Promise.resolve(null),
        logRequest,
      ])

    todo.applications = { records: recordsOf(aPending), total: totalOf(aPending) }
    todo.complaints = { records: recordsOf(cPending), total: totalOf(cPending) }
    todo.orders = { records: recordsOf(oPending), total: totalOf(oPending) }

    counts.pending = totalOf(aPending)
    counts.approved = totalOf(aApproved)
    counts.rejected = totalOf(aRejected)
    counts.total = counts.pending + counts.approved + counts.rejected

    const pendingIncomes = recordsOf(incomesPage).filter((row) => row.status === 'PENDING')
    kpi.pendingApplications = todo.applications.total
    kpi.pendingComplaints = todo.complaints.total
    kpi.pendingOrders = todo.orders.total
    kpi.pendingIncomeFen = pendingIncomes.reduce((sum, row) => sum + Number(row.netAmountFen || 0), 0)
    kpi.pendingIncomeCount = pendingIncomes.length

    const todayCompletedOrders = recordsOf(completedPage).filter((order) => isToday(order.completedAt))
    kpi.todayCompleted = todayCompletedOrders.length
    kpi.todayCompletedFen = todayCompletedOrders.reduce(
      (sum, order) => sum + Number(order.totalAmountFen || 0),
      0,
    )

    const recentOrders = recordsOf(recentPage)
    const days = []
    const today = new Date()
    const labels = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
    for (let offset = 6; offset >= 0; offset -= 1) {
      const date = new Date(today.getFullYear(), today.getMonth(), today.getDate() - offset)
      const key = dateKey(date)
      days.push({
        key,
        label: labels[date.getDay()],
        count: recentOrders.filter((order) => dateKeyOf(order.createdAt) === key).length,
      })
    }
    trend.value = days
    trendMeta.total = recentOrders.length
    trendMeta.todayNew = recentOrders.filter((order) => isToday(order.createdAt)).length
    trendMeta.todayCancelled = recentOrders.filter(
      (order) => order.status === 'CANCELLED' && isToday(order.cancelledAt),
    ).length

    recentLogs.value = recordsOf(logPage)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader eyebrow="运营后台" title="运营概览" description="待办优先，一屏掌握今日运营状态">
      <template #actions>
        <el-button @click="load">
          <el-icon><Refresh /></el-icon>刷新数据
        </el-button>
      </template>
    </PageHeader>

    <div class="stats">
      <StatCard
        v-if="canApplications"
        label="待审入驻申请"
        :value="kpi.pendingApplications"
        unit="条"
        tone="amber"
        :icon="Document"
        hint="等待审核资质"
        :clickable="Boolean(kpiTargets.applications)"
        @click="goKpi(kpiTargets.applications)"
      />
      <StatCard
        v-if="canComplaints"
        label="待处理投诉"
        :value="kpi.pendingComplaints"
        unit="单"
        tone="red"
        :icon="ChatDotRound"
        hint="等待客服核实处理"
        :clickable="Boolean(kpiTargets.complaints)"
        @click="goKpi(kpiTargets.complaints)"
      />
      <StatCard
        v-if="canOrders"
        label="待确认订单"
        :value="kpi.pendingOrders"
        unit="单"
        tone="blue"
        :icon="List"
        hint="等待派单或接单"
        :clickable="Boolean(kpiTargets.orders)"
        @click="goKpi(kpiTargets.orders)"
      />
      <StatCard
        v-if="canIncomes"
        label="待出款金额"
        :value="fenToYuan(kpi.pendingIncomeFen)"
        tone="teal"
        :icon="Wallet"
        :clickable="Boolean(kpiTargets.incomes)"
        @click="goKpi(kpiTargets.incomes)"
      >
        <template #foot>
          {{ kpi.pendingIncomeCount }} 笔 · 渠道接入前均待出款
        </template>
      </StatCard>
      <StatCard
        v-if="canOrders"
        label="今日完成订单"
        :value="kpi.todayCompleted"
        unit="单"
        tone="green"
        :icon="CircleCheck"
        :clickable="Boolean(kpiTargets.orders)"
        @click="goKpi(kpiTargets.orders)"
      >
        <template #foot>
          完成金额 {{ fenToYuan(kpi.todayCompletedFen) }}
        </template>
      </StatCard>
    </div>

    <div class="two-col">
      <div class="grid">
        <el-card v-if="availableTabs.length > 0" shadow="never" class="panel">
          <template #header>
            <div class="panel__head">
              <span class="panel__title">待办中心</span>
              <el-button text type="primary" size="small" @click="router.push(viewAllTarget)">
                查看全部<el-icon class="el-icon--right"><ArrowRight /></el-icon>
              </el-button>
            </div>
          </template>

          <div class="tabs">
            <button
              v-for="tab in availableTabs"
              :key="tab.key"
              type="button"
              class="tab"
              :class="{ 'is-active': activeTab === tab.key }"
              @click="activeTab = tab.key"
            >
              {{ tab.label }}<span class="tab__n">{{ tabTotal(tab.key) }}</span>
            </button>
          </div>

          <div class="table-wrap">
            <el-table
              v-if="canApplications && activeTab === 'applications'"
              :data="todo.applications.records"
              size="small"
              empty-text="暂无待审核申请"
            >
              <el-table-column label="事项" min-width="200">
                <template #default="{ row }">
                  <div class="t-main">{{ row.name }} · {{ row.serviceType }}</div>
                  <div class="t-sub">从业 {{ row.yearsOfExperience ?? 0 }} 年 · {{ row.phone }}</div>
                </template>
              </el-table-column>
              <el-table-column label="提交时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <StatusTag :dict="APPLICATION_STATUS" :code="row.status" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" align="right">
                <template #default="{ row }">
                  <el-button
                    size="small"
                    type="primary"
                    @click="router.push(`/admin/applications/${row.id}`)"
                  >
                    审核
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <el-table
              v-else-if="canComplaints && activeTab === 'complaints'"
              :data="todo.complaints.records"
              size="small"
              empty-text="暂无待处理投诉"
            >
              <el-table-column label="事项" min-width="200">
                <template #default="{ row }">
                  <div class="t-main">{{ row.orderNo || `订单 #${row.orderId}` }}</div>
                  <div class="t-sub">
                    {{ COMPLAINT_TYPE[row.type] || row.type }} · {{ row.description }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="服务人员" width="100">
                <template #default="{ row }">{{ row.staffName || '—' }}</template>
              </el-table-column>
              <el-table-column label="提交时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <StatusTag :dict="COMPLAINT_STATUS" :code="row.status" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="90" align="right">
                <template #default>
                  <el-button size="small" type="primary" @click="router.push(ADMIN_TARGETS.complaints)">
                    处理
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <el-table
              v-else-if="canOrders && activeTab === 'orders'"
              :data="todo.orders.records"
              size="small"
              empty-text="暂无待确认订单"
            >
              <el-table-column label="事项" min-width="200">
                <template #default="{ row }">
                  <div class="t-main">{{ row.itemNameSnapshot }}</div>
                  <div class="t-sub">
                    {{ formatDateTime(row.serviceStartAt) }} · {{ row.contactName }}
                    <template v-if="row.addressText"> · {{ row.addressText }}</template>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="金额" width="110">
                <template #default="{ row }">{{ fenToYuan(row.totalAmountFen) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <StatusTag :dict="ORDER_STATUS" :code="row.status" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="100" align="right">
                <template #default>
                  <el-button size="small" type="primary" @click="router.push(ADMIN_TARGETS.orders)">
                    去审核
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-card>

        <el-card v-if="canOrders" shadow="never" class="panel">
          <template #header>
            <div class="panel__head">
              <span class="panel__title">近 7 日订单趋势</span>
              <span class="muted small">基于最近 {{ trendMeta.total }} 单</span>
            </div>
          </template>
          <div class="chart">
            <div v-for="day in trend" :key="day.key" class="bar-col">
              <span class="bar-value">{{ day.count }}</span>
              <div class="bar-wrap">
                <div class="bar" :style="{ height: barHeight(day.count) }" />
              </div>
              <span class="bar-label">{{ day.label }}</span>
            </div>
          </div>
          <div class="divider" />
          <div class="trend-meta">
            <div>
              <p class="muted small">今日新增</p>
              <p class="trend-meta__value">{{ trendMeta.todayNew }}</p>
            </div>
            <div>
              <p class="muted small">今日取消</p>
              <p class="trend-meta__value">{{ trendMeta.todayCancelled }}</p>
            </div>
            <div>
              <p class="muted small">今日完成金额</p>
              <p class="trend-meta__value trend-meta__value--brand">
                {{ fenToYuan(kpi.todayCompletedFen) }}
              </p>
            </div>
          </div>
        </el-card>
      </div>

      <div class="grid">
        <el-card v-if="quickActions.length > 0" shadow="never" class="panel">
          <template #header>
            <div class="panel__head">
              <span class="panel__title">快捷操作</span>
            </div>
          </template>
          <div class="ops-grid">
            <button
              v-for="action in quickActions"
              :key="action.label"
              type="button"
              class="op"
              @click="router.push(action.target)"
            >
              <span class="row-ico" :class="action.tone" style="width: 34px; height: 34px">
                <el-icon :size="16"><component :is="action.icon" /></el-icon>
              </span>
              {{ action.label }}
            </button>
          </div>
        </el-card>

        <el-card v-if="canApplications" shadow="never" class="panel">
          <template #header>
            <div class="panel__head">
              <span class="panel__title">审核分布</span>
              <el-button
                text
                type="primary"
                size="small"
                @click="router.push(ADMIN_TARGETS.applicationsPending)"
              >
                申请列表
              </el-button>
            </div>
          </template>
          <div class="dist-row">
            <div class="kv" style="border: none; padding-bottom: 4px">
              <span>待审核</span>
              <b class="c-amber">{{ counts.pending }}</b>
            </div>
            <div class="progress">
              <i class="fill-amber" :style="{ width: percent(counts.pending) }" />
            </div>
          </div>
          <div class="dist-row">
            <div class="kv" style="border: none; padding-bottom: 4px">
              <span>已通过</span>
              <b class="c-green">{{ counts.approved }}</b>
            </div>
            <div class="progress">
              <i class="fill-green" :style="{ width: percent(counts.approved) }" />
            </div>
          </div>
          <div class="dist-row">
            <div class="kv" style="border: none; padding-bottom: 4px">
              <span>已驳回</span>
              <b class="c-red">{{ counts.rejected }}</b>
            </div>
            <div class="progress">
              <i class="fill-red" :style="{ width: percent(counts.rejected) }" />
            </div>
          </div>
          <p class="muted small" style="margin: 12px 0 0">申请总量：{{ counts.total }} 条</p>
        </el-card>

        <el-card v-if="isSuperAdmin" shadow="never" class="panel">
          <template #header>
            <div class="panel__head">
              <span class="panel__title">最近审核动态</span>
              <el-button text type="primary" size="small" @click="router.push(ADMIN_TARGETS.logs)">
                审核日志
              </el-button>
            </div>
          </template>
          <el-empty v-if="recentLogs.length === 0" description="暂无审核记录" :image-size="50" />
          <div v-else class="list">
            <div v-for="log in recentLogs" :key="log.id" class="list-row log-row">
              <div class="row-ico ico-green" style="width: 30px; height: 30px">
                <el-icon :size="14"><CircleCheck /></el-icon>
              </div>
              <div class="row-main">
                <div class="row-title" style="font-size: 13px">
                  {{ log.action }} · {{ log.targetName || log.targetType }}
                </div>
                <div class="row-sub">{{ formatDateTime(log.createdAt) }}</div>
              </div>
            </div>
          </div>
        </el-card>
      </div>
    </div>
  </div>
</template>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.two-col {
  display: grid;
  grid-template-columns: 1.72fr 1fr;
  gap: 16px;
  align-items: start;
}

.grid {
  display: grid;
  gap: 16px;
  min-width: 0;
}

.two-col > * {
  min-width: 0;
}

.panel {
  min-width: 0;
}

.table-wrap {
  width: 100%;
  overflow-x: auto;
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
  flex-wrap: wrap;
  gap: 12px;
}

.panel__title {
  font-weight: 700;
  font-size: 14px;
  color: var(--hs-text);
}

/* 待办中心 Tabs */
.tabs {
  display: flex;
  gap: 6px;
  max-width: 100%;
  padding: 0 18px;
  border-bottom: 1px solid var(--hs-line-soft);
  overflow-x: auto;
  scrollbar-width: none;
}

.tabs::-webkit-scrollbar {
  display: none;
}

.tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 12px 4px;
  margin-right: 18px;
  font-size: 13px;
  font-weight: 600;
  color: var(--hs-text-muted);
  background: transparent;
  border: none;
  border-bottom: 2px solid transparent;
  cursor: pointer;
  white-space: nowrap;
}

.tab:last-child {
  margin-right: 0;
}

.tab.is-active {
  color: var(--hs-primary-ink);
  border-bottom-color: var(--hs-primary);
}

.tab__n {
  background: #f1f5f9;
  color: var(--hs-text-muted);
  border-radius: 999px;
  padding: 0 7px;
  font-size: 11px;
  line-height: 18px;
}

.tab.is-active .tab__n {
  background: var(--hs-primary-50);
  color: var(--hs-primary-ink);
}

.table-wrap {
  padding: 4px 8px 10px;
}

.t-main {
  font-weight: 600;
  color: var(--hs-text);
}

.t-sub {
  font-size: 12px;
  color: var(--hs-text-muted);
  margin-top: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 趋势图 */
.chart {
  display: flex;
  align-items: stretch;
  gap: 10px;
  height: 158px;
  padding: 4px 4px 0;
}

.bar-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.bar-value {
  font-size: 11px;
  color: var(--hs-text-muted);
  font-variant-numeric: tabular-nums;
}

.bar-wrap {
  flex: 1;
  width: 100%;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.bar {
  width: 100%;
  max-width: 26px;
  border-radius: 6px 6px 3px 3px;
  background: linear-gradient(180deg, #60a5fa, #2563eb);
}

.bar-label {
  font-size: 11px;
  color: var(--hs-text-muted);
}

.trend-meta {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.trend-meta__value {
  margin: 3px 0 0;
  font-weight: 700;
  font-size: 18px;
  font-variant-numeric: tabular-nums;
}

.trend-meta__value--brand {
  color: var(--hs-primary-ink);
}

/* 快捷操作 */
.ops-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.op {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: 12px;
  border: 1px solid var(--hs-line);
  background: #fff;
  font-size: 13px;
  font-weight: 600;
  color: var(--hs-text-2);
  cursor: pointer;
  text-align: left;
}

.op:hover {
  border-color: #fde68a;
  background: var(--hs-amber-50);
}

/* 审核分布 */
.dist-row + .dist-row {
  margin-top: 12px;
}

.c-amber {
  color: var(--hs-amber);
}

.c-green {
  color: var(--hs-green);
}

.c-red {
  color: var(--hs-red);
}

.fill-amber {
  background: linear-gradient(90deg, #f59e0b, #fbbf24);
}

.fill-green {
  background: linear-gradient(90deg, #16a34a, #4ade80);
}

.fill-red {
  background: linear-gradient(90deg, #dc2626, #f87171);
}

.log-row {
  padding: 9px 0;
}

@media (max-width: 1280px) {
  .stats {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1100px) {
  .two-col {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
}
</style>
