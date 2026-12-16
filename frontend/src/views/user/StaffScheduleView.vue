<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { createMySchedule, deleteMySchedule, listMySchedules } from '@/api/schedule'

/** 我的排班：服务人员维护可接单时间窗，客户下单时只能选择窗口内的时段。 */
const loading = ref(false)
const saving = ref(false)
const rows = ref([])

const pad = (value) => String(value).padStart(2, '0')

function localDate(offset = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

const form = reactive({ workDate: localDate(1), startTime: '09:00', endTime: '12:00' })

function shortTime(value) {
  return value ? String(value).slice(0, 5) : ''
}

async function load() {
  loading.value = true
  try {
    const data = await listMySchedules({ from: localDate(0), to: localDate(13) })
    rows.value = Array.isArray(data) ? data : []
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!form.workDate) {
    ElMessage.warning('请选择排班日期')
    return
  }
  saving.value = true
  try {
    await createMySchedule({
      workDate: form.workDate,
      startTime: `${form.startTime}:00`,
      endTime: `${form.endTime}:00`,
    })
    ElMessage.success('排班已保存')
    await load()
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  await ElMessageBox.confirm(
    `删除 ${row.workDate} ${shortTime(row.startTime)}-${shortTime(row.endTime)} 的排班？`,
    '删除排班',
    { type: 'warning' },
  )
  await deleteMySchedule(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="我的排班" description="排班时间窗按 30 分钟切分，客户只能预约窗口内的时段；已被订单占用的时段会自动隐藏" />

    <el-card shadow="never" class="card">
      <el-form :inline="true" class="form" @submit.prevent="submit">
        <el-form-item label="日期">
          <el-date-picker
            v-model="form.workDate"
            type="date"
            value-format="YYYY-MM-DD"
            :clearable="false"
            style="width: 150px"
          />
        </el-form-item>
        <el-form-item label="开始">
          <el-time-select v-model="form.startTime" start="06:00" end="22:00" step="00:30" style="width: 120px" />
        </el-form-item>
        <el-form-item label="结束">
          <el-time-select v-model="form.endTime" start="06:30" end="23:00" step="00:30" style="width: 120px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">添加排班</el-button>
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

      <el-empty v-if="!loading && rows.length === 0" description="近 14 天还没有排班，添加后客户即可预约" />
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

@media (max-width: 768px) {
  .form :deep(.el-form-item) {
    margin-right: 8px;
  }
}
</style>
