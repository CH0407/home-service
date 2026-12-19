<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  House,
  List,
  Calendar,
  Location,
  ChatDotRound,
  Bell,
  Document,
  Box,
  Wallet,
  Medal,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'
import { listOrders } from '@/api/orders'

/** 用户端控制台侧栏：按客户 / 服务人员分组展示导航，移动端收起交由底部 TabBar */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()
const pendingOrderCount = ref(0)

const unread = computed(() => notifications.unreadCount)
const isStaff = computed(() => auth.role === 'STAFF')

const groups = computed(() => {
  if (isStaff.value) {
    return [
      {
        title: '概览',
        items: [{ path: '/dashboard', label: '工作台', icon: House }],
      },
      {
        title: '接单履约',
        items: [
          { path: '/orders', to: '/orders?status=PENDING_CONFIRM', label: '订单管理', icon: List, orderBadge: true },
          { path: '/my-schedule', label: '我的排班', icon: Calendar },
          { path: '/my-items', label: '我的服务项目', icon: Box },
          { path: '/my-incomes', label: '我的收入', icon: Wallet },
          { path: '/my-credit', label: '我的信用', icon: Medal },
        ],
      },
      {
        title: '其他',
        items: [
          { path: '/appointments', label: '预约管理', icon: Calendar },
          { path: '/my-complaints', label: '我的投诉', icon: ChatDotRound },
          { path: '/addresses', label: '地址簿', icon: Location },
          { path: '/notifications', label: '消息通知', icon: Bell, notifyBadge: true },
          { path: '/my-application', label: '我的入驻申请', icon: Document },
        ],
      },
    ]
  }
  return [
    {
      title: '概览',
      items: [{ path: '/dashboard', label: '工作台', icon: House }],
    },
    {
      title: '我的服务',
      items: [
        { path: '/orders', label: '订单管理', icon: List },
        { path: '/appointments', label: '预约管理', icon: Calendar },
        { path: '/addresses', label: '地址簿', icon: Location },
        { path: '/my-complaints', label: '我的投诉', icon: ChatDotRound },
      ],
    },
    {
      title: '账户',
      items: [
        { path: '/notifications', label: '消息通知', icon: Bell, notifyBadge: true },
        { path: '/my-application', label: '我的入驻申请', icon: Document },
      ],
    },
  ]
})

function badgeOf(item) {
  if (item.notifyBadge) return unread.value
  if (item.orderBadge) return pendingOrderCount.value
  return 0
}

function isActive(item) {
  if (item.path === '/dashboard') return route.path === '/dashboard'
  return route.path === item.path || route.path.startsWith(`${item.path}/`)
}

async function logout() {
  await auth.logout()
  ElMessage.success('您已安全退出登录')
  router.push({ name: 'login', query: { logout: '1' } })
}

onMounted(async () => {
  if (!isStaff.value) return
  try {
    const page = await listOrders({ side: 'staff', status: 'PENDING_CONFIRM', page: 1, pageSize: 1 })
    pendingOrderCount.value = Number(page?.total ?? 0)
  } catch {
    pendingOrderCount.value = 0
  }
})
</script>

<template>
  <aside class="sidebar">
    <nav class="sidebar__nav">
      <template v-for="group in groups" :key="group.title">
        <p class="sidebar__label">{{ group.title }}</p>
        <RouterLink
          v-for="item in group.items"
          :key="item.path"
          :to="item.to || item.path"
          class="sidebar__item"
          :class="{ 'is-active': isActive(item) }"
        >
          <el-icon class="sidebar__icon" :size="17"><component :is="item.icon" /></el-icon>
          <span class="sidebar__text">{{ item.label }}</span>
          <span v-if="badgeOf(item) > 0" class="sidebar__badge">
            {{ badgeOf(item) > 99 ? '99+' : badgeOf(item) }}
          </span>
        </RouterLink>
      </template>
    </nav>

    <div class="sidebar__foot">
      <template v-if="isStaff">
        <strong>结算说明</strong>
        服务完成并经过 7 天售后冻结期后进入待打款；首版由管理员登记线下打款流水。
      </template>
      <template v-else>
        <strong>需要帮忙？</strong>
        服务时间 08:00 - 21:00，订单问题可在已完成订单中提交投诉。
      </template>
    </div>

    <el-button class="sidebar__logout" text type="danger" @click="logout">退出登录</el-button>
  </aside>
</template>

<style scoped>
.sidebar {
  width: 232px;
  flex: none;
  background: #fff;
  border-right: 1px solid var(--hs-line);
  padding: 18px 14px 24px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  position: sticky;
  top: 64px;
  height: calc(100vh - 64px);
  overflow-y: auto;
}

.sidebar__label {
  margin: 14px 10px 6px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.09em;
  color: #94a3b8;
  text-transform: uppercase;
}

.sidebar__label:first-child {
  margin-top: 2px;
}

.sidebar__item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  color: var(--hs-text-2);
  font-size: 14px;
  margin-bottom: 2px;
}

.sidebar__item:hover {
  background: #f8fafc;
  color: var(--hs-text);
}

.sidebar__item.is-active {
  background: var(--hs-primary-50);
  color: var(--hs-primary-ink);
  font-weight: 600;
}

.sidebar__item.is-active::before {
  content: '';
  position: absolute;
  left: -14px;
  top: 8px;
  bottom: 8px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--hs-primary);
}

.sidebar__icon {
  flex: none;
  color: #94a3b8;
}

.sidebar__item:hover .sidebar__icon {
  color: var(--hs-text-2);
}

.sidebar__item.is-active .sidebar__icon {
  color: var(--hs-primary);
}

.sidebar__text {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}

.sidebar__badge {
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.sidebar__foot {
  margin-top: auto;
  padding: 12px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid var(--hs-line-soft);
  font-size: 12px;
  color: var(--hs-text-muted);
  line-height: 1.6;
}

.sidebar__foot strong {
  display: block;
  color: var(--hs-text);
  font-size: 13px;
  margin-bottom: 2px;
}

.sidebar__logout {
  margin-top: 10px;
  align-self: flex-start;
}

@media (max-width: 900px) {
  .sidebar {
    position: static;
    height: auto;
    width: 100%;
    border-right: none;
    border-bottom: 1px solid var(--hs-line);
  }
}

@media (max-width: 768px) {
  .sidebar {
    display: none;
  }
}
</style>
