<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  House,
  List,
  Calendar,
  User,
  Bell,
  Location,
  ChatDotRound,
  Document,
  Box,
  Wallet,
  Medal,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'

/** 移动端底部 TabBar：仅客户端 / 服务人员端使用（管理端保持桌面布局） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()

const sheetOpen = ref(false)
const isStaff = computed(() => auth.role === 'STAFF')
const unread = computed(() => notifications.unreadCount)

const tabs = computed(() => {
  if (isStaff.value) {
    return [
      { key: 'dashboard', label: '工作台', path: '/dashboard', icon: House },
      { key: 'orders', label: '订单', path: '/orders', icon: List },
      { key: 'schedule', label: '排班', path: '/my-schedule', icon: Calendar },
    ]
  }
  return [
    { key: 'dashboard', label: '工作台', path: '/dashboard', icon: House },
    { key: 'orders', label: '订单', path: '/orders', icon: List },
    { key: 'appointments', label: '预约', path: '/appointments', icon: Calendar },
  ]
})

const moreItems = computed(() => {
  const common = [
    { path: '/notifications', label: '消息通知', icon: Bell, tone: 'ico-blue', badge: unread.value },
    { path: '/addresses', label: '地址簿', icon: Location, tone: 'ico-teal' },
    { path: '/my-application', label: '入驻申请', icon: Document, tone: 'ico-violet' },
  ]
  if (isStaff.value) {
    return [
      { path: '/my-items', label: '服务项目', icon: Box, tone: 'ico-blue' },
      { path: '/my-incomes', label: '我的收入', icon: Wallet, tone: 'ico-green' },
      { path: '/my-credit', label: '我的信用', icon: Medal, tone: 'ico-amber' },
      { path: '/my-complaints', label: '我的投诉', icon: ChatDotRound, tone: 'ico-amber' },
      ...common,
    ]
  }
  return [{ path: '/my-complaints', label: '我的投诉', icon: ChatDotRound, tone: 'ico-amber' }, ...common]
})

function isTabActive(tab) {
  if (tab.path === '/dashboard') return route.path === '/dashboard'
  return route.path === tab.path || route.path.startsWith(`${tab.path}/`)
}

const isMoreActive = computed(() => moreItems.value.some((item) => route.path.startsWith(item.path)))

watch(
  () => route.fullPath,
  () => {
    sheetOpen.value = false
  },
)

async function logout() {
  sheetOpen.value = false
  await auth.logout()
  ElMessage.success('您已安全退出登录')
  router.push({ name: 'login', query: { logout: '1' } })
}
</script>

<template>
  <div class="tabbar">
    <transition name="tabbar-fade">
      <div v-if="sheetOpen" class="tabbar__mask" @click="sheetOpen = false" />
    </transition>

    <transition name="tabbar-sheet">
      <div v-if="sheetOpen" class="tabbar__sheet">
        <p class="tabbar__sheet-title">更多功能</p>
        <div class="tabbar__sheet-grid">
          <RouterLink
            v-for="item in moreItems"
            :key="item.path"
            :to="item.path"
            class="sheet-item"
            @click="sheetOpen = false"
          >
            <span class="sheet-item__ico" :class="item.tone">
              <el-icon :size="18"><component :is="item.icon" /></el-icon>
            </span>
            <span class="sheet-item__label">{{ item.label }}</span>
            <span v-if="item.badge > 0" class="sheet-item__badge">{{ item.badge > 99 ? '99+' : item.badge }}</span>
          </RouterLink>
        </div>
        <el-button class="tabbar__logout" plain type="danger" @click="logout">退出登录</el-button>
      </div>
    </transition>

    <nav class="tabbar__nav">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="tabbar__item"
        :class="{ 'is-active': isTabActive(tab) }"
        @click="router.push(tab.path)"
      >
        <el-icon :size="21"><component :is="tab.icon" /></el-icon>
        <span>{{ tab.label }}</span>
      </button>
      <button
        type="button"
        class="tabbar__item"
        :class="{ 'is-active': isMoreActive || sheetOpen }"
        @click="sheetOpen = !sheetOpen"
      >
        <el-icon :size="21"><User /></el-icon>
        <span>我的</span>
      </button>
    </nav>
  </div>
</template>

<style scoped>
.tabbar {
  display: none;
}

.tabbar__mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.35);
  z-index: 31;
}

.tabbar__sheet {
  position: fixed;
  left: 12px;
  right: 12px;
  bottom: 72px;
  z-index: 32;
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: 16px;
  padding: 14px 14px 16px;
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.18);
  max-height: 70vh;
  overflow-y: auto;
}

.tabbar__sheet-title {
  margin: 0 0 12px;
  font-size: 13px;
  font-weight: 700;
  color: var(--hs-text);
}

.tabbar__sheet-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px 8px;
}

.sheet-item {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 6px 2px;
  border-radius: 10px;
  color: var(--hs-text-2);
  font-size: 12px;
  font-weight: 600;
}

.sheet-item__ico {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: grid;
  place-items: center;
}

.sheet-item__badge {
  position: absolute;
  top: 0;
  right: 14%;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.tabbar__logout {
  margin-top: 14px;
  width: 100%;
}

.tabbar__nav {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 35;
  height: 60px;
  padding-bottom: env(safe-area-inset-bottom, 0);
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
  border-top: 1px solid var(--hs-line);
  display: flex;
  align-items: center;
  justify-content: space-around;
  padding-left: 8px;
  padding-right: 8px;
}

.tabbar__item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  height: 52px;
  border: none;
  background: transparent;
  color: #94a3b8;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}

.tabbar__item.is-active {
  color: var(--hs-primary);
}

.tabbar-fade-enter-active,
.tabbar-fade-leave-active {
  transition: opacity 0.18s ease;
}

.tabbar-fade-enter-from,
.tabbar-fade-leave-to {
  opacity: 0;
}

.tabbar-sheet-enter-active,
.tabbar-sheet-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.tabbar-sheet-enter-from,
.tabbar-sheet-leave-to {
  opacity: 0;
  transform: translateY(12px);
}

@media (max-width: 768px) {
  .tabbar {
    display: block;
  }
}
</style>
