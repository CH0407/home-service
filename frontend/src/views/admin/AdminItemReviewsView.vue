<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listPendingItems, listCategories, approveItem, rejectItem } from '@/api/catalog'
import { listAdminStaff } from '@/api/staff'
import { ITEM_STATUS } from '@/utils/constants'
import { fenToYuan, formatDateTime } from '@/utils'

/** 服务项目发布审核：仅待审核项目，按提交时间排队。 */
const { rows, total, loading, query, load, search, reset, changePage } = useList(listPendingItems, {
  keyword: '',
  categoryId: '',
})

const categories = ref([])
const staffNames = ref({})

async function loadOptions() {
  try {
    const [categoryList, staffPage] = await Promise.all([
      listCategories(),
      listAdminStaff({ page: 1, pageSize: 500 }),
    ])
    categories.value = Array.isArray(categoryList) ? categoryList : (categoryList?.records ?? [])
    const staffRows = staffPage?.records ?? staffPage?.list ?? []
    staffNames.value = Object.fromEntries(staffRows.map((staff) => [staff.id, staff.name]))
  } catch {
    // 选项加载失败不影响审核列表
  }
}

async function approve(row) {
  await ElMessageBox.confirm(`确认通过「${row.name}」并上架？`, '审核通过', { type: 'success' })
  await approveItem(row.id)
  ElMessage.success('已通过并上架')
  load()
}

async function reject(row) {
  const { value } = await ElMessageBox.prompt('请输入驳回理由', '审核驳回', {
    inputValidator: (v) => Boolean(v?.trim()) || '驳回理由不能为空',
    type: 'warning',
  })
  await rejectItem(row.id, value.trim())
  ElMessage.success('已驳回')
  load()
}

onMounted(async () => {
  await loadOptions()
  await load()
})
</script>

<template>
  <div>
    <PageHeader title="服务项目审核" description="审核服务人员提交的项目，通过后自动上架" />

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="项目名称" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.categoryId" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="name" label="项目名称" min-width="160" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="服务人员" width="120">
          <template #default="{ row }">{{ staffNames[row.ownerStaffId] || `#${row.ownerStaffId}` }}</template>
        </el-table-column>
        <el-table-column label="单价" width="120">
          <template #default="{ row }">
            {{ fenToYuan(row.priceFen) }}<span class="muted"> / {{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><StatusTag :dict="ITEM_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="approve(row)">通过</el-button>
            <el-button link type="danger" @click="reject(row)">驳回</el-button>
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
</style>
