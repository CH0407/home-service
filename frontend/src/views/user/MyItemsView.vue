<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import {
  listMyItems,
  listCategories,
  createDraftItem,
  updateDraftItem,
  submitItem,
} from '@/api/catalog'
import { ITEM_STATUS, UNITS, PRICING_TYPE } from '@/utils/constants'
import { fenToYuan, yuanToFen } from '@/utils/format'

/** 服务人员发布服务项目：草稿 → 提交审核 → 管理员审核，驳回后可修改再提交。 */
const route = useRoute()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listMyItems, {
  keyword: '',
  status: '',
})
const highlightId = computed(() => {
  const value = Number(route.query.id)
  return Number.isInteger(value) && value > 0 ? value : null
})

function rowClassName({ row }) {
  return row.id === highlightId.value ? 'row-highlight' : ''
}

const categories = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const formRef = ref()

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

const isEdit = computed(() => Boolean(editingId.value))
const dialogTitle = computed(() => (isEdit.value ? '编辑服务项目' : '新建服务项目'))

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

function openCreate() {
  editingId.value = null
  Object.assign(form, {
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
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    name: row.name,
    categoryId: row.categoryId,
    summary: row.summary ?? '',
    priceYuan: Number(fenToYuan(row.priceFen, { withSymbol: false })),
    unit: row.unit,
    pricingType: row.pricingType || 'FIXED',
    minQuantity: row.minQuantity || 1,
    maxQuantity: row.maxQuantity || 5,
    areaPerHour: row.areaPerHour || 50,
    extraDurationMinutes: row.extraDurationMinutes ?? 0,
    durationMinutes: row.durationMinutes,
    description: row.description ?? '',
    coverUrl: row.coverUrl ?? '',
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const payload = {
    categoryId: form.categoryId,
    name: form.name.trim(),
    summary: form.summary || null,
    priceFen: yuanToFen(form.priceYuan),
    unit: form.unit,
    pricingType: form.pricingType,
    minQuantity: form.minQuantity,
    maxQuantity: form.maxQuantity,
    areaPerHour: form.pricingType === 'AREA' ? form.areaPerHour : null,
    extraDurationMinutes: form.pricingType === 'PIECE' ? form.extraDurationMinutes : 0,
    durationMinutes: form.durationMinutes || null,
    description: form.description || null,
    coverUrl: form.coverUrl || null,
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateDraftItem(editingId.value, payload)
    } else {
      await createDraftItem(payload)
    }
    ElMessage.success('草稿已保存')
    dialogVisible.value = false
    load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    saving.value = false
  }
}

async function submit(row) {
  await ElMessageBox.confirm(`确认提交「${row.name}」进入审核？`, '提交审核', { type: 'warning' })
  await submitItem(row.id)
  ElMessage.success('已提交审核')
  load()
}

const editable = (row) => row.status === 'DRAFT' || row.status === 'REJECTED'

onMounted(async () => {
  await loadCategories()
  await load()
  await nextTick()
  if (highlightId.value) {
    document.querySelector('.row-highlight')?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }
})
</script>

<template>
  <div>
    <PageHeader title="我的服务项目" description="先保存草稿，再提交平台审核；审核通过后自动上架">
      <template #actions>
        <el-button type="primary" @click="openCreate">新建草稿</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="项目名称" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in ITEM_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border :row-class-name="rowClassName">
        <el-table-column prop="name" label="项目名称" min-width="160" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="单价" width="120">
          <template #default="{ row }">
            {{ fenToYuan(row.priceFen) }}<span class="muted"> / {{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="ITEM_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="驳回理由" min-width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <template v-if="editable(row)">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="success" @click="submit(row)">提交审核</el-button>
            </template>
            <span v-else class="muted">{{ row.status === 'PENDING_REVIEW' ? '审核中' : '—' }}</span>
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="min(620px, 92vw)">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="项目名称" prop="name">
          <el-input v-model="form.name" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="卖点">
          <el-input v-model="form.summary" maxlength="255" show-word-limit />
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
          <el-select v-model="form.unit" style="width: 100%">
            <el-option v-for="u in UNITS" :key="u" :label="u" :value="u" />
          </el-select>
        </el-form-item>
        <el-form-item label="数量范围">
          <el-input-number v-model="form.minQuantity" :min="1" />
          <span class="muted">至</span>
          <el-input-number v-model="form.maxQuantity" :min="form.minQuantity" />
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'FIXED'" label="套餐时长">
          <el-input-number v-model="form.durationMinutes" :min="0" :step="30" />
          <span class="muted">分钟</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'AREA'" label="每小时面积">
          <el-input-number v-model="form.areaPerHour" :min="1" />
          <span class="muted">平方米/小时</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'PIECE'" label="首件时长">
          <el-input-number v-model="form.durationMinutes" :min="0" :step="30" />
          <span class="muted">分钟</span>
        </el-form-item>
        <el-form-item v-if="form.pricingType === 'PIECE'" label="追加件时长">
          <el-input-number v-model="form.extraDurationMinutes" :min="0" :step="15" />
          <span class="muted">分钟/件</span>
        </el-form-item>
        <el-alert v-if="form.pricingType === 'QUOTE'" type="info" :closable="false"
                  title="询价项目不能直接下单，需先确认报价" />
        <el-form-item label="封面地址">
          <el-input v-model="form.coverUrl" maxlength="255" placeholder="可选，图片 URL" />
        </el-form-item>
        <el-form-item label="项目说明">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.filters {
  margin-bottom: 6px;
}

.muted {
  color: var(--hs-text-muted);
  font-size: 12px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

:deep(.row-highlight td) {
  background: #fffbeb !important;
}
</style>
