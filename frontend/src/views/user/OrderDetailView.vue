<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  getOrder,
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
import { ORDER_STATUS, COMPLAINT_TYPE } from '@/utils/constants'
import { complaintDetailRoute, fenToYuan, formatDateTime } from '@/utils'

/** 订单详情：承载通知、预约转订单与列表的深链定位，按归属与状态收敛操作 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const isStaff = computed(() => auth.role === 'STAFF')
const orderId = computed(() => route.params.id)

const loading = ref(false)
const order = ref(null)
const notFound = ref(false)

/** 当前账号是否为该订单的客户本人（服务人员以客户身份下单时同样适用） */
const isOwner = computed(() => Boolean(order.value) && auth.user?.id === order.value.userId)
const customerActs = computed(() => isOwner.value)
const staffActs = computed(() => isStaff.value && Boolean(order.value) && !isOwner.value)
const backPath = computed(() => (isStaff.value && isOwner.value ? '/orders?side=customer' : '/orders'))
const hasActions = computed(() => {
  const status = order.value?.status
  if (!status) return false
  if (customerActs.value) return ['PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE', 'COMPLETED', 'CANCELLED'].includes(status)
  if (staffActs.value) return ['PENDING_CONFIRM', 'CONFIRMED', 'IN_SERVICE'].includes(status)
  return false
})

async function load() {
  loading.value = true
  notFound.value = false
  try {
    order.value = await getOrder(orderId.value)
  } catch {
    order.value = null
    notFound.value = true
  } finally {
    loading.value = false
  }
}

/* ---------------- 接单履约 ---------------- */
async function handleConfirm() {
  await confirmOrder(order.value.id)
  ElMessage.success('已确认接单')
  load()
}

async function handleReject() {
  const { value } = await ElMessageBox.prompt('请填写拒单理由', '拒绝订单', {
    inputPattern: /\S+/,
    inputErrorMessage: '理由不能为空',
  })
  await rejectOrder(order.value.id, value)
  ElMessage.success('已拒绝该订单')
  load()
}

const startVisible = ref(false)
const startPhotos = ref([])
const starting = ref(false)

function openStart() {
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
    await startOrder(order.value.id, startPhotos.value)
    ElMessage.success('已开始服务，订单进入服务中')
    startVisible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    starting.value = false
  }
}

/* ---------------- 客户操作 ---------------- */
async function handleCancel() {
  let quote = null
  try {
    quote = await getCancelQuote(order.value.id)
  } catch {
    return
  }
  if (quote && !quote.cancellable) {
    ElMessage.warning(quote.rule)
    return
  }
  const message = quote?.rule
    ? `${quote.rule}。确认取消订单 ${order.value.orderNo}？`
    : `确认取消订单 ${order.value.orderNo}？`
  try {
    await ElMessageBox.confirm(message, '取消订单', {
      type: 'warning',
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想',
    })
  } catch {
    return
  }
  await cancelOrder(order.value.id, { reason: '客户取消' })
  ElMessage.success(quote?.refundableFen > 0
    ? `订单已取消，测试退款 ${fenToYuan(quote.refundableFen)} 元已记录`
    : '订单已取消')
  load()
}

async function handleComplete() {
  try {
    await ElMessageBox.confirm('确认本次服务已完成？', '确认完成', { type: 'info' })
  } catch {
    return
  }
  await completeOrder(order.value.id)
  ElMessage.success('订单已完成')
  load()
}

const payVisible = ref(false)
const payChannel = ref('MOCK')
const paying = ref(false)

function openPay() {
  payChannel.value = 'MOCK'
  payVisible.value = true
}

