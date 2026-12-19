<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { submitApplication } from '@/api/applications'
import { uploadPrivateDocument } from '@/api/upload'
import { GENDERS, SERVICE_TYPES } from '@/utils/constants'

/** 入驻申请：对应旧版 staff-application/form.html */
const router = useRouter()
const formRef = ref()
const saving = ref(false)

const form = reactive({
  name: '',
  gender: '女',
  idCard: '',
  phone: '',
  serviceType: '',
  yearsOfExperience: null,
  qualifications: '',
  intro: '',
  credentialFiles: [],
  credentialPreviews: {},
  credentialExpireAt: null,
})

const rules = {
  name: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  idCard: [
    { required: true, message: '请输入身份证号', trigger: 'blur' },
    { pattern: /^\d{17}[\dXx]$/, message: '身份证号格式不正确', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  serviceType: [{ required: true, message: '请选择服务类型', trigger: 'change' }],
  qualifications: [{ required: true, message: '请填写资质说明', trigger: 'blur' }],
  credentialFiles: [{
    validator: (_rule, value, callback) => {
      if (!Array.isArray(value) || value.length === 0) callback(new Error('请上传身份证件或资质证明材料'))
      else callback()
    },
    trigger: 'change',
  }],
}

async function uploadCredential(options) {
  try {
    const result = await uploadPrivateDocument(options.file)
    form.credentialFiles = [...form.credentialFiles, result.id].slice(0, 3)
    form.credentialPreviews = { ...form.credentialPreviews, [result.id]: result.accessUrl }
    options.onSuccess?.(result)
  } catch (error) {
    options.onError?.(error)
  }
}

function removeCredential(id) {
  form.credentialFiles = form.credentialFiles.filter((item) => item !== id)
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    await submitApplication({
      name: form.name.trim(),
      gender: form.gender === '男' ? 'MALE' : form.gender === '女' ? 'FEMALE' : 'UNKNOWN',
      idCard: form.idCard.trim(),
      phone: form.phone.trim(),
      serviceType: form.serviceType,
      yearsOfExperience: form.yearsOfExperience || null,
      qualifications: form.qualifications.trim(),
      intro: form.intro.trim(),
      credentialFiles: JSON.stringify(form.credentialFiles),
      credentialExpireAt: form.credentialExpireAt || null,
    })
    ElMessage.success('申请已提交，请等待管理员审核')
    router.push('/my-application')
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div>
    <PageHeader title="入驻申请" description="审核通过后自动获得接单能力并公开人员档案" />

    <el-card shadow="never" class="card">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="当前采用管理员人工审核，不会调用第三方联网实名核验；身份证号仅脱敏展示。"
        class="tip"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="form">
        <el-form-item label="真实姓名" prop="name">
          <el-input v-model="form.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio v-for="g in GENDERS" :key="g" :value="g">{{ g }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="身份证号" prop="idCard">
          <el-input v-model="form.idCard" maxlength="18" placeholder="仅用于资质核验，展示时会脱敏" />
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
        <el-form-item label="资质说明" prop="qualifications">
          <el-input v-model="form.qualifications" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="证件材料" prop="credentialFiles">
          <div class="proofs">
            <div v-for="id in form.credentialFiles" :key="id" class="proof">
              <img :src="form.credentialPreviews[id]" alt="证件或资质材料" />
              <el-button link type="danger" @click="removeCredential(id)">移除</el-button>
            </div>
            <el-upload
              v-if="form.credentialFiles.length < 3"
              :http-request="uploadCredential"
              :show-file-list="false"
              accept="image/jpeg,image/png,image/webp"
            >
              <el-button>上传材料（最多 3 张）</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="资质有效期">
          <el-date-picker v-model="form.credentialExpireAt" type="date" value-format="YYYY-MM-DD"
                          placeholder="无固定有效期可不填" />
        </el-form-item>
        <el-form-item label="自我介绍">
          <el-input v-model="form.intro" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">提交申请</el-button>
          <el-button @click="router.push('/my-application')">查看我的申请</el-button>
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

.tip {
  margin-bottom: 16px;
}

.form {
  max-width: 660px;
}

.proofs { display: flex; flex-wrap: wrap; gap: 10px; }
.proof { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.proof img { width: 88px; height: 64px; object-fit: cover; border-radius: 8px; border: 1px solid #e5e7eb; }
</style>
