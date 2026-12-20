<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Grid,
  List,
  ChatDotRound,
  Checked,
  Document,
  DataAnalysis,
  Wallet,
  Setting,
  Box,
  User,
  Calendar,
  UserFilled,
  Lock,
  Trophy,
  Memo,
  Download,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

/** 管理端布局：顶部栏 + 分组侧栏（按角色显示超管菜单，无页脚） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(localStorage.getItem('hs.admin.nav.collapsed') === '1')

const roleLabel = computed(() => (auth.role === 'SUPER_ADMIN' ? '超级管理员' : '管理员'))

const dateText = computed(() => {
  const date = new Date()
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${weekdays[date.getDay()]}`
})

/** 菜单可见性：超管全部可见；普通管理员需持有对应权限点（任一满足即可） */
function canAccess(menu) {
  if (auth.role === 'SUPER_ADMIN') return true
  if (!menu.permissions || menu.permissions.length === 0) return true
  const granted = auth.user?.permissions ?? []
  return menu.permissions.some((code) => granted.includes(code))
}

/** 菜单分组：业务运营、财务与数据、资源管理；系统管理仅超级管理员可见 */
const groups = computed(() => {
  const list = [
    {
      title: '工作台',
      items: [{ path: '/admin', label: '运营概览', icon: Grid, exact: true }],
    },
    {
      title: '业务运营',
      items: [
        { path: '/admin/orders', label: '订单审核', icon: List, permissions: ['order:view_all'] },
        { path: '/admin/complaints', label: '投诉工单', icon: ChatDotRound, permissions: ['complaint:view'] },
        { path: '/admin/item-reviews', label: '服务项目审核', icon: Checked, permissions: ['item:status'] },
        { path: '/admin/applications', label: '入驻申请', icon: Document, permissions: ['staff_application:view'] },
      ],
    },
    {
      title: '财务与数据',
      items: [
        { path: '/admin/statistics', label: '数据统计', icon: DataAnalysis },
        { path: '/admin/data', label: '数据查看与导出', icon: Download },
        { path: '/admin/incomes', label: '结算明细', icon: Wallet, permissions: ['settlement:view'] },
        { path: '/admin/platform-configs', label: '平台参数', icon: Setting },
      ],
    },
    {
      title: '资源管理',
      items: [
        { path: '/admin/items', label: '服务项目', icon: Box, permissions: ['item:create', 'item:update', 'item:status', 'item:delete'] },
        { path: '/admin/staffs', label: '服务人员', icon: User, permissions: ['staff:manage'] },
        { path: '/admin/staff-schedules', label: '排班管理', icon: Calendar, permissions: ['staff:manage'] },
      ],
    },
  ]
  if (auth.role === 'SUPER_ADMIN') {
    list.push({
      title: '系统管理 · 仅超管',
      items: [
        { path: '/admin/users', label: '用户管理', icon: UserFilled },
        { path: '/admin/permissions', label: '权限配置', icon: Lock },
        { path: '/admin/ranking-config', label: '排名配置', icon: Trophy },
        { path: '/admin/logs', label: '审核日志', icon: Memo },
      ],
    })
  }
  return list
    .map((group) => ({ ...group, items: group.items.filter(canAccess) }))
    .filter((group) => group.items.length > 0)
})

function toggle() {
  collapsed.value = !collapsed.value
  localStorage.setItem('hs.admin.nav.collapsed', collapsed.value ? '1' : '0')
}

function isActive(menu) {
  const path = route.path
  if (menu.exact) return path === menu.path
  return path === menu.path || path.startsWith(`${menu.path}/`)
}

async function logout() {
  await auth.logout()
  ElMessage.success('您已安全退出登录')
  router.push('/login?logout=1')
}

onMounted(() => {
  if (auth.isLoggedIn && !auth.user) auth.fetchMe()
})
</script>

<template>
  <div class="admin" :class="{ 'admin--collapsed': collapsed }">
    <header class="admin__topbar">
      <button class="admin__toggle" type="button" :title="collapsed ? '展开菜单' : '收起菜单'" @click="toggle">
        ☰
      </button>
      <RouterLink to="/admin" class="admin__brand">
        <span class="admin__brand-mark">家</span>
        <span class="admin__brand-text">家政上门服务平台 · 运营后台</span>
      </RouterLink>
      <div class="admin__account">
        <span class="admin__date">{{ dateText }}</span>
        <span class="admin__avatar">{{ auth.avatarLetter }}</span>
        <span class="admin__name">{{ auth.displayName }}</span>
        <el-tag size="small" :type="auth.role === 'SUPER_ADMIN' ? 'warning' : 'primary'" effect="light">
          {{ roleLabel }}
        </el-tag>
        <el-button text size="small" @click="logout">退出登录</el-button>
      </div>
    </header>

    <div class="admin__body">
      <aside class="admin__sidebar">
        <template v-for="group in groups" :key="group.title">
          <p class="admin__label">{{ group.title }}</p>
          <RouterLink
            v-for="menu in group.items"
            :key="menu.path"
            :to="menu.path"
            class="admin__nav-link"
            :class="{ 'is-active': isActive(menu) }"
            :title="menu.label"
          >
            <el-icon class="admin__nav-icon" :size="17"><component :is="menu.icon" /></el-icon>
            <span class="admin__nav-text">{{ menu.label }}</span>
          </RouterLink>
        </template>
      </aside>
      <main class="admin__main">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.admin {
  min-height: 100vh;
  background: var(--hs-bg);
}

