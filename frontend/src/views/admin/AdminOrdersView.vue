<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import {
  listAllOrders,
  getAdminOrderDetail,
  confirmOrder,
  rejectOrder,
  cancelOrder,
  completeOrder,
  reassignOrder,
} from '@/api/orders'
import { createRefund } from '@/api/admin'
import { listAdminStaff } from '@/api/staff'
import { ORDER_STATUS, PAYMENT_CHANNEL, PAYMENT_STATUS, REFUND_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime, yuanToFen } from '@/utils'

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

/* 改派 */
const staffOptions = ref([])
const reassignVisible = ref(false)
const reassignTarget = ref(null)
const reassignStaffId = ref(null)
const reassigning = ref(false)

async function loadStaffOptions() {
  try {
    const data = await listAdminStaff({ page: 1, pageSize: 50 })
    const rows = data?.records ?? data?.list ?? []
    staffOptions.value = rows.filter((staff) => !staff.blockedFlag)
  } catch {
    staffOptions.value = []
  }
}

async function openReassign(row) {
  reassignTarget.value = row
  reassignStaffId.value = null
  if (!staffOptions.value.length) await loadStaffOptions()
  reassignVisible.value = true
}

async function submitReassign() {
  if (!reassignStaffId.value) {
    ElMessage.warning('请选择服务人员')
    return
  }
  reassigning.value = true
  try {
    await reassignOrder(reassignTarget.value.id, reassignStaffId.value)
    ElMessage.success('改派成功，订单回到待确认')
    reassignVisible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    reassigning.value = false
  }
}

/* 退款 */
const refundVisible = ref(false)
const refundTarget = ref(null)
const refundDetail = ref(null)
const refundLoading = ref(false)
const refunding = ref(false)
const refundForm = reactive({ amountYuan: null, reason: '' })

const paidFen = computed(() => (refundDetail.value?.payments ?? [])
  .filter((payment) => payment.status === 'SUCCESS')
  .reduce((sum, payment) => sum + Number(payment.amountFen || 0), 0))

const refundedFen = computed(() => (refundDetail.value?.refunds ?? [])
  .filter((refund) => refund.status === 'SUCCESS')
  .reduce((sum, refund) => sum + Number(refund.amountFen || 0), 0))

const remainingFen = computed(() => Math.max(0, paidFen.value - refundedFen.value))

async function loadRefundDetail() {
  if (!refundTarget.value) return
  refundLoading.value = true
  try {
    refundDetail.value = await getAdminOrderDetail(refundTarget.value.id)
    refundForm.amountYuan = remainingFen.value > 0 ? remainingFen.value / 100 : null
  } catch {
    refundDetail.value = null
  } finally {
    refundLoading.value = false
  }
}

async function openRefund(row) {
  refundTarget.value = row
  refundForm.reason = ''
  refundDetail.value = null
  refundVisible.value = true
  await loadRefundDetail()
}

