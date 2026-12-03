<script setup>
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/PageHeader.vue'
import StatCard from '@/components/StatCard.vue'
import { fetchOverview } from '@/api/statistics'
import { fenToYuan } from '@/utils/format'
import { ORDER_STATUS } from '@/utils/constants'

/** 数据统计：对应旧版 statistics.html（核心指标 + 状态分布 + 分类占比 + 月度营收 + Top5） */
const loading = ref(false)
const data = ref({
  orderCount: 0,
  completedCount: 0,
  revenueFen: 0,
  avgOrderFen: 0,
  completeRate: 0,
  statusDistribution: [],
  categoryDistribution: [],
  monthlyRevenue: [],
  topItems: [],
})

const maxMonthly = computed(() => Math.max(1, ...data.value.monthlyRevenue.map((m) => m.amountFen || 0)))
const maxCategory = computed(() => Math.max(1, ...data.value.categoryDistribution.map((c) => c.count || 0)))

async function load() {
  loading.value = true
  try {
    const result = await fetchOverview()
    data.value = { ...data.value, ...result }
  } catch {
    // 空态
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <PageHeader title="数据统计" description="订单量、完成率、营收与热门项目" />

    <div class="stats">
      <StatCard label="订单总量" :value="data.orderCount" />
      <StatCard label="已完成" :value="data.completedCount" />
      <StatCard label="累计营收" :value="fenToYuan(data.revenueFen)" />
      <StatCard label="客单价" :value="fenToYuan(data.avgOrderFen)" />
      <StatCard label="完成率" :value="`${data.completeRate ?? 0}%`" />
    </div>

    <div class="panels">
      <el-card shadow="never" class="panel">
        <template #header>订单状态分布</template>
        <el-empty v-if="!data.statusDistribution.length" description="暂无数据" :image-size="60" />
        <div v-for="row in data.statusDistribution" :key="row.status" class="bar-row">
          <span class="bar-row__label">{{ ORDER_STATUS[row.status]?.text || row.status }}</span>
          <div class="bar-row__track">
            <div
              class="bar-row__fill"
              :style="{ width: `${Math.min(100, (row.count / Math.max(1, data.orderCount)) * 100)}%` }"
            />
          </div>
          <span class="bar-row__value">{{ row.count }}</span>
        </div>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>服务分类占比</template>
        <el-empty v-if="!data.categoryDistribution.length" description="暂无数据" :image-size="60" />
        <div v-for="row in data.categoryDistribution" :key="row.category" class="bar-row">
          <span class="bar-row__label">{{ row.category }}</span>
          <div class="bar-row__track">
            <div class="bar-row__fill bar-row__fill--alt" :style="{ width: `${(row.count / maxCategory) * 100}%` }" />
          </div>
          <span class="bar-row__value">{{ row.count }}</span>
        </div>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>近 6 个月营收</template>
        <el-empty v-if="!data.monthlyRevenue.length" description="暂无数据" :image-size="60" />
        <div v-for="row in data.monthlyRevenue" :key="row.month" class="bar-row">
          <span class="bar-row__label">{{ row.month }}</span>
          <div class="bar-row__track">
            <div class="bar-row__fill" :style="{ width: `${(row.amountFen / maxMonthly) * 100}%` }" />
          </div>
          <span class="bar-row__value">{{ fenToYuan(row.amountFen) }}</span>
        </div>
      </el-card>

      <el-card shadow="never" class="panel">
        <template #header>热门项目 Top5</template>
        <el-empty v-if="!data.topItems.length" description="暂无数据" :image-size="60" />
        <el-table v-else :data="data.topItems" size="small">
          <el-table-column type="index" label="#" width="50" />
          <el-table-column prop="name" label="项目" />
          <el-table-column prop="salesCount" label="成交量" width="90" />
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
}

.panels {
  margin-top: 18px;
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: 14px;
}

.panel {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.bar-row {
  display: grid;
  grid-template-columns: 92px 1fr 72px;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  font-size: 13px;
}

.bar-row__label {
  color: var(--hs-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.bar-row__track {
  height: 8px;
  border-radius: 999px;
  background: #eef2ff;
  overflow: hidden;
}

.bar-row__fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #3b82f6, #60a5fa);
}

.bar-row__fill--alt {
  background: linear-gradient(90deg, #16a34a, #4ade80);
}

.bar-row__value {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
</style>
