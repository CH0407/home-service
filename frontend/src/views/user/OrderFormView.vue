<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import { useAddressDraft } from '@/composables/useAddressDraft'
import { createOrder, getOrder, rescheduleOrder } from '@/api/orders'
import { listAddresses } from '@/api/addresses'
import { listItems } from '@/api/catalog'
import { listStaff } from '@/api/staff'
import { listStaffSlots } from '@/api/schedule'
import { parsePositiveId } from '@/utils'
import { fenToYuan } from '@/utils/format'

/** 订单表单：对应旧版 order/form.html（含内联 calcAmount 实时金额） */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const items = ref([])
const staffList = ref([])
const addresses = ref([])

const id = computed(() => route.params.id)
const isEdit = computed(() => Boolean(id.value))

const form = reactive({
  contactName: '',
  customerPhone: '',
  itemId: null,
  staffId: null,
  serviceStartAt: '',
  quantity: 1,
  address: '',
  addressId: null,
  remark: '',
})

/** 从地址簿选择后自动填充联系人、电话与上门地址，并携带 addressId 关联 */
function applyAddress(id) {
  const address = addresses.value.find((item) => item.id === id)
  if (!address) return
  form.contactName = address.contactName
  form.customerPhone = address.contactPhone
  form.address = `${address.region} ${address.detail}`.trim()
}

const selectedItem = computed(() => items.value.find((item) => item.id === form.itemId))
const totalFen = computed(() => (selectedItem.value?.priceFen || 0) * (form.quantity || 0))
const selectedStaff = computed(() => staffList.value.find((staff) => staff.id === form.staffId))

/** 按时段选人：选定人员与日期后，从后端拉取该人员当天可约时段。 */
const slotDate = ref('')
const slots = ref([])
const slotsLoading = ref(false)
const initializing = ref(false)
const availableSlots = computed(() => slots.value.filter((slot) => slot.available))

/** C-11 地址簿往返：跳转前保存未提交表单，返回本页时恢复 */
const { clear: clearDraft, goAddresses: goAddressesWithDraft, take: takeDraft } =
  useAddressDraft('hs.orderForm.draft')

function restoreDraft() {
  if (isEdit.value) return
  const draft = takeDraft()
  if (!draft) return
  Object.assign(form, {
    contactName: draft.contactName ?? '',
    customerPhone: draft.customerPhone ?? '',
    itemId: draft.itemId ?? null,
    staffId: draft.staffId ?? null,
    serviceStartAt: draft.serviceStartAt ?? '',
    quantity: draft.quantity ?? 1,
    address: draft.address ?? '',
    addressId: draft.addressId ?? null,
    remark: draft.remark ?? '',
  })
  if (draft.slotDate) slotDate.value = draft.slotDate
}

function goAddresses() {
  if (isEdit.value) return
  goAddressesWithDraft({ ...form, slotDate: slotDate.value })
}

function toApiTime(value) {
  return typeof value === 'string' ? value.replace(' ', 'T') : value
}

const pad = (value) => String(value).padStart(2, '0')

function localDate(offset = 1) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function disabledDate(date) {
  return date.getTime() < new Date(new Date().toDateString()).getTime()
}

function slotLabel(slot) {
  const start = toApiTime(slot.startAt).slice(11, 16)
  const end = toApiTime(slot.endAt).slice(11, 16)
  return `${start} - ${end}`
}

async function loadSlots() {
  if (!form.staffId || !slotDate.value) {
    slots.value = []
    return
  }
  slotsLoading.value = true
  try {
    const data = await listStaffSlots(form.staffId, {
      date: slotDate.value,
      itemId: form.itemId,
      quantity: form.quantity,
    })
    slots.value = Array.isArray(data) ? data : []
  } catch {
    slots.value = []
  } finally {
    slotsLoading.value = false
  }
}

watch(() => form.staffId, () => {
  if (initializing.value) return
  form.serviceStartAt = ''
  if (!slotDate.value) slotDate.value = localDate(1)
  loadSlots()
})
watch(slotDate, loadSlots)
watch(() => form.itemId, loadSlots)
watch(() => form.quantity, () => {
  if (form.staffId) loadSlots()
})

const rules = {
  contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  customerPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  itemId: [{ required: true, message: '请选择服务项目', trigger: 'change' }],
  serviceStartAt: [{ required: true, message: '请选择上门时间', trigger: 'change' }],
  address: [{ required: true, message: '请输入上门地址', trigger: 'blur' }],
}

watch(
  () => route.query.itemId,
  (value) => {
    if (value && !isEdit.value) form.itemId = Number(value)
  },
  { immediate: true },
)

// B-06：从人员详情「选 TA 下单」进入时预选上门人员
watch(
  () => route.query.staffId,
  (value) => {
    const staffId = parsePositiveId(value)
    if (!isEdit.value && staffId) form.staffId = staffId
  },
  { immediate: true },
)

async function loadOptions() {
  try {
    const [itemPage, staffPage, addressList] = await Promise.all([
      listItems({ page: 1, pageSize: 50, status: 'ON_SALE' }),
      listStaff({ page: 1, pageSize: 50 }),
      listAddresses().catch(() => []),
    ])
    items.value = itemPage?.records ?? itemPage?.list ?? []
    staffList.value = staffPage?.records ?? staffPage?.list ?? []
    addresses.value = Array.isArray(addressList) ? addressList : []
  } catch {
    // 选项加载失败时表单仍可手工填写
  }
}

