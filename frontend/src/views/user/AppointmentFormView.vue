<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createAppointment, getAppointment, updateAppointment } from '@/api/appointments'
import { listItems } from '@/api/catalog'
import { APPOINTMENT_STATUS, TIME_SLOTS } from '@/utils/constants'

/** 预约表单：对应旧版 appointment/form.html 的三段式表单 */
const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)
const items = ref([])

const id = computed(() => route.params.id)
const isEdit = computed(() => Boolean(id.value))

const form = reactive({
  itemId: null,
  serviceDate: '',
  timeSlot: TIME_SLOTS[0],
  status: 'PENDING_CONFIRM',
  customerName: '',
  customerPhone: '',
  address: '',
  note: '',
})

const rules = {
  itemId: [{ required: true, message: '请选择服务项目', trigger: 'change' }],
  serviceDate: [{ required: true, message: '请选择预约日期', trigger: 'change' }],
  timeSlot: [{ required: true, message: '请选择时段', trigger: 'change' }],
  customerName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  customerPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  address: [{ required: true, message: '请输入上门地址', trigger: 'blur' }],
}

async function loadOptions() {
  try {
    const page = await listItems({ page: 1, pageSize: 100, status: 'ON_SALE' })
    items.value = page?.records ?? page?.list ?? []
  } catch {
    // 空选项
  }
}

async function loadEntity() {
  if (!isEdit.value) return
  loading.value = true
  try {
    const data = await getAppointment(id.value)
    Object.assign(form, {
      itemId: data.itemId,
      serviceDate: data.serviceDate,
      timeSlot: data.timeSlot,
      status: data.status,
      customerName: data.customerName,
      customerPhone: data.customerPhone,
      address: data.address,
      note: data.note,
    })
  } catch {
    ElMessage.error('加载预约失败')
  } finally {
    loading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    itemId: form.itemId,
    serviceDate: form.serviceDate,
    timeSlot: form.timeSlot,
    status: form.status,
    customerName: form.customerName.trim(),
    customerPhone: form.customerPhone.trim(),
    address: form.address.trim(),
    note: form.note,
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateAppointment(id.value, payload)
      ElMessage.success('保存成功')
      router.push('/appointments')
    } else {
      const created = await createAppointment(payload)
      ElMessage.success('预约成功')
      router.push(`/appointments/${created?.id ?? 'new'}/success`)
    }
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
    <PageHeader :title="isEdit ? '编辑预约' : '新增预约'" description="三段式：服务信息 / 上门信息 / 补充说明">
      <template #actions>
        <el-button @click="router.push('/appointments')">返回列表</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="form">
        <p class="section-title">01 服务信息</p>
        <el-form-item label="服务项目" prop="itemId">
          <el-select v-model="form.itemId" placeholder="请选择项目" style="width: 100%">
            <el-option v-for="item in items" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="预约日期" prop="serviceDate">
          <el-date-picker v-model="form.serviceDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="时间段" prop="timeSlot">
          <el-select v-model="form.timeSlot" style="width: 100%">
            <el-option v-for="slot in TIME_SLOTS" :key="slot" :label="slot" :value="slot" />
          </el-select>
        </el-form-item>
        <el-form-item label="预约状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option v-for="(v, k) in APPOINTMENT_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>

        <p class="section-title">02 上门信息</p>
        <el-form-item label="联系人" prop="customerName">
          <el-input v-model="form.customerName" maxlength="50" />
        </el-form-item>
        <el-form-item label="联系电话" prop="customerPhone">
          <el-input v-model="form.customerPhone" maxlength="11" />
        </el-form-item>
        <el-form-item label="上门地址" prop="address">
          <el-input v-model="form.address" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>

        <p class="section-title">03 补充说明</p>
        <el-form-item label="备注">
          <el-input v-model="form.note" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">提交预约</el-button>
          <el-button @click="router.push('/appointments')">取消</el-button>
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
  max-width: 660px;
}

.section-title {
  margin: 6px 0 14px;
  font-size: 13px;
  font-weight: 600;
  color: var(--hs-primary);
  letter-spacing: 0.06em;
}
</style>
