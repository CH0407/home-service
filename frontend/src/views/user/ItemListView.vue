<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listItems, listAdminItems, deleteItem, updateItemStatus } from '@/api/catalog'
import { ITEM_CATEGORIES, ITEM_STATUS, SCORE_LEVEL, UNITS } from '@/utils/constants'
import { fenToYuan } from '@/utils/format'

/** 服务项目列表：对应旧版 item/list.html（筛选 + 分页 + 行内上下架/删除） */
const route = useRoute()
const router = useRouter()
const isAdmin = computed(() => route.path.startsWith('/admin'))
const fetcher = (params) => (isAdmin.value ? listAdminItems(params) : listItems(params))
const { rows, total, loading, query, load, search, reset, changePage } = useList(fetcher, {
  keyword: '',
  category: '',
  status: '',
  sort: 'comprehensive',
})

async function toggleStatus(row) {
  const next = row.status === 'ON_SALE' ? 'OFF_SHELF' : 'ON_SALE'
  await updateItemStatus(row.id, next)
  ElMessage.success(next === 'ON_SALE' ? '已上架' : '已下架')
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteItem(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader
      title="服务项目"
      :description="isAdmin ? '管理上架状态与价格，调价只影响新订单' : '上架服务项目与价格一览'"
    >
      <template v-if="isAdmin" #actions>
        <el-button type="primary" @click="router.push('/admin/items/new')">新增项目</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="项目名称" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="query.category" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="c in ITEM_CATEGORIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!isAdmin" label="排序">
          <el-select v-model="query.sort" style="width: 150px" @change="search">
            <el-option label="综合排序" value="comprehensive" />
            <el-option label="最新发布" value="latest" />
            <el-option label="价格从低到高" value="price_asc" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="isAdmin" label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in ITEM_STATUS" :key="k" :label="v.text" :value="k" />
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
        <el-table-column label="单价" width="120">
          <template #default="{ row }">
            {{ fenToYuan(row.priceFen) }}<span class="muted"> / {{ row.unit }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
        <el-table-column v-if="!isAdmin" label="人员等级" width="100">
          <template #default="{ row }">
            <el-tag
              v-if="row.staffLevel && SCORE_LEVEL[row.staffLevel]"
              :type="SCORE_LEVEL[row.staffLevel].type"
              size="small"
              effect="plain"
            >{{ SCORE_LEVEL[row.staffLevel].text }}</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><StatusTag :dict="ITEM_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="isAdmin" label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/admin/items/${row.id}/edit`)">编辑</el-button>
            <el-button link @click="toggleStatus(row)">{{ row.status === 'ON_SALE' ? '下架' : '上架' }}</el-button>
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