async function submitRefund() {
  if (!refundForm.amountYuan || refundForm.amountYuan <= 0) {
    ElMessage.warning('请输入退款金额')
    return
  }
  if (!refundForm.reason.trim()) {
    ElMessage.warning('请输入退款原因')
    return
  }
  const amountFen = yuanToFen(refundForm.amountYuan)
  if (amountFen > remainingFen.value) {
    ElMessage.warning('退款金额不能超过可退金额')
    return
  }
  refunding.value = true
  try {
    await createRefund(refundTarget.value.id, { amountFen, reason: refundForm.reason.trim() })
    ElMessage.success('退款已登记')
    refundForm.reason = ''
    await loadRefundDetail()
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    refunding.value = false
  }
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
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING_CONFIRM'">
              <el-button link type="primary" @click="confirm(row)">确认</el-button>
              <el-button link type="danger" @click="reject(row)">拒绝</el-button>
              <el-button link @click="openReassign(row)">改派</el-button>
            </template>
            <template v-else-if="row.status === 'REJECTED'">
              <el-button link @click="openReassign(row)">改派</el-button>
            </template>
            <template v-else-if="row.status === 'CONFIRMED'">
              <el-button link type="warning" @click="cancel(row)">取消</el-button>
              <el-button link @click="openRefund(row)">退款</el-button>
            </template>
            <template v-else-if="row.status === 'IN_SERVICE'">
              <el-button link type="success" @click="complete(row)">完成</el-button>
            </template>
            <template v-else-if="row.status === 'COMPLETED'">
              <span class="muted">已完成不可退款，售后走投诉</span>
            </template>
            <template v-else-if="row.status === 'CANCELLED'">
              <el-button link @click="openRefund(row)">退款记录</el-button>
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

    <el-dialog v-model="reassignVisible" title="订单改派" width="440px">
      <el-form label-width="90px">
        <el-form-item label="订单号">
          <span>{{ reassignTarget?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="当前人员">
          <span>{{ reassignTarget?.staffName || '未指派' }}</span>
        </el-form-item>
        <el-form-item label="新人员">
          <el-select v-model="reassignStaffId" placeholder="请选择服务人员" style="width: 100%">
            <el-option
              v-for="staff in staffOptions"
              :key="staff.id"
              :label="`${staff.name}（${staff.serviceType}，${staff.status}）`"
              :value="staff.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reassignVisible = false">取消</el-button>
        <el-button type="primary" :loading="reassigning" @click="submitReassign">确认改派</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="refundVisible" title="订单退款" width="600px">
      <div v-loading="refundLoading">
        <el-descriptions :column="3" border size="small" class="refund-summary">
          <el-descriptions-item label="已支付">{{ fenToYuan(paidFen) }}</el-descriptions-item>
          <el-descriptions-item label="已退款">{{ fenToYuan(refundedFen) }}</el-descriptions-item>
          <el-descriptions-item label="可退余额">{{ fenToYuan(remainingFen) }}</el-descriptions-item>
        </el-descriptions>

        <el-form label-width="90px" class="refund-form">
          <el-form-item label="退款金额">
            <el-input-number
              v-model="refundForm.amountYuan"
              :min="0.01"
              :max="remainingFen > 0 ? remainingFen / 100 : undefined"
              :precision="2"
              :step="10"
            />
            <span class="muted">元</span>
          </el-form-item>
          <el-form-item label="退款原因">
            <el-input v-model="refundForm.reason" maxlength="200" show-word-limit />
          </el-form-item>
        </el-form>

        <el-table v-if="refundDetail?.refunds?.length" :data="refundDetail.refunds" border size="small">
          <el-table-column prop="refundNo" label="退款单号" min-width="150" />
          <el-table-column label="金额" width="100">
            <template #default="{ row }">{{ fenToYuan(row.amountFen) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="120" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><StatusTag :dict="REFUND_STATUS" :code="row.status" /></template>
          </el-table-column>
        </el-table>
        <p v-else-if="!refundLoading" class="muted">暂无退款记录</p>

        <el-table v-if="refundDetail?.payments?.length" :data="refundDetail.payments" border size="small" class="payment-table">
          <el-table-column prop="paymentNo" label="支付单号" min-width="150" />
          <el-table-column label="渠道" width="90">
            <template #default="{ row }">{{ PAYMENT_CHANNEL[row.channel]?.text || row.channel }}</template>
          </el-table-column>
          <el-table-column label="金额" width="100">
            <template #default="{ row }">{{ fenToYuan(row.amountFen) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }"><StatusTag :dict="PAYMENT_STATUS" :code="row.status" /></template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="refundVisible = false">关闭</el-button>
        <el-button type="primary" :loading="refunding" :disabled="remainingFen <= 0" @click="submitRefund">
          确认退款
        </el-button>
      </template>
    </el-dialog>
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
.refund-summary {
  margin-bottom: 16px;
}
.refund-form {
  margin-bottom: 8px;
}
.payment-table {
  margin-top: 12px;
}
</style>
