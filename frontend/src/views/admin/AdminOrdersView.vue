<script setup>
import { onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import {
  listAllOrders,
  confirmOrder,
  rejectOrder,
  cancelOrder,
  completeOrder,
} from '@/api/orders'
import { ORDER_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 订单审核：管理员查看全部订单并执行确认/拒绝/取消/完成 */
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAllOrders, {
  keyword: '',
  status: '',
})

async function confirm(row) {
  await confirmOrder(row.id)
  ElMessage.success('已确认接单')
  load()
}

async function reject(row) {
  const { value } = await ElMessageBox.prompt('请输入拒绝理由', '拒绝订单', {
    inputValidator: (v) => Boolean(v?.trim()) || '拒绝理由不能为空',
    type: 'warning',
  })
  await rejectOrder(row.id, value.trim())
  ElMessage.success('订单已拒绝')
  load()
}

async function cancel(row) {
  const { value } = await ElMessageBox.prompt('请输入取消理由', '取消订单', {
    inputValidator: (v) => Boolean(v?.trim()) || '取消理由不能为空',
    type: 'warning',
  })
  await cancelOrder(row.id, { reason: value.trim() })
  ElMessage.success('订单已取消')
  load()
}

async function complete(row) {
  await completeOrder(row.id)
  ElMessage.success('订单已完成')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="订单审核" description="统一处理待确认、已确认订单；管理员不参与下单与支付" />

    <el-card shadow="never">
      <el-form :inline="true" :model="query" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="订单号 / 客户" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="orderNo" label="订单号" min-width="150" />
        <el-table-column prop="contactName" label="客户" width="100" />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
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
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING_CONFIRM'">
              <el-button link type="primary" @click="confirm(row)">确认</el-button>
              <el-button link type="danger" @click="reject(row)">拒绝</el-button>
            </template>
            <template v-else-if="row.status === 'CONFIRMED'">
              <el-button link type="success" @click="complete(row)">完成</el-button>
              <el-button link type="warning" @click="cancel(row)">取消</el-button>
            </template>
            <span v-else class="muted">—</span>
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
  </div>
</template>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.muted {
  color: var(--hs-text-muted);
}
</style>
