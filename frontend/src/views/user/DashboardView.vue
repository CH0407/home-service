<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import { fetchDashboard } from '@/api/statistics'
import { ORDER_STATUS, APPOINTMENT_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 工作台：对应旧版 dashboard.html（4 张统计卡 + 最新订单 + 最新预约 + 通知摘要 + 快捷操作） */
const router = useRouter()
const loading = ref(false)
const summary = ref({
  itemCount: 0,
  staffCount: 0,
  orderCount: 0,
  appointmentCount: 0,
  revenueFen: 0,
  recentOrders: [],
  recentAppointments: [],
  recentNotifications: [],
})

const shortcuts = [
  { label: '新建订单', path: '/orders/new' },
  { label: '新增预约', path: '/appointments/new' },
  { label: '服务项目', path: '/items' },
  { label: '通知中心', path: '/notifications' },
]

async function load() {
  loading.value = true
  try {
    const data = await fetchDashboard()
    summary.value = { ...summary.value, ...data }
  } catch {
    // 接口未就绪时保持 0/空态
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="工作台" description="账户概览、最新订单与预约、通知摘要">
      <template #actions>
        <el-button type="primary" @click="router.push('/orders/new')">新建订单</el-button>
      </template>
    </PageHeader>

    <div class="stats">
      <StatCard label="服务项目" :value="summary.itemCount" hint="全部项目数" />
      <StatCard label="服务人员" :value="summary.staffCount" hint="已审核公开" />
      <StatCard label="订单" :value="summary.orderCount" hint="全部订单" />
      <StatCard label="预约" :value="summary.appointmentCount" hint="预约单" />
      <StatCard label="累计营收" :value="fenToYuan(summary.revenueFen)" hint="已完成订单" />
    </div>

    <div class="panels">
      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__head">
            <span>最新订单</span>
            <el-button text size="small" @click="router.push('/orders')">查看全部</el-button>
          </div>
        </template>
        <el-empty v-if="summary.recentOrders.length === 0" description="暂无订单" :image-size="60" />
        <el-table v-else :data="summary.recentOrders" size="small">
          <el-table-column prop="orderNo" label="订单号" min-width="130" show-overflow-tooltip />
          <el-table-column prop="customerName" label="客户" width="80" show-overflow-tooltip />
          <el-table-column label="状态" width="86">
            <template #default="{ row }">
              <StatusTag :dict="ORDER_STATUS" :code="row.status" />
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__head">
            <span>最新预约</span>
            <el-button text size="small" @click="router.push('/appointments')">查看全部</el-button>
          </div>
        </template>
        <el-empty v-if="summary.recentAppointments.length === 0" description="暂无预约" :image-size="60" />
        <el-table v-else :data="summary.recentAppointments" size="small">
          <el-table-column prop="customerName" label="联系人" width="100" />
          <el-table-column prop="serviceDate" label="上门日期" width="120" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <StatusTag :dict="APPOINTMENT_STATUS" :code="row.status" />
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__head">
            <span>通知摘要</span>
            <el-button text size="small" @click="router.push('/notifications')">通知中心</el-button>
          </div>
        </template>
        <el-empty v-if="summary.recentNotifications.length === 0" description="暂无通知" :image-size="60" />
        <ul v-else class="notice-list">
          <li v-for="note in summary.recentNotifications" :key="note.id">
            <p class="notice-list__title">{{ note.title }}</p>
            <p class="notice-list__meta">{{ formatDateTime(note.createdAt) }}</p>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>快捷操作</template>
        <div class="shortcuts">
          <el-button v-for="s in shortcuts" :key="s.path" @click="router.push(s.path)">{{ s.label }}</el-button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 12px;
}

.panels {
  margin-top: 18px;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 14px;
}

.panel {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  font-size: 14px;
}

.notice-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.notice-list li + li {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed #e5e7eb;
}

.notice-list__title {
  margin: 0;
  font-size: 14px;
}

.notice-list__meta {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.shortcuts {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
</style>
