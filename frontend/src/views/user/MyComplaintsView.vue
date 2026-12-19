<script setup>
import { computed, nextTick, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listMyComplaints } from '@/api/complaints'
import { COMPENSATION_TYPE, COMPLAINT_STATUS, COMPLAINT_TYPE } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 我的投诉：客户查看自己提交的售后投诉与客服给出的解决方案、补偿方式。 */
const route = useRoute()
const { rows, total, loading, query, load, changePage } = useList(listMyComplaints, {})
const highlightId = computed(() => {
  const value = Number(route.query.id)
  return Number.isInteger(value) && value > 0 ? value : null
})

function rowClassName({ row }) {
  return row.id === highlightId.value ? 'row-highlight' : ''
}

function compensationText(row) {
  const label = COMPENSATION_TYPE[row.compensationType] || row.compensationType
  if (!row.compensationType || row.compensationType === 'NONE') return label
  return `${label} ${fenToYuan(row.compensationAmountFen)} 元`
}

onMounted(async () => {
  await load()
  await nextTick()
  if (highlightId.value) {
    document.querySelector('.row-highlight')?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }
})
</script>

<template>
  <div>
    <PageHeader
      title="我的投诉"
      description="服务中及完成后 7 天内可提交售后；客服首次响应 SLA 为 24 小时，处理结果使用退款、返工或平台优惠券"
    />

    <el-card shadow="never" class="card">
      <el-table v-loading="loading" :data="rows" border :row-class-name="rowClassName">
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column label="投诉类型" width="110">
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
        <el-table-column prop="solution" label="客服解决方案" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.solution || '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="处理时间" width="170">
          <template #default="{ row }">{{ row.handledAt ? formatDateTime(row.handledAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="首次响应" width="170">
          <template #default="{ row }">
            <span v-if="row.firstRespondedAt">{{ formatDateTime(row.firstRespondedAt) }}</span>
            <el-tag v-else-if="row.responseOverdue" type="danger" size="small">已超时</el-tag>
            <span v-else>待响应，截止 {{ formatDateTime(row.responseDueAt) }}</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          layout="prev, pager, next, total"
          :total="total"
          :page-size="query.pageSize"
          :current-page="query.page"
          @current-change="changePage"
        />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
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

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

:deep(.row-highlight td) {
  background: #fffbeb !important;
}
</style>
