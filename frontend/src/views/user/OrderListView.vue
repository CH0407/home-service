<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listOrders, confirmOrder, cancelOrder, completeOrder, deleteOrder } from '@/api/orders'
import { ORDER_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 订单列表：对应旧版 order/list.html（筛选 + 分页 + 行内改状态/删除） */
const router = useRouter()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listOrders, {
  keyword: '',
  status: '',
  startDate: '',
  endDate: '',
})

async function confirm(row) {
  await confirmOrder(row.id)
  ElMessage.success('已确认接单')
  load()
}

async function cancel(row) {
  await ElMessageBox.confirm(`确认取消订单 ${row.orderNo}？`, '取消订单', { type: 'warning' })
  await cancelOrder(row.id, { reason: '客户取消' })
  ElMessage.success('订单已取消')
  load()
}

async function complete(row) {
  await completeOrder(row.id)
  ElMessage.success('订单已完成')
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除订单 ${row.orderNo}？`, '删除确认', { type: 'warning' })
  await deleteOrder(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="订单管理" description="先接单后支付：已确认订单支付成功仍在「已确认」，服务完成后变「已完成」">
      <template #actions>
        <el-button type="primary" @click="router.push('/orders/new')">新建订单</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="订单号 / 客户" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="上门时间">
          <el-date-picker v-model="query.startDate" type="date" value-format="YYYY-MM-DD" placeholder="开始" style="width: 140px" />
          <span class="sep">-</span>
          <el-date-picker v-model="query.endDate" type="date" value-format="YYYY-MM-DD" placeholder="结束" style="width: 140px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="orderNo" label="订单号" min-width="150" />
        <el-table-column prop="customerName" label="客户" width="100" />
        <el-table-column prop="itemNameSnapshot" label="服务项目" min-width="130" />
        <el-table-column prop="staffName" label="上门人员" width="110" />
        <el-table-column label="上门时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.serviceStartAt) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="110">
          <template #default="{ row }">{{ fenToYuan(row.totalAmountFen) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="ORDER_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/orders/${row.id}/edit`)">编辑</el-button>
            <el-button v-if="row.status === 'PENDING_CONFIRM'" link @click="confirm(row)">确认</el-button>
            <el-button v-if="row.status === 'CONFIRMED'" link @click="complete(row)">完成</el-button>
            <el-button
              v-if="['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)"
              link
              type="warning"
              @click="cancel(row)"
            >
              取消
            </el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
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

.sep {
  margin: 0 6px;
  color: var(--hs-text-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
