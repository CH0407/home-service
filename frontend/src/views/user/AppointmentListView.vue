<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listAppointments, deleteAppointment } from '@/api/appointments'
import { APPOINTMENT_STATUS } from '@/utils/constants'

/** 预约列表：对应旧版 appointment/list.html（筛选 + 分页 + 删除） */
const router = useRouter()
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAppointments, {
  keyword: '',
  status: '',
  serviceDate: '',
})

async function remove(row) {
  await ElMessageBox.confirm(`确认删除该预约（${row.customerName}）？`, '删除确认', { type: 'warning' })
  await deleteAppointment(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="预约管理" description="预约单是下单前的意向登记，与订单的关系仍待确认">
      <template #actions>
        <el-button type="primary" @click="router.push('/appointments/new')">新增预约</el-button>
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
        <el-table-column prop="customerName" label="联系人" width="110" />
        <el-table-column prop="customerPhone" label="电话" width="130" />
        <el-table-column prop="itemName" label="服务项目" min-width="130" />
        <el-table-column prop="serviceDate" label="上门日期" width="120" />
        <el-table-column prop="timeSlot" label="时段" min-width="160" />
        <el-table-column prop="address" label="地址" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="APPOINTMENT_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/appointments/${row.id}/edit`)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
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
</style>
