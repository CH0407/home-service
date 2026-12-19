<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { batchApplications, listApplications } from '@/api/applications'
import { APPLICATION_STATUS, GENDER, SERVICE_TYPES } from '@/utils/constants'
import { formatDateTime } from '@/utils'

/** 入驻申请审核列表：对应旧版 admin/applications.html（筛选 + 批量审核 + 分页） */
const route = useRoute()
const router = useRouter()
const selected = ref([])
const { rows, total, loading, query, load, search, reset, changePage } = useList(listApplications, {
  keyword: '',
  serviceType: '',
  status: '',
})

watch(
  () => route.query.status,
  (value) => {
    query.status = value || ''
    query.page = 1
    load()
  },
  { immediate: true },
)

async function runBatch(action) {
  if (selected.value.length === 0) {
    ElMessage.warning('请先勾选申请')
    return
  }

  let note = ''
  if (action === 'reject') {
    const result = await ElMessageBox.prompt('请填写驳回理由（必填）', '批量驳回', {
      inputValidator: (v) => (v && v.trim() ? true : '驳回理由不能为空'),
    }).catch(() => null)
    if (!result) return
    note = result.value
  } else {
    const ok = await ElMessageBox.confirm(`确认通过选中的 ${selected.value.length} 条申请？`, '批量通过').catch(() => false)
    if (!ok) return
  }

  const ids = selected.value.map((row) => row.id)
  const result = await batchApplications(ids, action, note)
  ElMessage.success(`成功 ${result?.success ?? ids.length} 条，失败 ${result?.failed ?? 0} 条`)
  selected.value = []
  load()
}

/** 进详情时携带当前状态筛选，审核返回后仍停留在同一筛选视图 */
function goDetail(row) {
  const query = query.status ? { status: query.status } : {}
  router.push({ path: `/admin/applications/${row.id}`, query })
}

</script>

<template>
  <div>
    <PageHeader title="入驻申请审核" description="审核通过后生成人员档案并公开；驳回必须填写理由">
      <template #actions>
        <el-button @click="runBatch('approve')">批量通过</el-button>
        <el-button type="danger" plain @click="runBatch('reject')">批量驳回</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="姓名 / 电话" clearable style="width: 170px" />
        </el-form-item>
        <el-form-item label="服务类型">
          <el-select v-model="query.serviceType" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="t in SERVICE_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="(v, k) in APPLICATION_STATUS" :key="k" :label="v.text" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border @selection-change="(val) => (selected = val)">
        <el-table-column type="selection" width="46" :selectable="(row) => row.status === 'PENDING'" />
        <el-table-column prop="name" label="姓名" width="100" />
        <el-table-column label="性别" width="80">
          <template #default="{ row }"><StatusTag :dict="GENDER" :code="row.gender" /></template>
        </el-table-column>
        <el-table-column prop="phone" label="电话" width="130" />
        <el-table-column prop="serviceType" label="服务类型" min-width="120" />
        <el-table-column prop="yearsOfExperience" label="年限" width="80" />
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="95">
          <template #default="{ row }"><StatusTag :dict="APPLICATION_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goDetail(row)">详情</el-button>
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
