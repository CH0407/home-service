<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { useAuthStore } from '@/stores/auth'
import {
  listOrders,
  confirmOrder,
  rejectOrder,
  cancelOrder,
  getCancelQuote,
  completeOrder,
  startOrder,
  createPayment,
  createEvaluation,
} from '@/api/orders'
import { createComplaint } from '@/api/complaints'
import { uploadImage } from '@/api/upload'
import { ORDER_STATUS, PAYMENT_CHANNEL, COMPLAINT_TYPE } from '@/utils/constants'
import { complaintDetailRoute, fenToYuan, formatDateTime } from '@/utils'

/** 订单列表：客户看自己下的单，服务人员看指派给自己的单，操作按钮按角色收敛。 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isStaff = computed(() => auth.role === 'STAFF')
const isCustomer = computed(() => auth.role === 'USER')
/** 服务人员默认接单视角，可通过 ?side=customer 切换到客户视角 */
const staffSide = ref(route.query.side === 'customer' ? 'customer' : 'staff')
const side = computed(() => (isStaff.value ? staffSide.value : 'customer'))
const customerView = computed(() => isCustomer.value || (isStaff.value && staffSide.value === 'customer'))
/** 服务人员接单视角：接单/拒单/开始服务等履约操作仅在该视角下展示 */
const staffView = computed(() => isStaff.value && staffSide.value === 'staff')
const canCreate = computed(() => customerView.value)
const description = computed(() => {
  if (isStaff.value && staffSide.value === 'staff') {
    return '这里只显示指派给你的订单：确认接单后上门服务，完成后系统按 T+1 生成结算明细'
  }
  if (isStaff.value) {
    return '这里显示你作为客户下的订单：支持支付、改约、取消、评价与投诉'
  }
  return '先接单后支付：已确认订单支付成功仍在「已确认」，服务完成后变「已完成」'
})
/** 订单状态筛选值归一化：非法状态按「全部」处理 */
function normalizeStatus(value) {
  return typeof value === 'string' && ORDER_STATUS[value] ? value : ''
}

// 支持工作台带状态直达（如「去支付」跳转 ?status=CONFIRMED）
const initialStatus = normalizeStatus(route.query.status)
const { rows, total, loading, query, load, search, reset, changePage } = useList(
  (params) => listOrders({ ...params, side: side.value }),
  {
    keyword: '',
    status: initialStatus,
    startDate: '',
    endDate: '',
  },
)

function switchSide(next) {
  if (!isStaff.value || next === staffSide.value) return
  router.replace({ path: '/orders', query: next === 'customer' ? { side: 'customer' } : {} })
}

watch(
  () => route.query.side,
  (value) => {
    if (!isStaff.value) return
    const next = value === 'customer' ? 'customer' : 'staff'
    if (next === staffSide.value) return
    staffSide.value = next
    query.page = 1
    load()
  },
)

// 从工作台、侧栏带状态/关键词跳入时同步筛选条件并重查，避免沿用上次残留条件
watch(
  () => [route.query.status, route.query.keyword],
  ([status, keyword]) => {
    const nextStatus = normalizeStatus(status)
    const nextKeyword = typeof keyword === 'string' ? keyword : ''
    if (query.status === nextStatus && query.keyword === nextKeyword) return
    query.status = nextStatus
    query.keyword = nextKeyword
    query.page = 1
    load()
  },
)

async function confirm(row) {
  await confirmOrder(row.id)
  ElMessage.success('已确认接单')
  load()
}

async function reject(row) {
  const { value } = await ElMessageBox.prompt('请填写拒单理由', '拒绝订单', {
    inputPattern: /\S+/,
    inputErrorMessage: '理由不能为空',
  })
  await rejectOrder(row.id, value)
  ElMessage.success('已拒绝该订单')
  load()
}

