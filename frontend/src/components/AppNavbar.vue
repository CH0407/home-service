<script setup>
import { onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useNotificationStore } from '@/stores/notification'

/** 顶部导航：登录后只保留公开入口 + 通知 + 用户菜单，控制台导航交给侧栏 / 底部 TabBar */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const notifications = useNotificationStore()

const unread = computed(() => notifications.unreadCount)
const isAuthedUser = computed(() => auth.isLoggedIn && !auth.isAdmin)
const roleTag = computed(() => (auth.role === 'STAFF' ? '认证服务人员' : '客户'))
const adminRoleLabel = computed(() => (auth.role === 'SUPER_ADMIN' ? '超级管理员' : '管理员'))

const userMenu = [
  { command: '/dashboard', label: '工作台' },
  { command: '/notifications', label: '消息通知' },
]

async function handleLogout() {
  await auth.logout()
  ElMessage.success('您已安全退出登录')
  router.push({ name: 'login', query: { logout: '1' } })
}

function handleCommand(command) {
  if (command === 'logout') {
    handleLogout()
    return
  }
  router.push(command)
}

onMounted(() => {
  if (auth.isLoggedIn && !auth.isAdmin) {
    notifications.refreshUnread()
  }
})
</script>

<template>
  <header class="navbar" :class="{ 'navbar--authed': isAuthedUser }">
    <div class="navbar__inner">
      <RouterLink to="/" class="brand">
        <span class="brand__mark">家</span>
        <span class="brand__text">家政上门服务平台</span>
      </RouterLink>

      <nav class="navbar__links">
        <RouterLink
          v-if="auth.role !== 'STAFF'"
          to="/"
          active-class=""
          :class="{ 'is-active': route.path === '/' }"
        >
          首页
        </RouterLink>
        <RouterLink
          v-if="auth.role !== 'STAFF'"
          to="/items"
          :class="{ 'is-active': route.path.startsWith('/items') }"
        >
          服务项目
        </RouterLink>
        <RouterLink
          v-if="auth.role !== 'STAFF'"
          to="/staffs"
          :class="{ 'is-active': route.path.startsWith('/staffs') }"
        >
          服务人员
        </RouterLink>
        <RouterLink
          v-if="auth.isAdmin"
          to="/admin"
          :class="{ 'is-active': route.path.startsWith('/admin') }"
        >
          管理后台
        </RouterLink>
      </nav>

      <div class="navbar__actions">
        <template v-if="!auth.isLoggedIn">
          <el-button text @click="router.push('/login')">登录</el-button>
          <el-button type="primary" @click="router.push('/register')">注册</el-button>
        </template>

        <template v-else-if="auth.isAdmin">
          <el-tag type="warning" effect="light">{{ adminRoleLabel }}</el-tag>
          <el-button text @click="handleLogout">退出登录</el-button>
        </template>

        <template v-else>
          <button class="bell" type="button" aria-label="消息通知" @click="router.push('/notifications')">
            <el-icon :size="18"><Bell /></el-icon>
            <span v-if="unread > 0" class="bell__dot">{{ unread > 99 ? '99+' : unread }}</span>
          </button>

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-chip">
              <span class="user-chip__avatar" :class="{ 'user-chip__avatar--staff': auth.role === 'STAFF' }">
                {{ auth.avatarLetter }}
              </span>
              <span class="user-chip__name">{{ auth.displayName }}</span>
              <span class="user-chip__role" :class="auth.role === 'STAFF' ? 'is-staff' : ''">{{ roleTag }}</span>
              <span class="user-chip__caret">▾</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-for="item in userMenu" :key="item.command" :command="item.command">
                  {{ item.label }}<span v-if="item.command === '/notifications' && unread > 0">（{{ unread }}）</span>
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </div>
    </div>
  </header>
</template>

<style scoped>
.navbar {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--hs-line);
}

.navbar__inner {
  max-width: 1440px;
  margin: 0 auto;
  height: 64px;
  padding: 0 24px;
  display: flex;
  align-items: center;
  gap: 28px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--hs-text);
  font-weight: 700;
  font-size: 16px;
  letter-spacing: -0.01em;
  flex: none;
}

.brand__mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #2563eb 0%, #0d9488 100%);
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.25);
}

.navbar__links {
  display: flex;
  gap: 22px;
  font-size: 14px;
  color: var(--hs-text-2);
}

.navbar__links a {
  color: var(--hs-text-2);
  padding: 4px 0;
  border-bottom: 2px solid transparent;
  white-space: nowrap;
}

.navbar__links a:hover {
  color: var(--hs-primary);
}

.navbar__links a.is-active {
  color: var(--hs-primary);
  font-weight: 600;
  border-bottom-color: var(--hs-primary);
}

.navbar__actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}

.bell {
  position: relative;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  border: 1px solid var(--hs-line);
  background: #fff;
  color: var(--hs-text-2);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.bell:hover {
  border-color: var(--hs-primary-100);
  color: var(--hs-primary);
}

.bell__dot {
  position: absolute;
  top: -5px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 12px 4px 5px;
  border-radius: 999px;
  border: 1px solid var(--hs-line);
  background: #fff;
}

.user-chip__avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #3b82f6, #0d9488);
  color: #fff;
  font-weight: 700;
  font-size: 12px;
}

.user-chip__avatar--staff {
  background: linear-gradient(135deg, #0d9488, #22c55e);
}

.user-chip__name {
  font-size: 13px;
  color: var(--hs-text);
  font-weight: 600;
}

.user-chip__role {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
}

.user-chip__role.is-staff {
  background: var(--hs-teal-50);
  color: #0f766e;
}

.user-chip__caret {
  color: var(--hs-text-muted);
  font-size: 12px;
}

@media (max-width: 900px) {
  .navbar__inner {
    flex-wrap: wrap;
    height: auto;
    gap: 8px 12px;
    padding: 10px 16px;
  }

  .navbar__links {
    order: 3;
    flex: 0 0 100%;
    width: 100%;
    gap: 14px;
    overflow-x: auto;
    padding-bottom: 2px;
    -webkit-overflow-scrolling: touch;
  }
}

@media (max-width: 768px) {
  .navbar__inner {
    padding: 10px 14px;
    gap: 8px 10px;
  }

  .brand__text {
    font-size: 15px;
  }

  /* 登录后控制台导航交给底部 TabBar，顶栏保持精简 */
  .navbar--authed .navbar__inner {
    height: 56px;
    flex-wrap: nowrap;
    padding: 0 14px;
  }

  .navbar--authed .navbar__links {
    display: none;
  }
}

@media (max-width: 480px) {
  .brand__text {
    font-size: 14px;
  }

  .user-chip {
    padding: 3px;
    border: none;
    background: transparent;
  }

  .user-chip__name,
  .user-chip__role,
  .user-chip__caret {
    display: none;
  }

  .bell {
    width: 34px;
    height: 34px;
  }
}
</style>
