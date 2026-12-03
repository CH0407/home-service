<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useList } from '@/composables/useList'
import {
  listAdminAccounts,
  createAdminAccount,
  listAssignablePermissions,
} from '@/api/admin'
import { formatDateTime } from '@/utils'

/** 用户管理：管理员账号分页、创建与跳转授权 */
const router = useRouter()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAdminAccounts, {
  keyword: '',
})

const permissionOptions = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const form = reactive({
  phone: '',
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
  permissionCodes: [],
})

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '手机号需为 11 位数字', trigger: 'blur' },
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度 2-20 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/, message: '密码至少 8 位且需包含字母和数字', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

const STATUS = {
  ACTIVE: { text: '正常', type: 'success' },
  RESTRICTED: { text: '受限', type: 'warning' },
  BLOCKED: { text: '已禁用', type: 'danger' },
}

function openCreate() {
  Object.assign(form, {
    phone: '',
    username: '',
    nickname: '',
    password: '',
    confirmPassword: '',
    permissionCodes: [],
  })
  dialogVisible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await createAdminAccount({
      phone: form.phone.trim(),
      username: form.username.trim() || undefined,
      nickname: form.nickname.trim(),
      password: form.password,
      permissionCodes: form.permissionCodes,
    })
    ElMessage.success('管理员账号已创建')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function configure(row) {
  router.push({ path: '/admin/permissions', query: { accountId: row.id } })
}

onMounted(async () => {
  permissionOptions.value = await listAssignablePermissions()
  load()
})
</script>

<template>
  <div>
    <PageHeader title="用户管理" description="管理员账号与权限概览；账号增删与授权仅超级管理员可用">
      <template #actions>
        <el-button type="primary" @click="openCreate">新建管理员</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never">
      <el-form :inline="true" :model="query" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="用户名 / 昵称 / 手机号" clearable style="width: 220px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="username" label="用户名" min-width="120">
          <template #default="{ row }">{{ row.username || '—' }}</template>
        </el-table-column>
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="STATUS[row.status]?.type || 'info'" size="small" effect="light">
              {{ STATUS[row.status]?.text || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="权限点" width="90">
          <template #default="{ row }">{{ row.permissions?.length || 0 }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="configure(row)">配置权限</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        layout="total, prev, pager, next"
        :total="total"
        :page-size="query.pageSize"
        :current-page="query.page"
        @current-change="changePage"
      />
    </el-card>

    <el-dialog v-model="dialogVisible" title="新建管理员" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="11" placeholder="11 位数字，用于登录" />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" maxlength="50" placeholder="选填，兼容旧登录名" />
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" maxlength="20" placeholder="2-20 个字符" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 8 位，含字母和数字" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" show-password placeholder="再次输入密码" />
        </el-form-item>
        <el-form-item label="初始权限">
          <el-checkbox-group v-model="form.permissionCodes">
            <el-checkbox v-for="p in permissionOptions" :key="p.code" :value="p.code">
              {{ p.name }}（{{ p.code }}）
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