.admin__topbar {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 24px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--hs-line);
  position: sticky;
  top: 0;
  z-index: 20;
}

.admin__toggle {
  width: 36px;
  height: 36px;
  border: 1px solid var(--hs-line);
  background: #fff;
  border-radius: 10px;
  cursor: pointer;
  font-size: 16px;
  color: var(--hs-text-2);
  flex: none;
}

.admin__toggle:hover {
  border-color: #fde68a;
  color: var(--hs-amber);
}

.admin__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--hs-text);
  font-weight: 700;
  font-size: 16px;
  letter-spacing: -0.01em;
  flex: 1;
  min-width: 0;
}

.admin__brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  box-shadow: 0 4px 10px rgba(245, 158, 11, 0.25);
  flex: none;
}

.admin__brand-text {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.admin__account {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  flex: none;
}

.admin__date {
  display: inline-flex;
  align-items: center;
  height: 36px;
  padding: 0 12px;
  border-radius: 9px;
  border: 1px solid var(--hs-line);
  background: #fff;
  font-size: 12px;
  color: var(--hs-text-2);
}

.admin__avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  color: #fff;
  font-weight: 700;
  font-size: 12px;
}

.admin__name {
  font-weight: 600;
  color: var(--hs-text);
}

.admin__body {
  display: flex;
  min-height: calc(100vh - 64px);
}

.admin__sidebar {
  width: 232px;
  flex: none;
  padding: 18px 14px 24px;
  background: #fff;
  border-right: 1px solid var(--hs-line);
  display: flex;
  flex-direction: column;
  gap: 2px;
  transition: width 0.2s ease, padding 0.2s ease;
  position: sticky;
  top: 64px;
  height: calc(100vh - 64px);
  overflow-y: auto;
  overflow-x: hidden;
}

.admin__label {
  margin: 14px 10px 6px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.09em;
  color: #94a3b8;
  text-transform: uppercase;
  white-space: nowrap;
}

.admin__label:first-child {
  margin-top: 2px;
}

.admin__nav-link {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 14px;
  color: var(--hs-text-2);
  white-space: nowrap;
  margin-bottom: 2px;
}

.admin__nav-link:hover {
  background: #f8fafc;
  color: var(--hs-text);
}

.admin__nav-icon {
  flex: none;
  color: #94a3b8;
}

.admin__nav-link:hover .admin__nav-icon {
  color: var(--hs-text-2);
}

.admin__nav-link.is-active {
  background: var(--hs-amber-50);
  color: #b45309;
  font-weight: 600;
}

.admin__nav-link.is-active .admin__nav-icon {
  color: var(--hs-amber);
}

.admin__nav-link.is-active::before {
  content: '';
  position: absolute;
  left: -14px;
  top: 8px;
  bottom: 8px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #f59e0b;
}

.admin--collapsed .admin__sidebar {
  width: 64px;
  padding: 18px 8px 24px;
}

.admin--collapsed .admin__label {
  height: 1px;
  margin: 8px 6px;
  padding: 0;
  background: var(--hs-line-soft);
  color: transparent;
  overflow: hidden;
  font-size: 0;
}

.admin--collapsed .admin__nav-link {
  justify-content: center;
  padding: 10px 0;
}

.admin--collapsed .admin__nav-text {
  display: none;
}

.admin--collapsed .admin__nav-link.is-active::before {
  left: -8px;
}

.admin__main {
  flex: 1;
  padding: 26px 30px 40px;
  min-width: 0;
}

@media (max-width: 1100px) {
  .admin__date {
    display: none;
  }
}

@media (max-width: 900px) {
  .admin__brand-text {
    font-size: 14px;
  }

  .admin__main {
    padding: 20px 16px 32px;
  }
}

@media (max-width: 768px) {
  .admin__topbar {
    gap: 8px;
    padding: 0 12px;
  }

  .admin__date,
  .admin__avatar,
  .admin__name {
    display: none;
  }

  .admin__account {
    gap: 6px;
  }

  .admin__brand-text {
    font-size: 13px;
  }

  .admin__sidebar {
    width: 64px;
    padding: 18px 8px 24px;
  }

  .admin__label {
    height: 1px;
    margin: 8px 6px;
    padding: 0;
    background: var(--hs-line-soft);
    color: transparent;
    overflow: hidden;
    font-size: 0;
  }

  .admin__nav-link {
    justify-content: center;
    padding: 10px 0;
  }

  .admin__nav-text {
    display: none;
  }

  .admin__nav-link.is-active::before {
    left: -8px;
  }

  .admin--collapsed .admin__sidebar {
    width: 0;
    padding: 0;
    border-right: 0;
    overflow: hidden;
  }

  .admin__main {
    padding: 16px 12px 28px;
  }
}
</style>
