<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createStaff, getAdminStaff, updateStaff } from '@/api/staff'
import { GENDERS, SERVICE_TYPES, STAFF_STATUS } from '@/utils/constants'

/** 服务人员表单：对应旧版 staff/form.html（新增/编辑双模式） */
const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)

const id = computed(() => route.params.id)
const isEdit = computed(() => Boolean(id.value))

const form = reactive({
  userId: null,
  name: '',
  gender: '女',
  phone: '',
  serviceType: '',
  yearsOfExperience: null,
  status: 'IDLE',
  remark: '',
})

const rules = {
  userId: [{ required: true, message: '请输入关联账号 ID', trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  serviceType: [{ required: true, message: '请选择服务类型', trigger: 'change' }],
}

async function load() {
  if (!isEdit.value) return
  loading.value = true
  try {
    const data = await getAdminStaff(id.value)
    Object.assign(form, {
      userId: data.userId,
      name: data.name,
      gender: data.gender === 'MALE' ? '男' : data.gender === 'FEMALE' ? '女' : '未知',
      phone: data.phone,
      serviceType: data.serviceType,
      yearsOfExperience: data.yearsOfExperience,
      status: data.status,
      remark: data.intro,
    })
  } catch {
    ElMessage.error('加载人员失败')
  } finally {
    loading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    userId: form.userId,
    name: form.name.trim(),
    gender: form.gender === '男' ? 'MALE' : form.gender === '女' ? 'FEMALE' : 'UNKNOWN',
    phone: form.phone.trim(),
    serviceType: form.serviceType,
    yearsOfExperience: form.yearsOfExperience || null,
    status: form.status,
    intro: form.remark,
  }

  saving.value = true
  try {
    if (isEdit.value) await updateStaff(id.value, payload)
    else await createStaff(payload)
    ElMessage.success('保存成功')
    router.push('/admin/staffs')
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader :title="isEdit ? '编辑服务人员' : '新增服务人员'" description="人员档案与账号一一对应">
      <template #actions>
        <el-button @click="router.push('/admin/staffs')">返回列表</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="form">
        <el-form-item label="关联账号 ID" prop="userId">
          <el-input-number v-model="form.userId" :min="1" :step="1" :precision="0" :controls="false"
                           placeholder="请输入 USER 账号 ID" style="width: 200px" />
          <span class="hint">服务人员档案需绑定已注册的账号，一个账号仅可绑定一份档案</span>
        </el-form-item>
        <el-form-item label="姓名" prop="name">
          <el-input v-model="form.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio v-for="g in GENDERS" :key="g" :value="g">{{ g }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input v-model="form.phone" maxlength="11" />
        </el-form-item>
        <el-form-item label="服务类型" prop="serviceType">
          <el-select v-model="form.serviceType" placeholder="请选择">
            <el-option v-for="t in SERVICE_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="从业年限">
          <el-input-number v-model="form.yearsOfExperience" :min="0" :max="60" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status">
            <el-option v-for="(v, k) in STAFF_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
          <el-button @click="router.push('/admin/staffs')">取消</el-button>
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
  max-width: 640px;
}

.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
