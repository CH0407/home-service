<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import StatusTag from '@/components/StatusTag.vue'
import { listApplications } from '@/api/applications'
import { listAuditLogs } from '@/api/admin'
import { APPLICATION_STATUS } from '@/utils/constants'
import { formatDateTime } from '@/utils'

/** 后台首页：对应旧版 admin/dashboard.html（审核统计卡 + 条图 + 待审列表 + 最近动态 + 入口） */
const router = useRouter()
const loading = ref(false)
const pending = ref([])
const recentLogs = ref([])
const counts = ref({ pending: 0, approved: 0, rejected: 0, total: 0 })

const maxCount = computed(() => Math.max(1, counts.value.pending, counts.value.approved, counts.value.rejected))

const entries = [
  { label: '全部申请', path: '/admin/applications', query: {} },
  { label: '待审核', path: '/admin/applications', query: { status: 'PENDING' } },
  { label: '审核日志', path: '/admin/logs', query: {} },
]

async function load() {
  loading.value = true
  try {
    const [pendingPage, approvedPage, rejectedPage, logPage] = await Promise.all([
      listApplications({ status: 'PENDING', page: 1, pageSize: 5 }),
      listApplications({ status: 'APPROVED', page: 1, pageSize: 1 }),
      listApplications({ status: 'REJECTED', page: 1, pageSize: 1 }),
      listAuditLogs({ page: 1, pageSize: 6 }),
    ])
    pending.value = pendingPage?.records ?? pendingPage?.list ?? []
    counts.value = {
      pending: Number(pendingPage?.total ?? pending.value.length),
      approved: Number(approvedPage?.total ?? 0),
      rejected: Number(rejectedPage?.total ?? 0),
      total:
        Number(pendingPage?.total ?? 0) + Number(approvedPage?.total ?? 0) + Number(rejectedPage?.total ?? 0),
    }
    recentLogs.value = logPage?.records ?? logPage?.list ?? []
  } catch {
    // 空态
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="后台首页" description="入驻申请审核概览与最近动态">
      <template #actions>
        <el-button type="primary" @click="router.push({ path: '/admin/applications', query: { status: 'PENDING' } })">
          处理待审核
        </el-button>
      </template>
    </PageHeader>

    <div class="stats">
      <StatCard label="待审核" :value="counts.pending" hint="需要处理" />
      <StatCard label="已通过" :value="counts.approved" />
      <StatCard label="已驳回" :value="counts.rejected" />
      <StatCard label="申请总量" :value="counts.total" />
    </div>

    <el-card shadow="never" class="panel">
      <template #header>审核分布</template>
      <div class="bar-row">
        <span class="bar-row__label">待审核</span>
        <div class="bar-row__track"><div class="bar-row__fill" :style="{ width: `${(counts.pending / maxCount) * 100}%` }" /></div>
        <span class="bar-row__value">{{ counts.pending }}</span>
      </div>
      <div class="bar-row">
        <span class="bar-row__label">已通过</span>
        <div class="bar-row__track"><div class="bar-row__fill bar-row__fill--ok" :style="{ width: `${(counts.approved / maxCount) * 100}%` }" /></div>
        <span class="bar-row__value">{{ counts.approved }}</span>
      </div>
      <div class="bar-row">
        <span class="bar-row__label">已驳回</span>
        <div class="bar-row__track"><div class="bar-row__fill bar-row__fill--bad" :style="{ width: `${(counts.rejected / maxCount) * 100}%` }" /></div>
        <span class="bar-row__value">{{ counts.rejected }}</span>
      </div>
    </el-card>

    <div class="panels">
      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__head">
            <span>待审核申请</span>
            <el-button text size="small" @click="router.push({ path: '/admin/applications', query: { status: 'PENDING' } })">
              查看全部
            </el-button>
          </div>
        </template>
        <el-empty v-if="pending.length === 0" description="暂无待审核申请" :image-size="60" />
        <el-table v-else :data="pending" size="small" @row-click="(row) => router.push(`/admin/applications/${row.id}`)">
          <el-table-column prop="name" label="姓名" width="90" />
          <el-table-column prop="serviceType" label="服务类型" min-width="110" />
          <el-table-column label="提交时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><StatusTag :dict="APPLICATION_STATUS" :code="row.status" /></template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>
          <div class="panel__head">
            <span>最近审核动态</span>
            <el-button text size="small" @click="router.push('/admin/logs')">审核日志</el-button>
          </div>
        </template>
        <el-empty v-if="recentLogs.length === 0" description="暂无审核记录" :image-size="60" />
        <ul v-else class="log-list">
          <li v-for="log in recentLogs" :key="log.id">
            <span class="log-list__action">{{ log.action }}</span>
            <span class="log-list__target">{{ log.targetName || log.targetType }}</span>
            <span class="log-list__time">{{ formatDateTime(log.createdAt) }}</span>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>管理功能入口</template>
        <div class="entries">
          <el-button v-for="e in entries" :key="e.label" @click="router.push({ path: e.path, query: e.query })">
            {{ e.label }}
          </el-button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
}

.panel {
  margin-top: 14px;
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.panels {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 14px;
}

.panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  font-size: 14px;
}

.bar-row {
  display: grid;
  grid-template-columns: 80px 1fr 60px;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  font-size: 13px;
}

.bar-row__label {
  color: var(--hs-text-muted);
}

.bar-row__track {
  height: 8px;
  border-radius: 999px;
  background: #f1f5f9;
  overflow: hidden;
}

.bar-row__fill {
  height: 100%;
  background: linear-gradient(90deg, #f59e0b, #fbbf24);
}

.bar-row__fill--ok {
  background: linear-gradient(90deg, #16a34a, #4ade80);
}

.bar-row__fill--bad {
  background: linear-gradient(90deg, #dc2626, #f87171);
}

.bar-row__value {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.log-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.log-list li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px dashed #eef2f7;
  font-size: 13px;
}

.log-list__action {
  font-weight: 600;
}

.log-list__target {
  color: var(--hs-text-muted);
}

.log-list__time {
  margin-left: auto;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.entries {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
</style>
