<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/** 管理端布局：对应旧版 fragments/admin.html（topbar + sidebar，无 footer） */
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(localStorage.getItem('hs.admin.nav.collapsed') === '1')

/** 菜单按角色显示：管理员可见订单审核/用户管理，超级管理员额外可见权限配置 */
const menus = computed(() => {
  const items = [
    { path: '/admin', label: '后台首页', exact: true },
    { path: '/admin/orders', label: '订单审核' },
    { path: '/admin/item-reviews', label: '服务项目审核' },
    { path: '/admin/users', label: '用户管理' },
    { path: '/admin/statistics', label: '数据统计' },
    { path: '/admin/items', label: '服务项目' },
    { path: '/admin/staffs', label: '服务人员' },
    { path: '/admin/applications', label: '全部申请', query: {} },
    { path: '/admin/applications', label: '待审核申请', query: { status: 'PENDING' } },
    { path: '/admin/applications', label: '已通过申请', query: { status: 'APPROVED' } },
    { path: '/admin/applications', label: '已驳回申请', query: { status: 'REJECTED' } },
  ]
  if (auth.role === 'SUPER_ADMIN') {
    items.push({ path: '/admin/logs', label: '审核操作日志' })
    items.push({ path: '/admin/permissions', label: '权限配置' })
    items.push({ path: '/admin/ranking-config', label: '排名配置' })
  }
  return items
})

const currentPath = computed(() => router.currentRoute.value.fullPath)

function toggle() {
  collapsed.value = !collapsed.value
  localStorage.setItem('hs.admin.nav.collapsed', collapsed.value ? '1' : '0')
}

function isActive(menu) {
  const route = router.currentRoute.value
  if (menu.exact) return route.path === menu.path
  if (menu.query?.status) {
    return route.path === '/admin/applications' && route.query.status === menu.query.status
  }
  return route.path === menu.path && !route.query.status
}

async function logout() {
  await auth.logout()
  router.push('/login')
}

onMounted(() => {
  if (auth.isLoggedIn && !auth.user) auth.fetchMe()
})
</script>

<template>
  <div class="admin" :class="{ 'admin--collapsed': collapsed }">
    <header class="admin__topbar">
      <button class="admin__toggle" type="button" @click="toggle">☰ {{ collapsed ? '展开' : '收起' }}</button>
      <RouterLink to="/admin" class="admin__brand">
        <span class="admin__brand-mark">家</span>
        <span>家政上门服务平台 · 管理后台</span>
      </RouterLink>
      <div class="admin__account">
        <span class="admin__avatar">{{ auth.avatarLetter }}</span>
        <span class="admin__name">{{ auth.displayName }}</span>
        <el-tag size="small" type="warning" effect="plain">管理员</el-tag>
        <el-button text size="small" @click="logout">退出登录</el-button>
      </div>
    </header>

    <div class="admin__body">
      <aside class="admin__sidebar">
        <RouterLink
          v-for="menu in menus"
          :key="menu.label"
          :to="{ path: menu.path, query: menu.query }"
          class="admin__nav-link"
          :class="{ 'is-active': isActive(menu) }"
        >
          {{ menu.label }}
        </RouterLink>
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
  background: #f5f7fb;
}

.admin__topbar {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 20px;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
  position: sticky;
  top: 0;
  z-index: 10;
}

.admin__toggle {
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 8px;
  padding: 4px 10px;
  cursor: pointer;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.admin__brand {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--hs-text);
  font-weight: 600;
  flex: 1;
}

.admin__brand-mark {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  color: #fff;
  font-size: 13px;
}

.admin__account {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.admin__avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  background: #fef3c7;
  color: #b45309;
  font-weight: 600;
}

.admin__body {
  display: flex;
  min-height: calc(100vh - 56px);
}

.admin__sidebar {
  width: 208px;
  padding: 14px 10px;
  background: #fff;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  gap: 2px;
  transition: width 0.2s ease;
  overflow: hidden;
}

.admin--collapsed .admin__sidebar {
  width: 0;
  padding: 14px 0;
  border-right: none;
}

.admin__nav-link {
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 14px;
  color: var(--hs-text);
  white-space: nowrap;
}

.admin__nav-link:hover {
  background: #f3f4f6;
}

.admin__nav-link.is-active {
  background: #fff7ed;
  color: #b45309;
  font-weight: 600;
}

.admin__main {
  flex: 1;
  padding: 22px clamp(16px, 3vw, 28px) 36px;
  min-width: 0;
}
</style>