async function cancel(row) {
  // 先取服务端试算，把取消费与预计退款直接展示给客户，规则由后端统一维护
  let quote = null
  try {
    quote = await getCancelQuote(row.id)
  } catch {
    return
  }
  if (quote && !quote.cancellable) {
    ElMessage.warning(quote.rule)
    return
  }
  const message = quote?.rule
    ? `${quote.rule}。确认取消订单 ${row.orderNo}？`
    : `确认取消订单 ${row.orderNo}？`
  try {
    await ElMessageBox.confirm(message, '取消订单', {
      type: 'warning',
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想',
    })
  } catch {
    return
  }
  await cancelOrder(row.id, { reason: '客户取消' })
  ElMessage.success(quote?.refundableFen > 0
    ? `订单已取消，退款 ${fenToYuan(quote.refundableFen)} 元将原路退回`
    : '订单已取消')
  load()
}

async function complete(row) {
  await completeOrder(row.id)
  ElMessage.success('订单已完成')
  load()
}

/* 开始服务：必须上传 1-3 张现场照片，后端校验通过才进入「服务中」 */
const startVisible = ref(false)
const startTarget = ref(null)
const startPhotos = ref([])
const starting = ref(false)

function openStart(row) {
  startTarget.value = row
  startPhotos.value = []
  startVisible.value = true
}

async function uploadStartPhoto(options) {
  try {
    const result = await uploadImage(options.file)
    startPhotos.value = [...startPhotos.value, result.url].slice(0, 3)
    options.onSuccess?.(result)
  } catch (error) {
    options.onError?.(error)
  }
}

function removeStartPhoto(url) {
  startPhotos.value = startPhotos.value.filter((item) => item !== url)
}

async function submitStart() {
  if (!startPhotos.value.length) {
    ElMessage.warning('开始服务必须上传至少 1 张现场照片')
    return
  }
  starting.value = true
  try {
    await startOrder(startTarget.value.id, startPhotos.value)
    ElMessage.success('已开始服务，订单进入服务中')
    startVisible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    starting.value = false
  }
}

/* 投诉：已完成订单不支持退款，售后走投诉并由客服给出解决方案 */
const complaintVisible = ref(false)
const complaintTarget = ref(null)
const complaintImages = ref([])
const complaining = ref(false)
const complaintForm = reactive({ type: 'SERVICE_QUALITY', description: '' })

function openComplaint(row) {
  complaintTarget.value = row
  complaintImages.value = []
  Object.assign(complaintForm, { type: 'SERVICE_QUALITY', description: '' })
  complaintVisible.value = true
}

async function uploadComplaintImage(options) {
  try {
    const result = await uploadImage(options.file)
    complaintImages.value = [...complaintImages.value, result.url].slice(0, 3)
    options.onSuccess?.(result)
  } catch (error) {
    options.onError?.(error)
  }
}

function removeComplaintImage(url) {
  complaintImages.value = complaintImages.value.filter((item) => item !== url)
}

