<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listStaff, listAdminStaff, deleteStaff } from '@/api/staff'
import { GENDER, SCORE_LEVEL, SERVICE_TYPES, STAFF_STATUS } from '@/utils/constants'

/** 服务人员列表：对应旧版 staff/list.html（筛选 + 分页 + 行内删除） */
const route = useRoute()
const router = useRouter()
const isAdmin = computed(() => route.path.startsWith('/admin'))
const fetcher = (params) => (isAdmin.value ? listAdminStaff(params) : listStaff(params))
const { rows, total, loading, query, load, search, reset, changePage } = useList(fetcher, {
  keyword: '',
  serviceType: '',
  status: '',
  sort: 'rank',
})

async function remove(row) {
  await ElMessageBox.confirm(`确认删除人员「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteStaff(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader
      title="服务人员"
      :description="isAdmin ? '管理服务人员档案与状态' : '只有审核通过且未拉黑的人员才对游客公开'"
    >
      <template v-if="isAdmin" #actions>
        <el-button type="primary" @click="router.push('/admin/staffs/new')">新增人员</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            :placeholder="isAdmin ? '姓名 / 电话' : '姓名'"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item label="服务类型">
          <el-select v-model="query.serviceType" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="t in SERVICE_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="isAdmin" label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in STAFF_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!isAdmin" label="排序">
          <el-select v-model="query.sort" style="width: 130px" @change="search">
            <el-option label="综合排名" value="rank" />
            <el-option label="默认排序" value="default" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="name" label="姓名" width="100" />
        <el-table-column label="性别" width="80">
          <template #default="{ row }"><StatusTag :dict="GENDER" :code="row.gender" /></template>
        </el-table-column>
        <el-table-column v-if="isAdmin" prop="phone" label="电话" width="130" />
        <el-table-column prop="serviceType" label="服务类型" min-width="140" />
        <el-table-column prop="yearsOfExperience" label="从业年限" width="100" />
        <el-table-column v-if="!isAdmin" label="等级" width="100">
          <template #default="{ row }">
            <StatusTag v-if="row.level" :dict="SCORE_LEVEL" :code="row.level" />
            <span v-else>暂无</span>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="80">
          <template #default="{ row }">{{ row.rating ?? '暂无' }}</template>
        </el-table-column>
        <el-table-column prop="servedCount" label="服务次数" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :dict="STAFF_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/admin/staffs/${row.id}/edit`)">编辑</el-button>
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
