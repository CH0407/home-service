<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { approveApplication, getApplication, rejectApplication } from '@/api/applications'
import { listAuditLogs } from '@/api/admin'
import { useAuthStore } from '@/stores/auth'
import { APPLICATION_STATUS, GENDER } from '@/utils/constants'
import { formatDateTime } from '@/utils'
import { statusText } from '@/utils/format'
import { getPrivateDocumentAccessUrl } from '@/api/upload'

/** 申请详情：对应旧版 admin/application-detail.html（左：资料 + 审核日志；右：通过/驳回操作卡） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const note = ref('')
const detail = ref(null)
const logs = ref([])
const credentialIds = computed(() => {
  try {
    const value = JSON.parse(detail.value?.credentialFiles || '[]')
    return Array.isArray(value) ? value.filter((item) => Number.isInteger(Number(item))) : []
  } catch {
    return []
  }
})
const credentialImages = ref([])

const isPending = computed(() => detail.value?.status === 'PENDING')
/** 返回列表时保留来源筛选条件（如 status=PENDING） */
const backTarget = computed(() => ({
  path: '/admin/applications',
  query: route.query.status ? { status: route.query.status } : {},
}))
/** 审核日志属治理类数据：仅超级管理员或持有 audit:view 的账号可查看 */
const canViewLogs = computed(() => auth.role === 'SUPER_ADMIN'
  || (auth.user?.permissions ?? []).includes('audit:view'))

async function load() {
  loading.value = true
  try {
    detail.value = await getApplication(route.params.id)
    credentialImages.value = (await Promise.all(
      credentialIds.value.map((id) => getPrivateDocumentAccessUrl(id)
        .then((result) => result.accessUrl)
        .catch(() => null)),
    )).filter(Boolean)
  } catch {
    ElMessage.error('加载申请详情失败')
  } finally {
    loading.value = false
  }
  await loadLogs()
}

async function loadLogs() {
  if (!canViewLogs.value) return
  try {
    const page = await listAuditLogs({ targetType: 'STAFF_APPLICATION', targetId: route.params.id, page: 1, pageSize: 10 })
    logs.value = page?.records ?? page?.list ?? []
  } catch {
    logs.value = []
  }
}

async function approve() {
  saving.value = true
  try {
    await approveApplication(route.params.id, note.value)
    ElMessage.success('已通过审核')
    router.push(backTarget.value)
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

async function reject() {
  if (!note.value.trim()) {
    ElMessage.warning('驳回必须填写理由')
    return
  }
  saving.value = true
  try {
    await rejectApplication(route.params.id, note.value.trim())
    ElMessage.success('已驳回')
    router.push(backTarget.value)
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="申请详情" description="核验身份、技能与资质后作出审核决定">
      <template #actions>
        <el-button @click="router.push(backTarget)">返回列表</el-button>
      </template>
    </PageHeader>

    <div class="layout">
      <div class="layout__main">
        <el-card shadow="never" class="card">
          <template #header>
            <div class="card__head">
              <span>{{ detail?.name || '申请资料' }}</span>
              <StatusTag :dict="APPLICATION_STATUS" :code="detail?.status" />
            </div>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="姓名">{{ detail?.name }}</el-descriptions-item>
            <el-descriptions-item label="性别">{{ statusText(GENDER, detail?.gender, '未知') }}</el-descriptions-item>
            <el-descriptions-item label="电话">{{ detail?.phone }}</el-descriptions-item>
            <el-descriptions-item label="身份证号">{{ detail?.idCardMasked || '已脱敏' }}</el-descriptions-item>
            <el-descriptions-item label="服务类型">{{ detail?.serviceType }}</el-descriptions-item>
            <el-descriptions-item label="从业年限">{{ detail?.yearsOfExperience ?? '--' }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ formatDateTime(detail?.submittedAt) }}</el-descriptions-item>
            <el-descriptions-item label="审核时间">{{ formatDateTime(detail?.reviewedAt) }}</el-descriptions-item>
            <el-descriptions-item label="资质说明" :span="2">{{ detail?.qualifications }}</el-descriptions-item>
            <el-descriptions-item label="证件与资质材料" :span="2">
              <div v-if="credentialImages.length" class="credentials">
                <el-image v-for="url in credentialImages" :key="url" :src="url" :preview-src-list="credentialImages"
                          fit="cover" class="credential" />
              </div>
              <span v-else>未上传</span>
            </el-descriptions-item>
            <el-descriptions-item label="资质有效期">
              {{ detail?.credentialExpireAt || '无固定有效期' }}
            </el-descriptions-item>
            <el-descriptions-item label="自我介绍" :span="2">{{ detail?.intro || '--' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <el-card v-if="canViewLogs" shadow="never" class="card">
          <template #header>审核日志</template>
          <el-empty v-if="logs.length === 0" description="暂无审核记录" :image-size="60" />
          <ul v-else class="log-list">
            <li v-for="log in logs" :key="log.id">
              <span class="log-list__action">{{ log.action }}</span>
              <span class="log-list__note">{{ log.note || '--' }}</span>
              <span class="log-list__time">{{ formatDateTime(log.createdAt) }}</span>
            </li>
          </ul>
        </el-card>
      </div>

      <el-card shadow="never" class="card layout__side">
        <template #header>审核操作</template>
        <el-alert
          v-if="!isPending"
          type="info"
          :closable="false"
          show-icon
          title="该申请已审核，不能重复操作"
          class="side__tip"
        />
        <el-form label-position="top">
          <el-form-item label="审核备注（驳回必填）">
            <el-input v-model="note" type="textarea" :rows="4" maxlength="500" show-word-limit :disabled="!isPending" />
          </el-form-item>
          <div class="side__actions">
            <el-button type="primary" :loading="saving" :disabled="!isPending" @click="approve">审核通过</el-button>
            <el-button type="danger" plain :loading="saving" :disabled="!isPending" @click="reject">驳回申请</el-button>
          </div>
        </el-form>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.credentials { display: flex; flex-wrap: wrap; gap: 8px; }
.credential { width: 96px; height: 72px; border-radius: 8px; }
</style>

<style scoped>
.layout {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(280px, 1fr);
  gap: 14px;
  align-items: start;
}

.layout__main {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.log-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.log-list li {
  display: flex;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px dashed #eef2f7;
  font-size: 13px;
}

.log-list__action {
  font-weight: 600;
}

.log-list__note {
  color: var(--hs-text-muted);
  flex: 1;
}

.log-list__time {
  font-size: 12px;
  color: var(--hs-text-muted);
}

.side__tip {
  margin-bottom: 12px;
}

.side__actions {
  display: flex;
  gap: 10px;
}

@media (max-width: 980px) {
  .layout {
    grid-template-columns: 1fr;
  }
}
</style>
