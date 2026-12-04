<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { getRankingConfig, updateRankingWeights } from '@/api/admin'

/** 五维度权重配置：仅超级管理员可见，合计必须为 100% 才允许保存 */
const dimensions = [
  { key: 'weight_rating', label: '服务评分' },
  { key: 'weight_volume', label: '成交活跃' },
  { key: 'weight_qualification', label: '资质认证' },
  { key: 'weight_cancellation', label: '取消控制' },
  { key: 'weight_report', label: '举报控制' },
]

const weights = reactive({
  weight_rating: 0,
  weight_volume: 0,
  weight_qualification: 0,
  weight_cancellation: 0,
  weight_report: 0,
})

const loading = ref(false)
const saving = ref(false)

const total = computed(() => dimensions.reduce((sum, dim) => sum + Number(weights[dim.key] || 0), 0))
const canSave = computed(() => total.value === 100 && !saving.value)

async function load() {
  loading.value = true
  try {
    const configs = await getRankingConfig()
    const map = new Map((configs || []).map((item) => [item.configKey, Number(item.configValue)]))
    dimensions.forEach((dim) => {
      const value = map.get(dim.key)
      weights[dim.key] = Number.isFinite(value) ? Math.round(value * 100) : 0
    })
  } catch {
    // 请求失败时保持当前值，由全局拦截器提示
  } finally {
    loading.value = false
  }
}

async function save() {
  if (total.value !== 100) {
    ElMessage.warning('五个维度权重合计必须为 100%')
    return
  }
  saving.value = true
  try {
    await updateRankingWeights({
      weightRating: Number((weights.weight_rating / 100).toFixed(2)),
      weightVolume: Number((weights.weight_volume / 100).toFixed(2)),
      weightQualification: Number((weights.weight_qualification / 100).toFixed(2)),
      weightCancellation: Number((weights.weight_cancellation / 100).toFixed(2)),
      weightReport: Number((weights.weight_report / 100).toFixed(2)),
    })
    ElMessage.success('权重已保存，正在重算服务人员得分')
    await load()
  } catch {
    // 全局拦截器已提示
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="排名配置" description="调整服务人员五维度权重，合计必须为 100%，保存后触发全量重算" />

    <el-card v-loading="loading" shadow="never" class="card">
      <div v-for="dim in dimensions" :key="dim.key" class="weight-row">
        <div class="weight-row__head">
          <span class="weight-row__label">{{ dim.label }}</span>
          <span class="weight-row__value">{{ weights[dim.key] }}%</span>
        </div>
        <el-slider v-model="weights[dim.key]" :min="0" :max="100" :step="1" />
      </div>

      <div class="total" :class="{ 'total--error': total !== 100 }">合计：{{ total }}%</div>

      <div class="actions">
        <el-button type="primary" :disabled="!canSave" :loading="saving" @click="save">
          保存并重算
        </el-button>
        <span v-if="total !== 100" class="hint">合计不等于 100%，无法保存</span>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
  max-width: 720px;
}

.weight-row + .weight-row {
  margin-top: 18px;
}

.weight-row__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 4px;
}

.weight-row__label {
  font-weight: 600;
}

.weight-row__value {
  color: #1d4ed8;
  font-weight: 600;
}

.total {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px solid #f1f5f9;
  font-size: 16px;
  font-weight: 600;
  color: #16a34a;
}

.total--error {
  color: #dc2626;
}

.actions {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.hint {
  font-size: 12px;
  color: #dc2626;
}
</style>
