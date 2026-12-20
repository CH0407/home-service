<script setup>
import { onMounted } from 'vue'
import PageHeader from '@/components/PageHeader.vue'
import { useList } from '@/composables/useList'
import { listAuditLogs } from '@/api/admin'
import { formatDateTime } from '@/utils'

/** 审核操作日志：对应旧版 admin/logs.html（关键词筛选 + 分页，只读） */
const { rows, total, loading, query, load, search, reset, changePage } = useList(listAuditLogs, {
  keyword: '',
  module: '',
})

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="审核操作日志" description="审计日志只追加、不可修改；可按操作人与对象检索" />

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="操作人 / 对象" clearable style="width: 200px" />
        </el-form-item>
        <el-form-item label="模块">
          <el-select v-model="query.module" placeholder="全部" clearable style="width: 140px">
            <el-option label="入驻审核" value="STAFF" />
            <el-option label="订单" value="ORDER" />
            <el-option label="服务项目" value="ITEM" />
            <el-option label="退款" value="REFUND" />
            <el-option label="数据导出" value="DATA" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border>
        <el-table-column prop="operatorUsername" label="操作人" width="120" />
        <el-table-column prop="module" label="模块" width="110" />
        <el-table-column prop="action" label="动作" width="110" />
        <el-table-column prop="targetType" label="对象类型" width="150" />
        <el-table-column prop="targetName" label="对象" min-width="130" />
        <el-table-column prop="result" label="结果" width="90" />
        <el-table-column prop="note" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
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
