<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createOrder, getOrder, rescheduleOrder } from '@/api/orders'
import { listItems } from '@/api/catalog'
import { listStaff } from '@/api/staff'
import { fenToYuan } from '@/utils/format'

/** 订单表单：对应旧版 order/form.html（含内联 calcAmount 实时金额） */
const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const items = ref([])
const staffList = ref([])

const id = computed(() => route.params.id)
const isEdit = computed(() => Boolean(id.value))

const form = reactive({
  customerName: '',
  customerPhone: '',
  itemId: null,
  staffId: null,
  serviceStartAt: '',
  quantity: 1,
  address: '',
  remark: '',
})

const selectedItem = computed(() => items.value.find((item) => item.id === form.itemId))
const totalFen = computed(() => (selectedItem.value?.priceFen || 0) * (form.quantity || 0))

const rules = {
  customerName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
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
)

async function loadOptions() {
  try {
    const [itemPage, staffPage] = await Promise.all([
      listItems({ page: 1, pageSize: 100, status: 'ON_SALE' }),
      listStaff({ page: 1, pageSize: 100 }),
    ])
    items.value = itemPage?.records ?? itemPage?.list ?? []
    staffList.value = staffPage?.records ?? staffPage?.list ?? []
  } catch {
    // 选项加载失败时表单仍可手工填写
  }
}

async function loadEntity() {
  if (!isEdit.value) return
  loading.value = true
  try {
    const data = await getOrder(id.value)
    Object.assign(form, {
      customerName: data.contactName,
      customerPhone: data.contactPhone,
      itemId: data.itemId,
      staffId: data.staffId,
      serviceStartAt: data.serviceStartAt,
      quantity: data.quantity,
      address: data.addressText,
      remark: data.remark,
    })
  } catch {
    ElMessage.error('加载订单失败')
  } finally {
    loading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    itemId: form.itemId,
    staffId: form.staffId,
    contactName: form.customerName.trim(),
    contactPhone: form.customerPhone.trim(),
    addressText: form.address.trim(),
    serviceStartAt: form.serviceStartAt,
    quantity: form.quantity,
    remark: form.remark,
  }

  saving.value = true
  try {
    if (isEdit.value) {
      // 编辑只允许改约时间：金额与项目快照不随编辑变化
      await rescheduleOrder(id.value, form.serviceStartAt)
    } else {
      await createOrder(payload)
    }
    ElMessage.success('保存成功')
    router.push('/orders')
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadOptions()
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
        <el-form-item label="联系人" prop="customerName">
          <el-input v-model="form.customerName" maxlength="50" />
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
          <el-select v-model="form.staffId" placeholder="可稍后由管理员派单" clearable style="width: 100%">
            <el-option v-for="s in staffList" :key="s.id" :label="`${s.name}（${s.serviceType}）`" :value="s.id" />
          </el-select>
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
        <el-form-item label="数量">
          <el-input-number v-model="form.quantity" :min="1" :max="99" />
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
          <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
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
</style>
