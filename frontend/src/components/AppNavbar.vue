<script setup>
import { onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'

/** 顶部导航：对应旧版 fragments/common.html 的 navbar */
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()

const unread = computed(() => notifications.unreadCount)

const userMenu = [
  { path: '/orders', label: '订单管理' },
  { path: '/appointments', label: '预约管理' },
  { path: '/notifications', label: '通知中心' },
]

async function handleLogout() {
  await auth.logout()
  ElMessage.success('您已安全退出登录')
  router.push({ name: 'login', query: { logout: '1' } })
}

function handleCommand(path) {
  if (path === 'logout') {
    handleLogout()
    return
  }
  router.push(path)
}

onMounted(() => {
  if (auth.isLoggedIn && !auth.isAdmin) {
    notifications.refreshUnread()
  }
})
</script>

<template>
  <header class="navbar">
    <div class="navbar__inner">
      <RouterLink to="/" class="brand">
        <span class="brand__mark">家</span>
        <span class="brand__text">家政上门服务平台</span>
      </RouterLink>

      <nav class="navbar__links">
        <RouterLink to="/">首页</RouterLink>
        <template v-if="auth.isLoggedIn && !auth.isAdmin">
          <RouterLink to="/dashboard">我的</RouterLink>
          <RouterLink to="/orders">我的订单</RouterLink>
          <RouterLink to="/items">服务项目</RouterLink>
          <RouterLink to="/staffs">服务人员</RouterLink>
          <RouterLink to="/my-application">我的申请</RouterLink>
        </template>
        <RouterLink v-if="auth.isAdmin" to="/admin">管理后台</RouterLink>
      </nav>

      <div class="navbar__actions">
        <template v-if="!auth.isLoggedIn">
          <el-button text @click="router.push('/login')">登录</el-button>
          <el-button type="primary" @click="router.push('/register')">注册</el-button>
        </template>

        <template v-else-if="auth.isAdmin">
          <el-tag type="warning" effect="plain">管理员</el-tag>
          <el-button text @click="handleLogout">退出登录</el-button>
        </template>

        <el-dropdown v-else trigger="click" @command="handleCommand">
          <span class="user-chip">
            <el-badge :value="unread" :hidden="unread === 0" :max="99">
              <span class="user-chip__avatar">{{ auth.avatarLetter }}</span>
            </el-badge>
            <span class="user-chip__name">{{ auth.displayName }}</span>
            <el-tag v-if="auth.role === 'STAFF'" size="small" type="success" effect="light">认证服务人员</el-tag>
            <span class="user-chip__caret">▾</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-for="item in userMenu" :key="item.path" :command="item.path">
                {{ item.label }}<span v-if="item.path === '/notifications' && unread > 0">（{{ unread }}）</span>
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
  </header>
</template>

<style scoped>
.navbar {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid #e5e7eb;
}

.navbar__inner {
  max-width: 1240px;
  margin: 0 auto;
  padding: 12px clamp(16px, 4vw, 32px);
  display: flex;
  align-items: center;
  gap: 24px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--hs-text);
  font-weight: 600;
}

.brand__mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #3b82f6, #22c55e);
  color: #fff;
}

.navbar__links {
  display: flex;
  gap: 18px;
  flex: 1;
  font-size: 14px;
}

.navbar__links a {
  color: var(--hs-text-muted);
  padding: 4px 2px;
  border-bottom: 2px solid transparent;
}

.navbar__links a.router-link-active {
  color: var(--hs-primary);
  border-bottom-color: var(--hs-primary);
}

.navbar__actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 10px;
  border-radius: 999px;
  background: #f3f4f6;
}

.user-chip__avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: #dbeafe;
  color: #1d4ed8;
  font-weight: 600;
}

.user-chip__name {
  font-size: 14px;
  color: var(--hs-text);
}

.user-chip__caret {
  color: var(--hs-text-muted);
  font-size: 12px;
}

@media (max-width: 900px) {
  .navbar__links {
    display: none;
  }
}
</style>
