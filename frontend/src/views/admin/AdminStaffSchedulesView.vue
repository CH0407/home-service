<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createAdminSchedule, deleteAdminSchedule, listAdminSchedules } from '@/api/schedule'
import { listAdminStaff } from '@/api/staff'
import { parsePositiveId } from '@/utils'

/** 管理端排班：代服务人员维护可约时间窗，客户下单时只能选择窗口内时段。 */
const route = useRoute()
const pad = (value) => String(value).padStart(2, '0')

function localDate(offset = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function shortTime(value) {
  return value ? String(value).slice(0, 5) : ''
}

const staffOptions = ref([])
const rows = ref([])
const loading = ref(false)
const saving = ref(false)
const from = ref(localDate(0))
const to = ref(localDate(13))
const staffId = ref('')
const dialogVisible = ref(false)
const form = reactive({ workDate: localDate(1), startTime: '09:00', endTime: '12:00' })

async function loadStaff() {
  try {
    const data = await listAdminStaff({ page: 1, pageSize: 50 })
    staffOptions.value = data?.records ?? []
    // E-09：从服务人员列表带 staffId 进入时优先选中该人员
    const queryStaffId = parsePositiveId(route.query.staffId)
    if (queryStaffId) {
      staffId.value = queryStaffId
    } else if (!staffId.value && staffOptions.value.length > 0) {
      staffId.value = staffOptions.value[0].id
    }
  } catch {
    staffOptions.value = []
  }
}

async function load() {
  if (!staffId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const data = await listAdminSchedules(staffId.value, { from: from.value, to: to.value })
    rows.value = Array.isArray(data) ? data : []
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

function openDialog() {
  if (!staffId.value) {
    ElMessage.warning('请先选择服务人员')
    return
  }
  form.workDate = localDate(1)
  form.startTime = '09:00'
  form.endTime = '12:00'
  dialogVisible.value = true
}

async function submit() {
  saving.value = true
  try {
    await createAdminSchedule(staffId.value, {
      workDate: form.workDate,
      startTime: `${form.startTime}:00`,
      endTime: `${form.endTime}:00`,
    })
    ElMessage.success('排班已保存')
    dialogVisible.value = false
    await load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  await ElMessageBox.confirm(`删除 ${row.staffName || ''} ${row.workDate} ${shortTime(row.startTime)}-${shortTime(row.endTime)} 的排班？`, '删除排班', { type: 'warning' })
  await deleteAdminSchedule(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  await loadStaff()
  await load()
})
</script>

<template>
  <div>
    <PageHeader title="排班管理" description="为服务人员代排可约时间窗；时段按参数中心的粒度切分，已被订单占用会自动隐藏">
      <template #actions>
        <el-button type="primary" @click="openDialog">新增排班</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" class="filters">
        <el-form-item label="服务人员">
          <el-select v-model="staffId" placeholder="选择人员" filterable style="width: 170px" @change="load">
            <el-option v-for="staff in staffOptions" :key="staff.id" :label="staff.name" :value="staff.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围">
          <el-date-picker v-model="from" type="date" value-format="YYYY-MM-DD" style="width: 140px" />
          <span class="sep">-</span>
          <el-date-picker v-model="to" type="date" value-format="YYYY-MM-DD" style="width: 140px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="workDate" label="日期" min-width="120" />
        <el-table-column label="开始时间" width="120">
          <template #default="{ row }">{{ shortTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="结束时间" width="120">
          <template #default="{ row }">{{ shortTime(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && rows.length === 0" description="该人员所选范围内还没有排班" />
    </el-card>

    <el-dialog v-model="dialogVisible" title="新增排班" width="min(420px, 92vw)">
      <el-form label-width="90px">
        <el-form-item label="日期">
          <el-date-picker v-model="form.workDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开始时间">
          <el-time-select v-model="form.startTime" start="06:00" end="22:00" step="00:30" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间">
          <el-time-select v-model="form.endTime" start="06:30" end="23:00" step="00:30" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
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

.sep {
  margin: 0 6px;
  color: #9ca3af;
}
</style>
