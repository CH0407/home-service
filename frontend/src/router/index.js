import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

/**
 * 路由表：与旧版 Thymeleaf 路径一一对应，路径尽量保持不变，便于对照与联调。
 * 旧版的三级拦截器改为 meta：requiresAuth / userOnly / roles。
 */
const routes = [
  {
    path: '/',
    component: () => import('@/layouts/PublicLayout.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/public/HomeView.vue'),
        meta: { title: '首页' },
      },
      {
        path: 'login',
        name: 'login',
        component: () => import('@/views/public/LoginView.vue'),
        meta: { title: '登录', guestOnly: true },
      },
      {
        path: 'register',
        name: 'register',
        component: () => import('@/views/public/RegisterView.vue'),
        meta: { title: '注册', guestOnly: true },
      },
      {
        // 公开只读浏览：游客可查看上架项目与公开人员
        path: 'items',
        name: 'items',
        component: () => import('@/views/user/ItemListView.vue'),
        meta: { title: '服务项目' },
      },
      {
        // 服务项目详情：公开只读，支持从列表、首页、工作台统一跳转
        path: 'items/:id',
        name: 'item-detail',
        component: () => import('@/views/user/ItemDetailView.vue'),
        meta: { title: '项目详情' },
      },
      {
        path: 'staffs',
        name: 'staffs',
        component: () => import('@/views/user/StaffListView.vue'),
        meta: { title: '服务人员' },
      },
      {
        // 服务人员详情：公开只读，支持从列表与首页服务团队统一跳转
        path: 'staffs/:id',
        name: 'staff-detail',
        component: () => import('@/views/user/StaffDetailView.vue'),
        meta: { title: '服务人员详情' },
      },
      {
        path: '403',
        name: 'forbidden',
        component: () => import('@/views/public/ForbiddenView.vue'),
        meta: { title: '无权访问' },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('@/views/public/NotFoundView.vue'),
        meta: { title: '页面不存在' },
      },
    ],
  },
  {
    // 用户端控制台：旧版 common + sidebar 布局
    path: '/',
    component: () => import('@/layouts/UserLayout.vue'),
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/user/DashboardView.vue'),
        meta: { title: '工作台', requiresAuth: true, userOnly: true },
      },
      {
        path: 'orders',
        name: 'orders',
        component: () => import('@/views/user/OrderListView.vue'),
        meta: { title: '订单管理', requiresAuth: true, userOnly: true },
      },
      {
        path: 'my-items',
        name: 'my-items',
        component: () => import('@/views/user/MyItemsView.vue'),
        meta: { title: '我的服务项目', requiresAuth: true, userOnly: true, roles: ['STAFF'] },
      },
      {
        path: 'my-credit',
        name: 'my-credit',
        component: () => import('@/views/user/MyCreditView.vue'),
        meta: { title: '我的信用', requiresAuth: true, userOnly: true, roles: ['STAFF'] },
      },
      {
        path: 'my-incomes',
        name: 'my-incomes',
        component: () => import('@/views/user/MyIncomesView.vue'),
        meta: { title: '我的收入', requiresAuth: true, userOnly: true, roles: ['STAFF'] },
      },
      {
        path: 'my-complaints',
        name: 'my-complaints',
        component: () => import('@/views/user/MyComplaintsView.vue'),
        meta: { title: '我的投诉', requiresAuth: true, userOnly: true },
      },
      {
        path: 'my-schedule',
        name: 'my-schedule',
        component: () => import('@/views/user/StaffScheduleView.vue'),
        meta: { title: '我的排班', requiresAuth: true, userOnly: true, roles: ['STAFF'] },
      },
      {
        path: 'orders/new',
        name: 'order-create',
        component: () => import('@/views/user/OrderFormView.vue'),
        meta: { title: '新建订单', requiresAuth: true, userOnly: true },
      },
      {
        path: 'orders/:id/edit',
        name: 'order-edit',
        component: () => import('@/views/user/OrderFormView.vue'),
        meta: { title: '编辑订单', requiresAuth: true, userOnly: true },
      },
      {
        path: 'orders/:id',
        name: 'order-detail',
        component: () => import('@/views/user/OrderDetailView.vue'),
        meta: { title: '订单详情', requiresAuth: true, userOnly: true },
      },
      {
        path: 'appointments',
        name: 'appointments',
        component: () => import('@/views/user/AppointmentListView.vue'),
        meta: { title: '预约管理', requiresAuth: true, userOnly: true },
      },
      {
        path: 'addresses',
        name: 'addresses',
        component: () => import('@/views/user/AddressBookView.vue'),
        meta: { title: '地址簿', requiresAuth: true, userOnly: true },
      },
      {
        path: 'appointments/new',
        name: 'appointment-create',
        component: () => import('@/views/user/AppointmentFormView.vue'),
        meta: { title: '预约登记', requiresAuth: true, userOnly: true },
      },
      {
        path: 'appointments/:id/edit',
        name: 'appointment-edit',
        component: () => import('@/views/user/AppointmentFormView.vue'),
        meta: { title: '编辑预约', requiresAuth: true, userOnly: true },
      },
      {
        path: 'appointments/:id/success',
        name: 'appointment-success',
        component: () => import('@/views/user/AppointmentSuccessView.vue'),
        meta: { title: '预约成功', requiresAuth: true, userOnly: true },
      },
      {
        path: 'apply',
        name: 'apply',
        component: () => import('@/views/user/ApplyView.vue'),
        meta: { title: '入驻申请', requiresAuth: true, userOnly: true },
      },
      {
        path: 'my-application',
        name: 'my-application',
        component: () => import('@/views/user/MyApplicationView.vue'),
        meta: { title: '我的入驻申请', requiresAuth: true, userOnly: true },
      },
      {
        path: 'notifications',
        name: 'notifications',
        component: () => import('@/views/user/NotificationsView.vue'),
        meta: { title: '消息通知', requiresAuth: true, userOnly: true },
      },
    ],
  },
  {
    // 管理端：旧版 /admin/** + admin 布局（顶部栏 + 侧栏，无页脚）
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, roles: ['ADMIN', 'SUPER_ADMIN'] },
    children: [
      {
        path: '',
        name: 'admin-home',
        component: () => import('@/views/admin/AdminDashboardView.vue'),
        meta: { title: '后台首页' },
      },
      {
        path: 'orders',
        name: 'admin-orders',
        component: () => import('@/views/admin/AdminOrdersView.vue'),
        meta: { title: '订单审核', roles: ['ADMIN', 'SUPER_ADMIN'], permissions: ['order:view_all'] },
      },
      {
        path: 'complaints',
        name: 'admin-complaints',
        component: () => import('@/views/admin/AdminComplaintsView.vue'),
        meta: { title: '投诉工单', roles: ['ADMIN', 'SUPER_ADMIN'], permissions: ['complaint:view'] },
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('@/views/admin/AdminUsersView.vue'),
        // 账号与授权接口仅超级管理员可访问，路由同步收敛，避免管理员进入后满屏 403
        meta: { title: '用户管理', roles: ['SUPER_ADMIN'] },
      },
      {
        path: 'permissions',
        name: 'admin-permissions',
        component: () => import('@/views/admin/AdminPermissionsView.vue'),
        meta: { title: '权限配置', roles: ['SUPER_ADMIN'] },
      },
      {
        path: 'ranking-config',
        name: 'admin-ranking-config',
        component: () => import('@/views/admin/AdminRankingConfigView.vue'),
        meta: { title: '排名配置', roles: ['SUPER_ADMIN'] },
      },
      {
        path: 'applications',
        name: 'admin-applications',
        component: () => import('@/views/admin/AdminApplicationsView.vue'),
        meta: { title: '入驻申请审核', permissions: ['staff_application:view'] },
      },
      {
        path: 'applications/:id',
        name: 'admin-application-detail',
        component: () => import('@/views/admin/AdminApplicationDetailView.vue'),
        meta: { title: '申请详情', permissions: ['staff_application:view'] },
      },
      {
        path: 'logs',
        name: 'admin-logs',
        component: () => import('@/views/admin/AdminLogsView.vue'),
        meta: { title: '审核操作日志', roles: ['SUPER_ADMIN'] },
      },
      {
        path: 'statistics',
        name: 'admin-statistics',
        component: () => import('@/views/user/StatisticsView.vue'),
        meta: { title: '数据统计' },
      },
      {
        path: 'data',
        name: 'admin-data',
        component: () => import('@/views/admin/AdminDataCenterView.vue'),
        meta: { title: '数据查看与导出', roles: ['ADMIN', 'SUPER_ADMIN'] },
      },
      {
        path: 'item-reviews',
        name: 'admin-item-reviews',
        component: () => import('@/views/admin/AdminItemReviewsView.vue'),
        meta: { title: '服务项目审核', roles: ['ADMIN', 'SUPER_ADMIN'], permissions: ['item:status'] },
      },
      {
        path: 'items',
        name: 'admin-items',
        component: () => import('@/views/user/ItemListView.vue'),
        meta: { title: '服务项目', permissions: ['item:create', 'item:update', 'item:status', 'item:delete'] },
      },
      {
        path: 'items/new',
        name: 'admin-item-create',
        component: () => import('@/views/user/ItemFormView.vue'),
        meta: { title: '新增服务项目', permissions: ['item:create'] },
      },
      {
        path: 'items/:id/edit',
        name: 'admin-item-edit',
        component: () => import('@/views/user/ItemFormView.vue'),
        meta: { title: '编辑服务项目', permissions: ['item:update'] },
      },
      {
        path: 'staff-schedules',
        name: 'admin-staff-schedules',
        component: () => import('@/views/admin/AdminStaffSchedulesView.vue'),
        meta: { title: '排班管理', roles: ['ADMIN', 'SUPER_ADMIN'], permissions: ['staff:manage'] },
      },
      {
        path: 'incomes',
        name: 'admin-incomes',
        component: () => import('@/views/admin/AdminIncomesView.vue'),
        meta: { title: '结算明细', roles: ['ADMIN', 'SUPER_ADMIN'], permissions: ['settlement:view'] },
      },
      {
        path: 'platform-configs',
        name: 'admin-platform-configs',
        component: () => import('@/views/admin/AdminPlatformConfigsView.vue'),
        meta: { title: '平台参数', roles: ['ADMIN', 'SUPER_ADMIN'] },
      },
      {
        path: 'staffs',
        name: 'admin-staffs',
        component: () => import('@/views/user/StaffListView.vue'),
        meta: { title: '服务人员', permissions: ['staff:manage'] },
      },
      {
        path: 'staffs/new',
        name: 'admin-staff-create',
        component: () => import('@/views/user/StaffFormView.vue'),
        meta: { title: '新增服务人员', permissions: ['staff:manage'] },
      },
      {
        path: 'staffs/:id/edit',
        name: 'admin-staff-edit',
        component: () => import('@/views/user/StaffFormView.vue'),
        meta: { title: '编辑服务人员', permissions: ['staff:manage'] },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach((to) => {
  const auth = useAuthStore()

  // 未登录访问受保护路由：替代旧版 LoginInterceptor 的 302 /login?required
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath, required: '1' } }
  }

  // 管理员不展示用户端界面：首页与公开项目/人员页统一回到管理端对应页面
  if (auth.isAdmin) {
    if (to.name === 'home') return { name: 'admin-home' }
    if (to.name === 'items') return { name: 'admin-items' }
    if (to.name === 'item-detail') return { name: 'admin-item-edit', params: { id: to.params.id } }
    if (to.name === 'staffs') return { name: 'admin-staffs' }
    if (to.name === 'staff-detail') return { name: 'admin-staff-edit', params: { id: to.params.id } }
  }

  // 管理员不允许进入用户端页面：替代 UserOnlyInterceptor 的 302 /admin
  if (to.meta.userOnly && auth.isAdmin) {
    return { name: 'admin-home' }
  }

  // 服务人员不需要浏览公开的首页、服务项目与服务人员页面，直接回到工作台
  if (
    auth.role === 'STAFF' &&
    ['home', 'items', 'item-detail', 'staffs', 'staff-detail'].includes(to.name)
  ) {
    return { name: 'dashboard' }
  }

  // 角色限制：替代 AdminInterceptor 的 302 /admin/access-denied（这里用 403 页面）
  if (to.meta.roles && !to.meta.roles.includes(auth.role)) {
    return { name: 'forbidden' }
  }

  // 管理端页面按权限点收敛：普通管理员无对应权限点时回概览并提示
  if (auth.role === 'ADMIN' && Array.isArray(to.meta.permissions) && to.meta.permissions.length > 0) {
    const granted = auth.user?.permissions ?? []
    if (!to.meta.permissions.some((code) => granted.includes(code))) {
      ElMessage.warning('当前账号未授予该模块权限')
      return { name: 'admin-home' }
    }
  }

  // 已登录再访问登录/注册页
  if (to.meta.guestOnly && auth.isLoggedIn) {
    return auth.homePath
  }

  return true
})

router.afterEach((to) => {
  const title = to.meta?.title
  document.title = title ? `${title} · 家政上门服务平台` : '家政上门服务平台'
})

export default router
