<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listAppointments, deleteAppointment, convertAppointment } from '@/api/appointments'
import { listItems } from '@/api/catalog'
import { listStaff } from '@/api/staff'
import { APPOINTMENT_STATUS } from '@/utils/constants'
import { fenToYuan } from '@/utils/format'

/** 预约列表：筛选、分页、删除与转订单 */
const router = useRouter()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAppointments, {
  keyword: '',
  status: '',
  serviceDate: '',
})

function canConvert(row) {
  return !row.orderId && ['PENDING_CONFIRM', 'CONFIRMED'].includes(row.status)
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除该预约（${row.customerName}）？`, '删除确认', { type: 'warning' })
  await deleteAppointment(row.id)
  ElMessage.success('已删除')
  load()
}

/* 预约转订单：弹窗预填时段起点，可补选服务项目、可选上门人员 */
const items = ref([])
const staffList = ref([])
const convertVisible = ref(false)
const convertTarget = ref(null)
const converting = ref(false)
const convertForm = reactive({ itemId: null, staffId: null, serviceStartAt: '' })

function slotStartTime(row) {
  const matched = /(\d{2}):(\d{2})/.exec(row.timeSlot || '')
  return matched ? `${matched[1]}:${matched[2]}:00` : '08:00:00'
}

async function loadConvertOptions() {
  if (items.value.length && staffList.value.length) return
  try {
    const [itemPage, staffPage] = await Promise.all([
      listItems({ page: 1, pageSize: 50, status: 'ON_SALE' }),
      listStaff({ page: 1, pageSize: 50 }),
    ])
    items.value = itemPage?.records ?? itemPage?.list ?? []
    staffList.value = staffPage?.records ?? staffPage?.list ?? []
  } catch {
    // 选项加载失败时仍可提交原项目
  }
}

async function openConvert(row) {
  convertTarget.value = row
  convertForm.itemId = row.itemId
  convertForm.staffId = null
  convertForm.serviceStartAt = `${row.serviceDate}T${slotStartTime(row)}`
  convertVisible.value = true
  await loadConvertOptions()
}

async function submitConvert() {
  if (!convertForm.itemId) {
    ElMessage.warning('请选择服务项目')
    return
  }
  if (!convertForm.serviceStartAt) {
    ElMessage.warning('请选择上门时间')
    return
  }
  converting.value = true
  try {
    const result = await convertAppointment(convertTarget.value.id, {
      itemId: convertForm.itemId,
      staffId: convertForm.staffId || null,
      serviceStartAt: convertForm.serviceStartAt,
    })
    ElMessage.success(`已转为订单 ${result.orderNo}`)
    convertVisible.value = false
    if (result?.orderId) {
      router.push(`/orders/${result.orderId}`)
    } else {
      load()
    }
  } catch {
    // 错误已由请求拦截器提示
  } finally {
    converting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="预约管理" description="预约是下单前的意向登记，可一键转为正式订单（转换时可补选项目与人员）">
      <template #actions>
        <el-button type="primary" @click="router.push('/appointments/new')">预约登记</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="联系人 / 电话" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in APPOINTMENT_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="预约日期">
          <el-date-picker v-model="query.serviceDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <template #empty>
          <el-empty description="暂无预约记录">
            <el-button type="primary" @click="router.push('/appointments/new')">新增预约</el-button>
          </el-empty>
        </template>
        <el-table-column prop="customerName" label="联系人" width="110" />
        <el-table-column prop="customerPhone" label="电话" width="130" />
        <el-table-column prop="itemName" label="服务项目" min-width="130" />
        <el-table-column prop="serviceDate" label="上门日期" width="120" />
        <el-table-column prop="timeSlot" label="时段" min-width="160" />
        <el-table-column prop="address" label="地址" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :dict="APPOINTMENT_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <template v-if="row.status === 'CONVERTED'">
              <el-button link type="primary" @click="router.push(row.orderId ? `/orders/${row.orderId}` : '/orders')">
                查看订单
              </el-button>
            </template>
            <template v-else>
              <el-button v-if="canConvert(row)" link type="success" @click="openConvert(row)">转订单</el-button>
              <el-button link type="primary" @click="router.push(`/appointments/${row.id}/edit`)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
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

    <el-dialog v-model="convertVisible" title="预约转订单" width="min(520px, 92vw)">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="转换后生成待确认订单，预约变为「已转订单」；可补选服务项目与上门人员，上门时间已按预约时段预填，可调整。"
      />
      <el-form label-width="90px" class="convert-form">
        <el-form-item label="客户">
          <span>{{ convertTarget?.customerName }} {{ convertTarget?.customerPhone }}</span>
        </el-form-item>
        <el-form-item label="服务项目" required>
          <el-select v-model="convertForm.itemId" placeholder="请选择服务项目" style="width: 100%">
            <el-option
              v-for="item in items"
              :key="item.id"
              :label="`${item.name}（${fenToYuan(item.priceFen)}/${item.unit}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="上门人员">
          <el-select v-model="convertForm.staffId" placeholder="不选则由管理员派单" clearable style="width: 100%">
            <el-option v-for="s in staffList" :key="s.id" :label="`${s.name}（${s.serviceType}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="上门时间" required>
          <el-date-picker
            v-model="convertForm.serviceStartAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择上门时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="上门地址">
          <span>{{ convertTarget?.address }}</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="convertVisible = false">取消</el-button>
        <el-button type="primary" :loading="converting" @click="submitConvert">确认转订单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

.convert-form {
  margin-top: 14px;
}
</style>
