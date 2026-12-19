<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { getAdminIncomeSummary, listAdminIncomes } from '@/api/income'
import { listAdminStaff } from '@/api/staff'
import { INCOME_STATUS } from '@/utils/constants'
import { fenToYuan, parsePositiveId } from '@/utils'

/** 结算明细：T+1 生成的收入拆分，本页只看出款状态，实际转账待接入。 */
const route = useRoute()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAdminIncomes, {
  staffId: '',
  status: '',
  settleDate: '',
})

// E-09：从服务人员列表带 staffId 进入时按该人员初始化筛选
const routeStaffId = parsePositiveId(route.query.staffId)
if (routeStaffId) {
  query.staffId = routeStaffId
}

const staffOptions = ref([])
const summary = reactive({ grossTotalFen: 0, commissionTotalFen: 0, netTotalFen: 0, recordCount: 0 })

async function loadStaff() {
  try {
    const data = await listAdminStaff({ page: 1, pageSize: 50 })
    staffOptions.value = data?.records ?? []
  } catch {
    staffOptions.value = []
  }
}

async function loadSummary() {
  try {
    const data = await getAdminIncomeSummary({
      staffId: query.staffId || undefined,
      status: query.status || undefined,
      settleDate: query.settleDate || undefined,
    })
    Object.assign(summary, {
      grossTotalFen: data?.grossTotalFen ?? 0,
      commissionTotalFen: data?.commissionTotalFen ?? 0,
      netTotalFen: data?.netTotalFen ?? 0,
      recordCount: data?.recordCount ?? 0,
    })
  } catch {
    Object.assign(summary, { grossTotalFen: 0, commissionTotalFen: 0, netTotalFen: 0, recordCount: 0 })
  }
}

function doSearch() {
  search()
  loadSummary()
}

function doReset() {
  reset()
  loadSummary()
}

onMounted(() => {
  load()
  loadSummary()
  loadStaff()
})
</script>

<template>
  <div>
    <PageHeader title="结算明细" description="服务完成后按平台抽成拆分，结算日为完成日次日（T+1）；出款走微信商家转账，渠道接入前保持「待出款」" />

    <div class="summary">
      <div class="summary__item">
        <span class="summary__label">订单金额</span>
        <span class="summary__value">{{ fenToYuan(summary.grossTotalFen) }}</span>
      </div>
      <div class="summary__item">
        <span class="summary__label">平台抽成</span>
        <span class="summary__value">{{ fenToYuan(summary.commissionTotalFen) }}</span>
      </div>
      <div class="summary__item">
        <span class="summary__label">人员净收入</span>
        <span class="summary__value summary__value--primary">{{ fenToYuan(summary.netTotalFen) }}</span>
      </div>
      <div class="summary__item">
        <span class="summary__label">明细条数</span>
        <span class="summary__value">{{ summary.recordCount }}</span>
      </div>
    </div>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="doSearch">
        <el-form-item label="服务人员">
          <el-select v-model="query.staffId" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="staff in staffOptions" :key="staff.id" :label="staff.name" :value="staff.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="结算日">
          <el-date-picker v-model="query.settleDate" type="date" value-format="YYYY-MM-DD" placeholder="全部" style="width: 150px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="(v, k) in INCOME_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="doSearch">查询</el-button>
          <el-button @click="doReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column label="服务人员" width="130">
          <template #default="{ row }">
            {{ staffOptions.find((staff) => staff.id === row.staffId)?.name || `#${row.staffId}` }}
          </template>
        </el-table-column>
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column label="订单金额" width="110">
          <template #default="{ row }">{{ fenToYuan(row.grossAmountFen) }}</template>
        </el-table-column>
        <el-table-column label="抽成比例" width="100">
          <template #default="{ row }">{{ (Number(row.commissionRate) * 100).toFixed(2) }}%</template>
        </el-table-column>
        <el-table-column label="平台抽成" width="110">
          <template #default="{ row }">{{ fenToYuan(row.commissionFen) }}</template>
        </el-table-column>
        <el-table-column label="人员净收入" width="120">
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

.summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.summary__item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
}

.summary__label {
  color: #6b7280;
  font-size: 13px;
}

.summary__value {
  font-size: 20px;
  font-weight: 600;
  color: #111827;
}

.summary__value--primary {
  color: #2563eb;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

@media (max-width: 1100px) {
  .summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
