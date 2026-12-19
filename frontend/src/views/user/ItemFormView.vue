<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createItem, getAdminItem, updateItem, listCategories } from '@/api/catalog'
import { UNITS, PRICING_TYPE } from '@/utils/constants'
import { fenToYuan, yuanToFen } from '@/utils/format'

/** 服务项目表单：对应旧版 item/form.html（新增/编辑同页双模式） */
const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const saving = ref(false)

const id = computed(() => route.params.id)
const isEdit = computed(() => Boolean(id.value))

const categories = ref([])

const form = reactive({
  name: '',
  categoryId: null,
  summary: '',
  priceYuan: null,
  unit: '次',
  pricingType: 'FIXED',
  minQuantity: 1,
  maxQuantity: 5,
  areaPerHour: 50,
  extraDurationMinutes: 30,
  durationMinutes: null,
  description: '',
  coverUrl: '',
})

const rules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  priceYuan: [{ required: true, message: '请输入单价', trigger: 'blur' }],
  unit: [{ required: true, message: '请选择计价单位', trigger: 'change' }],
}

function onPricingTypeChange(value) {
  const defaults = {
    FIXED: { unit: '次', minQuantity: 1, maxQuantity: 5, durationMinutes: 60 },
    HOURLY: { unit: '小时', minQuantity: 1, maxQuantity: 12, durationMinutes: null },
    AREA: { unit: '平方米', minQuantity: 1, maxQuantity: 1000, areaPerHour: 50, durationMinutes: 0 },
    PIECE: { unit: '件', minQuantity: 1, maxQuantity: 20, extraDurationMinutes: 30, durationMinutes: 30 },
    QUOTE: { unit: '天', minQuantity: 1, maxQuantity: 1, durationMinutes: null },
  }
  Object.assign(form, defaults[value] || {})
}

async function loadCategories() {
  try {
    const data = await listCategories()
    categories.value = Array.isArray(data) ? data : (data?.records ?? [])
  } catch {
    categories.value = []
  }
}

async function load() {
  if (!isEdit.value) return
  loading.value = true
  try {
    const data = await getAdminItem(id.value)
    Object.assign(form, {
      name: data.name,
      categoryId: data.categoryId,
      summary: data.summary || '',
      priceYuan: Number(fenToYuan(data.priceFen, { withSymbol: false })),
      unit: data.unit,
      pricingType: data.pricingType || 'FIXED',
      minQuantity: data.minQuantity || 1,
      maxQuantity: data.maxQuantity || 5,
      areaPerHour: data.areaPerHour || 50,
      extraDurationMinutes: data.extraDurationMinutes ?? 0,
      durationMinutes: data.durationMinutes,
      description: data.description,
      coverUrl: data.coverUrl || '',
    })
  } catch {
    ElMessage.error('加载项目失败')
  } finally {
    loading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    name: form.name.trim(),
    categoryId: form.categoryId,
    summary: form.summary?.trim() || null,
    priceFen: yuanToFen(form.priceYuan),
    unit: form.unit,
    pricingType: form.pricingType,
    minQuantity: form.minQuantity,
    maxQuantity: form.maxQuantity,
    areaPerHour: form.pricingType === 'AREA' ? form.areaPerHour : null,
    extraDurationMinutes: form.pricingType === 'PIECE' ? form.extraDurationMinutes : 0,
    durationMinutes: form.durationMinutes || null,
    description: form.description,
    coverUrl: form.coverUrl?.trim() || null,
  }

  saving.value = true
  try {
    if (isEdit.value) await updateItem(id.value, payload)
    else await createItem(payload)
    ElMessage.success('保存成功')
    router.push('/admin/items')
  } catch {
    // 错误已提示
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadCategories()
  await load()
})
</script>

<template>
  <div v-loading="loading">
    <PageHeader :title="isEdit ? '编辑服务项目' : '新增服务项目'" description="价格以元输入，提交时换算为分">
      <template #actions>
        <el-button @click="router.push('/admin/items')">返回列表</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="form">
        <el-form-item label="项目名称" prop="name">
          <el-input v-model="form.name" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目卖点">
          <el-input v-model="form.summary" maxlength="255" show-word-limit placeholder="用于列表与详情展示的一句话卖点" />
        </el-form-item>
        <el-form-item label="单价（元）" prop="priceYuan">
          <el-input-number v-model="form.priceYuan" :min="0" :precision="2" :step="10" />
        </el-form-item>
        <el-form-item label="计价类型" prop="pricingType">
          <el-select v-model="form.pricingType" @change="onPricingTypeChange" style="width: 100%">
            <el-option v-for="(label, code) in PRICING_TYPE" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="计价单位" prop="unit">
          <el-select v-model="form.unit">
            <el-option v-for="u in UNITS" :key="u" :label="u" :value="u" />
          </el-select>
        </el-form-item>
        <el-form-item label="购买数量范围">
          <el-input-number v-model="form.minQuantity" :min="1" />
          <span class="muted">至</span>
          <el-input-number v-model="form.maxQuantity" :min="form.minQuantity" />
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'FIXED'" label="套餐时长">
          <el-input-number v-model="form.durationMinutes" :min="0" :step="30" /> <span class="muted">分钟</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'AREA'" label="每小时面积">
          <el-input-number v-model="form.areaPerHour" :min="1" /> <span class="muted">平方米/小时</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'PIECE'" label="首件时长">
          <el-input-number v-model="form.durationMinutes" :min="0" :step="30" /> <span class="muted">分钟</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'PIECE'" label="追加件时长">
          <el-input-number v-model="form.extraDurationMinutes" :min="0" :step="15" /> <span class="muted">分钟/件</span>
        </el-form-item>
        <el-alert v-if="form.pricingType === 'QUOTE'" type="info" :closable="false"
                  title="询价项目不能直接下单，成交前需由平台或服务人员确认报价" />
        <el-form-item label="项目说明">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="封面图地址">
          <el-input v-model="form.coverUrl" maxlength="255" show-word-limit placeholder="/uploads/xxx.jpg 或 http(s) 地址" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
          <el-button @click="router.push('/admin/items')">取消</el-button>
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

.muted {
  margin-left: 6px;
  color: var(--hs-text-muted);
  font-size: 12px;
}
</style>
