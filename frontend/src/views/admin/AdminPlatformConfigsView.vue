<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import { listPlatformConfigs, updatePlatformConfig } from '@/api/platform'
import { formatDateTime } from '@/utils'

/** 平台参数：抽成比例、结算周期、时段粒度、订单超时等，修改后写审计日志。 */
const auth = useAuthStore()
const loading = ref(false)
const savingKey = ref('')
const rows = ref([])
const edits = reactive({})

const canEdit = computed(() => {
  if (auth.role === 'SUPER_ADMIN') return true
  return (auth.user?.permissions || []).includes('platform:config')
})

// 已停用或暂未接入业务的参数，与后端 PlatformConfigService.READ_ONLY_KEYS 保持一致
const READ_ONLY_KEYS = new Set([
  'booking.mode',
  'order.cancel_fee_fen',
  'settlement.cycle',
  'settlement.time',
  'settlement.channel',
])
function isReadOnly(key) {
  return READ_ONLY_KEYS.has(key)
}

async function load() {
  loading.value = true
  try {
    const data = await listPlatformConfigs()
    rows.value = Array.isArray(data) ? data : []
    rows.value.forEach((row) => {
      edits[row.configKey] = row.configValue
    })
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function save(row) {
  savingKey.value = row.configKey
  try {
    await updatePlatformConfig(row.configKey, edits[row.configKey])
    ElMessage.success(`${row.configKey} 已保存`)
    await load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    savingKey.value = ''
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="平台参数" description="抽成比例、结算周期、可约时段粒度、订单超时等统一在此维护；每次修改都会写入审计日志" />

    <el-alert
      v-if="!canEdit"
      type="info"
      show-icon
      :closable="false"
      title="当前账号没有 platform:config 权限，只能查看参数"
      class="tip"
    />

    <el-card shadow="never" class="card">
      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="configKey" label="参数键" width="230" />
        <el-table-column prop="description" label="说明" min-width="260" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" type="info">{{ row.valueType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前值" width="180">
          <template #default="{ row }">
            <el-input v-model="edits[row.configKey]" :disabled="!canEdit || isReadOnly(row.configKey)" />
          </template>
        </el-table-column>
        <el-table-column label="最后修改" width="170">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <span v-if="isReadOnly(row.configKey)" class="readonly">已停用</span>
            <el-button
              v-else-if="canEdit"
              link
              type="primary"
              :loading="savingKey === row.configKey"
              @click="save(row)"
            >
              保存
            </el-button>
            <span v-else class="readonly">只读</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.tip {
  margin-bottom: 12px;
}

.readonly {
  color: #9ca3af;
}
</style>
