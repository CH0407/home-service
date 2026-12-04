<script setup>
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'

/** 用户端控制台侧栏：对应旧版 fragments/sidebar.html 的三组导航 */
const auth = useAuthStore()
const notifications = useNotificationStore()
const unread = computed(() => notifications.unreadCount)

const groups = computed(() => {
  const business = [
    { path: '/orders', label: '订单管理' },
    { path: '/appointments', label: '预约管理' },
  ]
  if (auth.role === 'STAFF') {
    business.unshift({ path: '/my-items', label: '我的服务项目' })
    business.push({ path: '/my-credit', label: '我的信用' })
  }
  return [
    {
      title: '概览',
      items: [{ path: '/dashboard', label: '工作台' }],
    },
    { title: '业务', items: business },
    {
      title: '账号',
      items: [
        { path: '/my-application', label: '我的入驻申请' },
        { path: '/notifications', label: '消息通知', badge: true },
      ],
    },
  ]
})

function logout() {
  auth.logout()
}
</script>

<template>
  <aside class="sidebar">
    <div v-for="group in groups" :key="group.title" class="sidebar__group">
      <p class="sidebar__title">{{ group.title }}</p>
      <RouterLink v-for="item in group.items" :key="item.path" :to="item.path" class="sidebar__link">
        <span>{{ item.label }}</span>
        <el-badge v-if="item.badge" :value="unread" :hidden="unread === 0" :max="99" />
      </RouterLink>
    </div>
    <el-button class="sidebar__logout" text type="danger" @click="logout">退出登录</el-button>
  </aside>
</template>

<style scoped>
.sidebar {
  width: 200px;
  padding: 20px 12px;
  background: #fff;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-height: calc(100vh - 61px);
}

.sidebar__title {
  margin: 0 0 6px;
  font-size: 12px;
  letter-spacing: 0.08em;
  color: var(--hs-text-muted);
  text-transform: uppercase;
}

.sidebar__link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-radius: 10px;
  color: var(--hs-text);
  font-size: 14px;
}

.sidebar__link + .sidebar__link {
  margin-top: 2px;
}

.sidebar__link:hover {
  background: #f3f4f6;
}

.sidebar__link.router-link-active {
  background: #eff6ff;
  color: #1d4ed8;
  font-weight: 600;
}

.sidebar__logout {
  margin-top: auto;
  align-self: flex-start;
}

@media (max-width: 900px) {
  .sidebar {
    width: 100%;
    min-height: auto;
    border-right: none;
    border-bottom: 1px solid #e5e7eb;
  }
}
</style>
