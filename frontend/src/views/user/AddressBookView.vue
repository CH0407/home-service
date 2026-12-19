<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useList } from '@/composables/useList'
import {
  createAddress,
  deleteAddress,
  listAddresses,
  setDefaultAddress,
  updateAddress,
} from '@/api/addresses'
import { safeInternalPath } from '@/utils'

/** 客户地址簿：增删改查与默认地址维护，下单 / 预约时可直接选用 */
const route = useRoute()
const router = useRouter()
const { rows, loading, load } = useList(listAddresses, {})

/** C-11 往返来源：仅接受站内绝对路径，避免开放重定向 */
const backPath = computed(() => safeInternalPath(route.query.from))

const visible = ref(false)
const editingId = ref(null)
const saving = ref(false)
const formRef = ref()
const form = reactive({
  contactName: '',
  contactPhone: '',
  region: '',
  detail: '',
  isDefault: false,
  remark: '',
})

const rules = {
  contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  contactPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  region: [{ required: true, message: '请输入省市区', trigger: 'blur' }],
  detail: [{ required: true, message: '请输入详细地址', trigger: 'blur' }],
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    contactName: '',
    contactPhone: '',
    region: '',
    detail: '',
    isDefault: rows.value.length === 0,
    remark: '',
  })
  visible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    contactName: row.contactName,
    contactPhone: row.contactPhone,
    region: row.region,
    detail: row.detail,
    isDefault: row.isDefault,
    remark: row.remark || '',
  })
  visible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload = {
    contactName: form.contactName.trim(),
    contactPhone: form.contactPhone.trim(),
    region: form.region.trim(),
    detail: form.detail.trim(),
    isDefault: form.isDefault,
    remark: form.remark.trim(),
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateAddress(editingId.value, payload)
      ElMessage.success('地址已更新')
    } else {
      await createAddress(payload)
      ElMessage.success('地址已新增')
    }
    visible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    saving.value = false
  }
}

async function makeDefault(row) {
  if (row.isDefault) return
  await setDefaultAddress(row.id)
  ElMessage.success('已设为默认地址')
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除地址「${row.region} ${row.detail}」？`, '删除确认', { type: 'warning' })
  await deleteAddress(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="地址簿" description="保存常用上门地址，下单与预约时可直接选择并自动填充">
      <template #actions>
        <el-button v-if="backPath" @click="router.push(backPath)">返回</el-button>
        <el-button type="primary" @click="openCreate">新增地址</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-table v-loading="loading" :data="rows" border empty-text="暂无地址，点击右上角新增">
        <el-table-column prop="contactName" label="联系人" width="110" />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
        <el-table-column label="地址" min-width="240">
          <template #default="{ row }">{{ row.region }} {{ row.detail }}</template>
        </el-table-column>
        <el-table-column label="默认" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault" type="success" size="small">默认</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120">
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="!row.isDefault" link type="primary" @click="makeDefault(row)">设为默认</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="visible" :title="editingId ? '编辑地址' : '新增地址'" width="min(520px, 92vw)">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" maxlength="50" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" maxlength="11" />
        </el-form-item>
        <el-form-item label="省市区" prop="region">
          <el-input v-model="form.region" maxlength="100" placeholder="如：上海市浦东新区" />
        </el-form-item>
        <el-form-item label="详细地址" prop="detail">
          <el-input v-model="form.detail" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="默认地址">
          <el-switch v-model="form.isDefault" />
          <span class="muted">设为默认后原默认地址会自动取消</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="200" placeholder="如：家 / 公司" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.muted {
  color: var(--hs-text-muted);
  font-size: 12px;
  margin-left: 8px;
}
</style>