async function loadEntity() {
  if (!isEdit.value) return
  loading.value = true
  initializing.value = true
  try {
    const data = await getOrder(id.value)
    Object.assign(form, {
      contactName: data.contactName,
      customerPhone: data.contactPhone,
      itemId: data.itemId,
      staffId: data.staffId,
      serviceStartAt: data.serviceStartAt,
      quantity: data.quantity,
      address: data.addressText,
      remark: data.remark,
    })
    slotDate.value = (data.serviceStartAt || '').slice(0, 10)
    await nextTick()
  } catch {
    ElMessage.error('加载订单失败')
  } finally {
    initializing.value = false
    loading.value = false
    await loadSlots()
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    itemId: form.itemId,
    staffId: form.staffId,
    contactName: form.contactName.trim(),
    contactPhone: form.customerPhone.trim(),
    addressText: form.address.trim(),
    addressId: form.addressId || null,
    serviceStartAt: form.serviceStartAt,
    quantity: form.quantity,
    remark: form.remark,
  }

  saving.value = true
  try {
    let created = null
    if (isEdit.value) {
      // 编辑只允许改约时间：金额与项目快照不随编辑变化
      await rescheduleOrder(id.value, form.serviceStartAt)
    } else {
      created = await createOrder(payload)
    }
    ElMessage.success('保存成功')
    clearDraft()
    if (!isEdit.value && created?.id) {
      // 新建成功直达订单详情，便于继续支付或查看进度
      router.push(`/orders/${created.id}`)
    } else if (auth.role === 'STAFF') {
      // 服务人员下单/改约属于客户视角操作，回到客户视角订单列表
      router.push({ path: '/orders', query: { side: 'customer' } })
    } else {
      router.push('/orders')
    }
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  restoreDraft()
  await loadEntity()
})
</script>

<template>
  <div v-loading="loading">
    <PageHeader :title="isEdit ? '编辑订单' : '新建订单'" description="下单后进入「待确认」，由人员或管理员接单">
      <template #actions>
        <el-button @click="router.push('/orders')">返回列表</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="form">
        <el-form-item v-if="!isEdit" label="地址簿">
          <div class="address-pick">
            <el-select
              v-model="form.addressId"
              placeholder="选择已保存地址自动填充（可选）"
              clearable
              style="width: 100%"
              @change="applyAddress"
            >
              <el-option
                v-for="addr in addresses"
                :key="addr.id"
                :label="`${addr.contactName} ${addr.contactPhone} ${addr.region} ${addr.detail}`"
                :value="addr.id"
              />
            </el-select>
            <el-button link type="primary" @click="goAddresses">管理地址簿</el-button>
          </div>
        </el-form-item>
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" maxlength="50" />
        </el-form-item>
        <el-form-item label="联系电话" prop="customerPhone">
          <el-input v-model="form.customerPhone" maxlength="11" />
        </el-form-item>
        <el-form-item label="服务项目" prop="itemId">
          <el-select v-model="form.itemId" placeholder="请选择项目" :disabled="isEdit" style="width: 100%">
            <el-option
              v-for="item in items"
              :key="item.id"
              :label="`${item.name}（${fenToYuan(item.priceFen)}/${item.unit}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="上门人员">
          <el-select v-model="form.staffId" placeholder="不选则由管理员派单" clearable style="width: 100%">
            <el-option v-for="s in staffList" :key="s.id" :label="`${s.name}（${s.serviceType}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <template v-if="form.staffId">
          <el-form-item label="预约日期">
            <el-date-picker
              v-model="slotDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
              :disabled-date="disabledDate"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item v-if="slotsLoading || availableSlots.length" label="可约时段" prop="serviceStartAt">
            <el-select v-model="form.serviceStartAt" placeholder="请选择时段" :loading="slotsLoading" style="width: 100%">
              <el-option v-for="slot in availableSlots" :key="slot.startAt" :label="slotLabel(slot)" :value="toApiTime(slot.startAt)" />
            </el-select>
          </el-form-item>
          <template v-else>
            <el-form-item>
              <el-alert
                type="info"
                :closable="false"
                show-icon
                title="该人员当天暂无排班，可更换日期或直接填写上门时间由管理员协调"
              />
            </el-form-item>
            <el-form-item label="上门时间" prop="serviceStartAt">
              <el-date-picker
                v-model="form.serviceStartAt"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                placeholder="选择上门时间"
                style="width: 100%"
              />
            </el-form-item>
          </template>
        </template>
        <el-form-item v-else label="上门时间" prop="serviceStartAt">
          <el-date-picker
            v-model="form.serviceStartAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择上门时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="数量">
          <el-input-number
            v-model="form.quantity"
            :min="selectedItem?.minQuantity || 1"
            :max="selectedItem?.maxQuantity || 5"
            :disabled="selectedItem?.pricingType === 'QUOTE'"
          />
          <span v-if="selectedItem?.pricingType === 'QUOTE'" class="muted">
            该项目需先询价，当前不能直接下单
          </span>
        </el-form-item>
        <el-form-item label="上门地址" prop="address">
          <el-input v-model="form.address" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="应付金额">
          <span class="amount">{{ fenToYuan(totalFen) }}</span>
          <span class="muted">（单价 × 数量，提交时以分为单位落库）</span>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" :disabled="selectedItem?.pricingType === 'QUOTE'" @click="submit">保存</el-button>
          <el-button @click="router.push('/orders')">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.form {
  max-width: 680px;
}

.amount {
  font-size: 18px;
  font-weight: 700;
  color: #dc2626;
}

.muted {
  margin-left: 8px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.address-pick {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}
</style>