async function submitPay() {
  paying.value = true
  try {
    const payment = await createPayment(order.value.id, payChannel.value)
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
const evaluating = ref(false)
const evalForm = reactive({ rating: 5, content: '', anonymous: false })

function openEval() {
  Object.assign(evalForm, { rating: 5, content: '', anonymous: false })
  evalVisible.value = true
}

async function submitEval() {
  evaluating.value = true
  try {
    await createEvaluation(order.value.id, {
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

const complaintVisible = ref(false)
const complaintImages = ref([])
const complaining = ref(false)
const complaintForm = reactive({ type: 'SERVICE_QUALITY', description: '' })

function openComplaint() {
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
    const complaint = await createComplaint(order.value.id, {
      type: complaintForm.type,
      description: complaintForm.description.trim(),
      images: complaintImages.value,
    })
    ElMessage.success('投诉已提交，客服会在 24 小时内联系您')
    complaintVisible.value = false
    // 提交成功直达「我的投诉」并高亮新工单
    if (complaint?.id) {
      router.push(complaintDetailRoute(complaint.id))
    }
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    complaining.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="订单详情" :description="order ? `订单号 ${order.orderNo}` : '查看订单信息与服务进度'">
      <template #actions>
        <el-button @click="router.push(backPath)">返回订单列表</el-button>
      </template>
    </PageHeader>

    <el-card v-if="notFound" shadow="never" class="card">
      <el-empty description="订单不存在或无权查看">
        <el-button type="primary" @click="router.push(backPath)">返回订单列表</el-button>
      </el-empty>
    </el-card>

    <template v-else-if="order">
      <el-card shadow="never" class="card">
        <template #header>
          <div class="card__head">
            <span>订单信息</span>
            <StatusTag :dict="ORDER_STATUS" :code="order.status" />
          </div>
        </template>

        <div v-if="hasActions" class="actions">
          <template v-if="customerActs">
            <el-button
              v-if="['PENDING_CONFIRM', 'CONFIRMED'].includes(order.status)"
              @click="router.push(`/orders/${order.id}/edit`)"
            >
              改约
            </el-button>
            <el-button v-if="order.status === 'CONFIRMED' && !order.paid" type="primary" @click="openPay">支付</el-button>
            <el-button v-if="order.status === 'COMPLETION_PENDING'" type="success" @click="handleComplete">确认完成</el-button>
            <el-button v-if="order.status === 'COMPLETED'" type="primary" @click="openEval">评价</el-button>
            <el-button
              v-if="['CONFIRMED', 'IN_SERVICE', 'COMPLETED', 'CANCELLED'].includes(order.status)"
              type="danger"
              plain
              @click="openComplaint"
            >
              投诉
            </el-button>
            <el-button
              v-if="['PENDING_CONFIRM', 'CONFIRMED'].includes(order.status)"
              type="warning"
              plain
              @click="handleCancel"
            >
              取消订单
            </el-button>
          </template>
          <template v-else-if="staffActs">
            <el-button v-if="order.status === 'PENDING_CONFIRM'" type="primary" @click="handleConfirm">确认接单</el-button>
            <el-button v-if="order.status === 'PENDING_CONFIRM'" type="danger" plain @click="handleReject">拒单</el-button>
            <el-button v-if="order.status === 'CONFIRMED' && order.paid" type="primary" @click="openStart">开始服务</el-button>
            <el-button v-if="order.status === 'IN_SERVICE'" type="success" @click="handleComplete">提交完成</el-button>
          </template>
        </div>

        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="订单状态">
            <StatusTag :dict="ORDER_STATUS" :code="order.status" />
          </el-descriptions-item>
          <el-descriptions-item label="服务项目">{{ order.itemNameSnapshot }}</el-descriptions-item>
          <el-descriptions-item label="服务人员">{{ order.staffName || '待分配' }}</el-descriptions-item>
          <el-descriptions-item v-if="order.staffPhone" label="服务人员电话">
            <a :href="`tel:${order.staffPhone}`">{{ order.staffPhone }}</a>
          </el-descriptions-item>
          <el-descriptions-item label="联系人">{{ order.contactName }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ order.contactPhone }}</el-descriptions-item>
          <el-descriptions-item label="上门时间">{{ formatDateTime(order.serviceStartAt) }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ formatDateTime(order.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="上门地址" :span="2">{{ order.addressText }}</el-descriptions-item>
          <el-descriptions-item label="单价">{{ fenToYuan(order.unitPriceFen) }}</el-descriptions-item>
          <el-descriptions-item label="数量">{{ order.quantity }}</el-descriptions-item>
          <el-descriptions-item label="订单金额">{{ fenToYuan(order.totalAmountFen) }}</el-descriptions-item>
          <el-descriptions-item label="已退款">{{ order.refundedFen > 0 ? fenToYuan(order.refundedFen) : '—' }}</el-descriptions-item>
          <el-descriptions-item v-if="order.acceptedAt" label="接单时间">
            {{ formatDateTime(order.acceptedAt) }}
          </el-descriptions-item>
          <el-descriptions-item v-if="order.startedAt" label="开始服务时间">
            {{ formatDateTime(order.startedAt) }}
          </el-descriptions-item>
          <el-descriptions-item v-if="order.completedAt" label="完成时间">
            {{ formatDateTime(order.completedAt) }}
          </el-descriptions-item>
          <el-descriptions-item v-if="order.cancelledAt" label="取消时间">
            {{ formatDateTime(order.cancelledAt) }}
          </el-descriptions-item>
          <el-descriptions-item v-if="order.cancelReason" label="取消原因" :span="2">
            {{ order.cancelReason }}
          </el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ order.remark || '—' }}</el-descriptions-item>
          <el-descriptions-item v-if="order.servicePhotos?.length" label="现场照片" :span="2">
            <div class="photos">
              <el-image
                v-for="url in order.servicePhotos"
                :key="url"
                :src="url"
                :preview-src-list="order.servicePhotos"
                fit="cover"
                class="photos__item"
              />
            </div>
          </el-descriptions-item>
        </el-descriptions>
      </el-card>
    </template>

    <el-dialog v-model="payVisible" title="订单支付" width="min(420px, 92vw)">
      <el-form label-width="80px">
        <el-form-item label="订单号">
          <span>{{ order?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="应付金额">
          <span>{{ fenToYuan(order?.totalAmountFen) }}</span>
        </el-form-item>
        <el-form-item label="支付渠道">
          <el-tag type="warning" effect="plain">测试支付（MOCK）</el-tag>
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
        title="已支付订单在待服务、服务中及完成后 7 天内可提交工单；客服将在 24 小时内首次响应。"
      />
      <el-form label-width="90px" class="complaint-form">
        <el-form-item label="订单号">
          <span>{{ order?.orderNo }}</span>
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
  margin-bottom: 14px;
}

.card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.photos {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.photos__item {
  width: 92px;
  height: 92px;
  border-radius: 10px;
  border: 1px solid #e5e7eb;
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
