<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import { myApplication } from '@/api/applications'
import { APPLICATION_STATUS } from '@/utils/constants'
import { formatDateTime } from '@/utils'

/** 我的入驻申请：对应旧版 staff-application/my.html（状态横幅 + 最近详情 + 申请历史） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const latest = ref(null)
const history = ref([])

const canApply = computed(() => !latest.value || latest.value.status === 'REJECTED')
/** 审核通过但本地仍是客户身份：旧 Token 仍按 USER 鉴权，需要重新登录启用接单功能 */
const needsRelogin = computed(() => latest.value?.status === 'APPROVED' && auth.role === 'USER')
const highlightId = computed(() => {
  const value = Number(route.query.id)
  return Number.isInteger(value) && value > 0 ? value : null
})

function rowClassName({ row }) {
  return row.id === highlightId.value ? 'row-highlight' : ''
}

function scrollToHighlight() {
  if (!highlightId.value) return
  document.querySelector('.row-highlight')?.scrollIntoView({ block: 'center', behavior: 'smooth' })
}

async function relogin() {
  await auth.logout()
  ElMessage.success('接单功能已开通，请重新登录')
  router.push({ name: 'login', query: { redirect: '/dashboard', upgraded: '1' } })
}

const banner = computed(() => {
  const status = latest.value?.status
  if (!status) return { type: 'info', text: '你还没有提交过入驻申请' }
  if (status === 'PENDING') return { type: 'warning', text: '申请已提交，等待管理员审核' }
  if (status === 'APPROVED') return { type: 'success', text: '审核已通过，你已获得接单能力' }
  return { type: 'danger', text: '申请被驳回，可补充资料后重新提交' }
})

async function load() {
  loading.value = true
  try {
    const data = await myApplication()
    latest.value = data?.latest ?? data ?? null
    history.value = data?.history ?? (data ? [data] : [])
  } catch {
    latest.value = null
    history.value = []
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await load()
  await nextTick()
  scrollToHighlight()
})
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="我的入驻申请" description="审核通过后自动生成服务人员档案并公开">
      <template #actions>
        <el-button v-if="canApply" type="primary" @click="router.push('/apply')">
          {{ latest?.status === 'REJECTED' ? '重新提交' : '提交申请' }}
        </el-button>
      </template>
    </PageHeader>

    <el-alert :title="banner.text" :type="banner.type" :closable="false" show-icon class="banner" />

    <div v-if="needsRelogin" class="relogin">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="接单功能已开通，当前登录仍为普通客户，请重新登录后启用服务人员功能"
      />
      <el-button type="primary" @click="relogin">重新登录</el-button>
    </div>

    <el-card v-if="latest" shadow="never" class="card">
      <template #header>
        <div class="card__head">
          <span>最近一次申请</span>
          <StatusTag :dict="APPLICATION_STATUS" :code="latest.status" />
        </div>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="姓名">{{ latest.name }}</el-descriptions-item>
        <el-descriptions-item label="服务类型">{{ latest.serviceType }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ latest.phone }}</el-descriptions-item>
        <el-descriptions-item label="从业年限">{{ latest.yearsOfExperience ?? '--' }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ formatDateTime(latest.submittedAt) }}</el-descriptions-item>
        <el-descriptions-item label="审核时间">{{ formatDateTime(latest.reviewedAt) }}</el-descriptions-item>
        <el-descriptions-item label="资质说明" :span="2">{{ latest.qualifications }}</el-descriptions-item>
        <el-descriptions-item v-if="latest.reviewNote" label="审核备注" :span="2">
          {{ latest.reviewNote }}
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" class="card">
      <template #header>申请历史</template>
      <el-empty v-if="history.length === 0" description="暂无申请记录" />
      <el-table v-else :data="history" border size="small" :row-class-name="rowClassName">
        <el-table-column prop="serviceType" label="服务类型" width="130" />
        <el-table-column label="提交时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
        </el-table-column>
        <el-table-column label="审核时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.reviewedAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :dict="APPLICATION_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column prop="reviewNote" label="审核备注" min-width="180" show-overflow-tooltip />
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.banner {
  margin-bottom: 16px;
}

.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
  margin-bottom: 14px;
}

.card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.relogin {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.relogin .el-alert {
  flex: 1;
}

:deep(.row-highlight td) {
  background: #fffbeb !important;
}
</style>
