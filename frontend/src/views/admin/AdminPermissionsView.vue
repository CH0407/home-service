<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import {
  listAdminAccounts,
  listAssignablePermissions,
  updateAdminPermissions,
} from '@/api/admin'

/** 权限配置：为管理员账号覆盖式设置运营权限点（交易类与治理类不可授予） */
const route = useRoute()

const accounts = ref([])
const options = ref([])
const selectedId = ref(null)
const selectedCodes = ref([])
const loading = ref(false)
const saving = ref(false)

const groupedOptions = computed(() => {
  const map = {}
  for (const option of options.value) {
    if (!map[option.module]) map[option.module] = []
    map[option.module].push(option)
  }
  return Object.entries(map).map(([module, items]) => ({ module, items }))
})

const current = computed(() => accounts.value.find((item) => item.id === selectedId.value) || null)

function syncSelection() {
  selectedCodes.value = [...(current.value?.permissions || [])]
}

function changeAccount(id) {
  selectedId.value = id
  syncSelection()
}

async function load() {
  loading.value = true
  try {
    const [page, permissionOptions] = await Promise.all([
      listAdminAccounts({ page: 1, pageSize: 50 }),
      listAssignablePermissions(),
    ])
    accounts.value = page?.records || []
    options.value = permissionOptions || []
    const fromQuery = Number(route.query.accountId)
    const target = accounts.value.find((item) => item.id === fromQuery) || accounts.value[0]
    selectedId.value = target?.id ?? null
    syncSelection()
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!selectedId.value) return
  saving.value = true
  try {
    const updated = await updateAdminPermissions(selectedId.value, selectedCodes.value)
    const index = accounts.value.findIndex((item) => item.id === selectedId.value)
    if (index >= 0) accounts.value[index] = updated
    ElMessage.success('权限已更新，下一次请求立即生效')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="权限配置" description="覆盖式设置管理员的运营权限；交易类与治理类权限不可授予">
      <template #actions>
        <el-button type="primary" :loading="saving" :disabled="!selectedId" @click="save">保存权限</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="selector">
      <el-form :inline="true">
        <el-form-item label="管理员账号">
          <el-select
            :model-value="selectedId"
            placeholder="请选择管理员"
            filterable
            style="width: 320px"
            @update:model-value="changeAccount"
          >
            <el-option
              v-for="account in accounts"
              :key="account.id"
              :label="`${account.nickname || account.username || account.phone}（${account.phone}）`"
              :value="account.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="current">
          <el-tag type="success" effect="plain">已选 {{ selectedCodes.length }} 项</el-tag>
        </el-form-item>
      </el-form>
    </el-card>

    <el-empty v-if="!loading && accounts.length === 0" description="暂无管理员账号，请先在「用户管理」中创建" />

    <el-checkbox-group v-else v-model="selectedCodes" class="groups">
      <el-card v-for="group in groupedOptions" :key="group.module" shadow="never" class="group">
        <template #header>
          <strong>{{ group.module }}</strong>
          <span class="count">（{{ group.items.length }}）</span>
        </template>
        <el-checkbox v-for="option in group.items" :key="option.code" :value="option.code" class="option">
          {{ option.name }}<span class="code">{{ option.code }}</span>
        </el-checkbox>
      </el-card>
    </el-checkbox-group>

    <el-alert
      v-if="current"
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="权限按请求实时解析，保存后无需重新登录即可生效；交易类权限（下单、支付等）不会出现在可选项中。"
    />
  </div>
</template>

<style scoped>
.selector {
  margin-bottom: 16px;
}
.groups {
  display: block;
}
.group {
  margin-bottom: 16px;
}
.count {
  color: var(--hs-text-muted);
  font-weight: normal;
  font-size: 13px;
}
.option {
  min-width: 240px;
  margin-right: 16px;
}
.code {
  margin-left: 6px;
  color: var(--hs-text-muted);
  font-size: 12px;
}
.tip {
  margin-top: 8px;
}
</style>