async function submitComplaint() {
  if (!complaintForm.description.trim()) {
    ElMessage.warning('请填写投诉内容')
    return
  }
  complaining.value = true
  try {
    const complaint = await createComplaint(complaintTarget.value.id, {
      type: complaintForm.type,
      description: complaintForm.description.trim(),
      images: complaintImages.value,
    })
    ElMessage.success('投诉已提交，客服会在 24 小时内联系您')
    complaintVisible.value = false
    // 提交成功直达「我的投诉」并高亮新工单
    if (complaint?.id) {
      router.push(complaintDetailRoute(complaint.id))
    } else {
      load()
    }
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    complaining.value = false
  }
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
    <PageHeader title="订单管理" :description="description">
      <template #actions>
        <el-radio-group v-if="isStaff" :model-value="staffSide" @change="switchSide">
          <el-radio-button value="staff">接单订单</el-radio-button>
          <el-radio-button value="customer">我的订单</el-radio-button>
        </el-radio-group>
        <el-button v-if="canCreate" type="primary" @click="router.push('/orders/new')">新建订单</el-button>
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
        <template #empty>
          <el-empty :description="customerView ? '暂无订单' : '暂无指派订单'">
            <el-button v-if="customerView" type="primary" @click="router.push('/orders/new')">新建订单</el-button>
          </el-empty>
        </template>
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
        <el-table-column label="退款" width="100">
          <template #default="{ row }">{{ row.refundedFen > 0 ? fenToYuan(row.refundedFen) : '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="ORDER_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="350">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/orders/${row.id}`)">详情</el-button>
            <el-button
              v-if="customerView && ['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)"
              link
              type="primary"
              @click="router.push(`/orders/${row.id}/edit`)"
            >
              改约
            </el-button>
            <el-button v-if="staffView && row.status === 'PENDING_CONFIRM'" link @click="confirm(row)">确认接单</el-button>
            <el-button v-if="staffView && row.status === 'PENDING_CONFIRM'" link type="danger" @click="reject(row)">拒单</el-button>
            <el-button v-if="customerView && row.status === 'CONFIRMED'" link @click="openPay(row)">支付</el-button>
            <el-button v-if="staffView && row.status === 'CONFIRMED'" link type="primary" @click="openStart(row)">
              开始服务
            </el-button>
            <el-button
              v-if="row.status === 'IN_SERVICE' && (customerView || staffView)"
              link
              type="success"
              @click="complete(row)"
            >
              完成
            </el-button>
            <el-button v-if="customerView && row.status === 'COMPLETED'" link type="primary" @click="openEval(row)">评价</el-button>
            <el-button
              v-if="customerView && ['COMPLETED', 'CANCELLED'].includes(row.status)"
              link
              type="danger"
              @click="openComplaint(row)"
            >
              投诉
            </el-button>
            <el-button
              v-if="customerView && ['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)"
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

    <el-dialog v-model="payVisible" title="订单支付" width="min(420px, 92vw)">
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

    <el-dialog v-model="evalVisible" title="服务评价" width="min(480px, 92vw)">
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

    <el-dialog v-model="startVisible" title="开始服务" width="min(480px, 92vw)">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="开始服务必须上传 1-3 张现场照片，上传成功后才能进入「服务中」。"
      />
      <div class="uploader">
        <div v-for="url in startPhotos" :key="url" class="uploader__item">
          <img :src="url" alt="现场照片" />
          <el-button link type="danger" size="small" @click="removeStartPhoto(url)">删除</el-button>
        </div>
        <el-upload
          v-if="startPhotos.length < 3"
          :show-file-list="false"
          :http-request="uploadStartPhoto"
          accept="image/jpeg,image/png,image/webp"
        >
          <el-button>上传照片</el-button>
        </el-upload>
      </div>
      <p class="muted">已上传 {{ startPhotos.length }} / 3 张</p>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="starting" @click="submitStart">确认开始服务</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="complaintVisible" title="服务投诉" width="min(520px, 92vw)">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="已完成订单不支持退款；提交投诉后由客服给出解决方案，补偿方式为线上现金红包或优惠券。"
      />
      <el-form label-width="90px" class="complaint-form">
        <el-form-item label="订单号">
          <span>{{ complaintTarget?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="投诉类型">
          <el-select v-model="complaintForm.type" style="width: 100%">
            <el-option v-for="(label, code) in COMPLAINT_TYPE" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="投诉内容">
          <el-input
            v-model="complaintForm.description"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="请描述遇到的问题，便于客服核实处理"
          />
        </el-form-item>
        <el-form-item label="证据图片">
          <div class="uploader">
            <div v-for="url in complaintImages" :key="url" class="uploader__item">
              <img :src="url" alt="证据图片" />
              <el-button link type="danger" size="small" @click="removeComplaintImage(url)">删除</el-button>
            </div>
            <el-upload
              v-if="complaintImages.length < 3"
              :show-file-list="false"
              :http-request="uploadComplaintImage"
              accept="image/jpeg,image/png,image/webp"
            >
              <el-button>上传图片</el-button>
            </el-upload>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="complaintVisible = false">取消</el-button>
        <el-button type="primary" :loading="complaining" @click="submitComplaint">提交投诉</el-button>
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

.uploader {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-top: 12px;
}

.uploader__item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.uploader__item img {
  width: 84px;
  height: 84px;
  object-fit: cover;
  border-radius: 10px;
  border: 1px solid #e5e7eb;
}

.complaint-form {
  margin-top: 12px;
}

.muted {
  color: var(--hs-text-muted);
  margin: 10px 0 0;
}
</style>
