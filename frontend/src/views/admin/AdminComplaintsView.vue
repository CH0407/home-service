<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { handleComplaint, listAdminComplaints } from '@/api/complaints'
import { COMPENSATION_TYPE, COMPLAINT_STATUS, COMPLAINT_TYPE } from '@/utils/constants'
import { fenToYuan, formatDateTime, yuanToFen } from '@/utils'

/** 投诉工单：24 小时首次响应；处理工具为退款、免费返工或平台优惠券。 */
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAdminComplaints, {
  status: '',
})
const compensationOptions = Object.fromEntries(
  Object.entries(COMPENSATION_TYPE).filter(([code]) => code !== 'RED_PACKET'),
)

const visible = ref(false)
const target = ref(null)
const submitting = ref(false)
const form = reactive({
  status: 'RESOLVED',
  solution: '',
  compensationType: 'NONE',
  amountYuan: 0,
})

function compensationText(row) {
  const label = COMPENSATION_TYPE[row.compensationType] || row.compensationType
  if (!row.compensationType || row.compensationType === 'NONE') return '不补偿'
  return `${label} ${fenToYuan(row.compensationAmountFen)} 元`
}

function openHandle(row) {
  target.value = row
  Object.assign(form, {
    status: 'RESOLVED',
    solution: row.solution || '',
    compensationType: row.compensationType || 'NONE',
    amountYuan: row.compensationAmountFen ? row.compensationAmountFen / 100 : 0,
  })
  visible.value = true
}

async function submit() {
  if (!form.solution.trim()) {
    ElMessage.warning('请填写解决方案')
    return
  }
  if (form.compensationType !== 'NONE' && (!form.amountYuan || form.amountYuan <= 0)) {
    ElMessage.warning('红包或优惠券补偿必须填写大于 0 的金额')
    return
  }
  submitting.value = true
  try {
    await handleComplaint(target.value.id, {
      status: form.status,
      solution: form.solution.trim(),
      compensationType: form.compensationType,
      compensationAmountFen: form.compensationType === 'NONE' ? 0 : yuanToFen(form.amountYuan),
    })
    ElMessage.success('投诉已处理')
    visible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader
      title="投诉工单"
      description="工单首次响应 SLA 24 小时；首版处理工具为退款、免费返工或平台优惠券"
    />

    <el-card shadow="never">
      <el-form :inline="true" :model="query" @submit.prevent="search">
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="(v, k) in COMPLAINT_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column prop="staffName" label="被投诉人员" width="110" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ COMPLAINT_TYPE[row.type] || row.type }}</template>
        </el-table-column>
        <el-table-column prop="description" label="投诉内容" min-width="200" show-overflow-tooltip />
        <el-table-column label="证据" width="120">
          <template #default="{ row }">
            <div v-if="row.images?.length" class="thumbs">
              <img v-for="url in row.images" :key="url" :src="url" alt="证据图片" />
            </div>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="COMPLAINT_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="补偿" width="140">
          <template #default="{ row }">{{ compensationText(row) }}</template>
        </el-table-column>
        <el-table-column prop="solution" label="解决方案" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.solution || '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="首次响应 SLA" width="210">
          <template #default="{ row }">
            <span v-if="row.firstRespondedAt">{{ formatDateTime(row.firstRespondedAt) }}</span>
            <el-tag v-else-if="row.responseOverdue" type="danger" size="small">
              已超时（截止 {{ formatDateTime(row.responseDueAt) }}）
            </el-tag>
            <span v-else>截止 {{ formatDateTime(row.responseDueAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="['PENDING', 'PROCESSING'].includes(row.status)"
              link
              type="primary"
              @click="openHandle(row)"
            >
              处理
            </el-button>
            <span v-else class="muted">已归档</span>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        layout="total, prev, pager, next"
        :total="total"
        :page-size="query.pageSize"
        :current-page="query.page"
        @current-change="changePage"
      />
    </el-card>

    <el-dialog v-model="visible" title="处理投诉" width="min(560px, 92vw)">
      <el-descriptions :column="1" border size="small" class="summary">
        <el-descriptions-item label="订单号">{{ target?.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="投诉内容">{{ target?.description }}</el-descriptions-item>
      </el-descriptions>

      <el-form label-width="100px" class="form">
        <el-form-item label="处理结果">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="处理中" value="PROCESSING" />
            <el-option label="已解决" value="RESOLVED" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="解决方案">
          <el-input
            v-model="form.solution"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="说明核实结果与处理方案"
          />
        </el-form-item>
        <el-form-item label="补偿方式">
          <el-select v-model="form.compensationType" style="width: 100%">
            <el-option
              v-for="(label, code) in compensationOptions"
              :key="code"
              :label="label"
              :value="code"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.compensationType !== 'NONE'" label="补偿金额">
          <el-input-number v-model="form.amountYuan" :min="0.01" :precision="2" :step="10" />
          <span class="muted">元</span>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交处理</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}

.thumbs {
  display: flex;
  gap: 4px;
}

.thumbs img {
  width: 32px;
  height: 32px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid #e5e7eb;
}

.muted {
  color: var(--hs-text-muted);
}

.summary {
  margin-bottom: 14px;
}

.form {
  margin-top: 4px;
}
</style>
