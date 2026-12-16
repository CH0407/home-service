<script setup>
import { computed, onMounted } from 'vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listMyIncomes } from '@/api/income'
import { INCOME_STATUS } from '@/utils/constants'
import { fenToYuan } from '@/utils'

/** 我的收入：订单完成次日（T+1）生成结算明细，平台抽成后为净收入。 */
const { rows, total, loading, query, load, changePage } = useList(listMyIncomes, {})

const pageNetTotal = computed(
  () => rows.value.reduce((sum, row) => sum + Number(row.netAmountFen || 0), 0),
)

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="我的收入" description="订单完成后的次日生成结算明细；本页展示每单的订单金额、平台抽成与净收入，出款渠道接入后状态会变为「已出款」" />

    <el-card shadow="never" class="card">
      <div class="total">
        <span class="total__label">本页净收入合计</span>
        <span class="total__value">{{ fenToYuan(pageNetTotal) }}</span>
      </div>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column label="订单金额" width="110">
          <template #default="{ row }">{{ fenToYuan(row.grossAmountFen) }}</template>
        </el-table-column>
        <el-table-column label="平台抽成" width="110">
          <template #default="{ row }">{{ fenToYuan(row.commissionFen) }}</template>
        </el-table-column>
        <el-table-column label="净收入" width="110">
          <template #default="{ row }">{{ fenToYuan(row.netAmountFen) }}</template>
        </el-table-column>
        <el-table-column prop="settleDate" label="结算日" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :dict="INCOME_STATUS" :code="row.status" /></template>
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

.total {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 14px;
}

.total__label {
  color: #6b7280;
  font-size: 13px;
}

.total__value {
  font-size: 22px;
  font-weight: 600;
  color: #2563eb;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 768px) {
  .pager {
    justify-content: flex-start;
  }
}
</style>
