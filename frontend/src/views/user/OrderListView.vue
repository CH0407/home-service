<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import {
  listOrders,
  confirmOrder,
  cancelOrder,
  completeOrder,
  createPayment,
  createEvaluation,
} from '@/api/orders'
import { ORDER_STATUS, PAYMENT_CHANNEL } from '@/utils/constants'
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

const payVisible = ref(false)
const payTarget = ref(null)
const payChannel = ref('MOCK')
const paying = ref(false)

function openPay(row) {
  payTarget.value = row
  payChannel.value = 'MOCK'
  payVisible.value = true
}

async function submitPay() {
  if (!payTarget.value) return
  paying.value = true
  try {
    const payment = await createPayment(payTarget.value.id, payChannel.value)
    ElMessage.success(payment?.status === 'SUCCESS' ? '支付成功' : '支付已创建，请等待渠道结果')
    payVisible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    paying.value = false
  }
}

const evalVisible = ref(false)
const evalTarget = ref(null)
const evaluating = ref(false)
const evalForm = reactive({ rating: 5, content: '', anonymous: false })

function openEval(row) {
  evalTarget.value = row
  Object.assign(evalForm, { rating: 5, content: '', anonymous: false })
  evalVisible.value = true
}

async function submitEval() {
  if (!evalTarget.value) return
  evaluating.value = true
  try {
    await createEvaluation(evalTarget.value.id, {
      rating: evalForm.rating,
      content: evalForm.content || null,
      anonymous: evalForm.anonymous,
    })
    ElMessage.success('评价已提交')
    evalVisible.value = false
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    evaluating.value = false
  }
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
        <el-table-column prop="contactName" label="客户" width="100" />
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
            <el-button
              v-if="['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)"
              link
              type="primary"
              @click="router.push(`/orders/${row.id}/edit`)"
            >
              改约
            </el-button>
            <el-button v-if="row.status === 'PENDING_CONFIRM'" link @click="confirm(row)">确认</el-button>
            <el-button v-if="row.status === 'CONFIRMED'" link @click="openPay(row)">支付</el-button>
            <el-button v-if="row.status === 'CONFIRMED'" link @click="complete(row)">完成</el-button>
            <el-button v-if="row.status === 'COMPLETED'" link type="primary" @click="openEval(row)">评价</el-button>
            <el-button
              v-if="['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)"
              link
              type="warning"
              @click="cancel(row)"
            >
              取消
            </el-button>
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

    <el-dialog v-model="payVisible" title="订单支付" width="420px">
      <el-form label-width="80px">
        <el-form-item label="订单号">
          <span>{{ payTarget?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="应付金额">
          <span>{{ fenToYuan(payTarget?.totalAmountFen) }}</span>
        </el-form-item>
        <el-form-item label="支付渠道">
          <el-select v-model="payChannel" style="width: 100%">
            <el-option
              v-for="(v, k) in PAYMENT_CHANNEL"
              :key="k"
              :label="v.text"
              :value="k"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="submitPay">确认支付</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="evalVisible" title="服务评价" width="480px">
      <el-form label-width="80px">
        <el-form-item label="评分">
          <el-rate v-model="evalForm.rating" show-score />
        </el-form-item>
        <el-form-item label="评价内容">
          <el-input
            v-model="evalForm.content"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请描述本次服务体验"
          />
        </el-form-item>
        <el-form-item label="匿名评价">
          <el-switch v-model="evalForm.anonymous" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="evalVisible = false">取消</el-button>
        <el-button type="primary" :loading="evaluating" @click="submitEval">提交评价</el-button>
      </template>
    </el-dialog>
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
