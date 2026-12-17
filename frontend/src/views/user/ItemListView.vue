<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Box,
  Brush,
  Clock,
  FirstAidKit,
  Food,
  Grid,
  House,
  Medal,
  PriceTag,
  Search,
  Sort,
  Timer,
  Tools,
  User,
  Van,
} from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listItems, listAdminItems, deleteItem, updateItemStatus } from '@/api/catalog'
import {
  ITEM_CATEGORIES,
  ITEM_STATUS,
  SCORE_LEVEL,
  categoryVisual,
  scoreLevelTone,
} from '@/utils/constants'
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

/* ---------- 用户端可视化展示（仅调整展示，筛选 / 排序 / 分页逻辑不变） ---------- */
const CATEGORY_ICONS = { Brush, House, Tools, FirstAidKit, User, Food, Van, Box }

const SORT_OPTIONS = [
  { value: 'comprehensive', label: '综合排序', icon: Sort },
  { value: 'latest', label: '最新发布', icon: Timer },
  { value: 'price_asc', label: '价格从低到高', icon: PriceTag },
]

const STATUS_TONES = { success: 'green', warning: 'amber', danger: 'red', primary: 'blue', info: 'slate' }

const categoryChips = computed(() => [
  { value: '', label: '全部', icon: Grid, tone: 'slate' },
  ...ITEM_CATEGORIES.map((category) => {
    const meta = categoryVisual(category)
    return {
      value: category,
      label: category,
      icon: CATEGORY_ICONS[meta.icon] || Box,
      tone: meta.tone,
    }
  }),
])

const sortLabel = computed(() => SORT_OPTIONS.find((opt) => opt.value === query.sort)?.label || '综合排序')

const cardRows = computed(() => {
  const maxSales = Math.max(1, ...rows.value.map((row) => Number(row.salesCount) || 0))
  return rows.value.map((row) => {
    const meta = categoryVisual(row.category)
    const sales = Number(row.salesCount) || 0
    const level = row.staffLevel && SCORE_LEVEL[row.staffLevel]
    return {
      ...row,
      icon: CATEGORY_ICONS[meta.icon] || Box,
      tone: meta.tone,
      statusText: ITEM_STATUS[row.status]?.text || '未知',
      statusTone: STATUS_TONES[ITEM_STATUS[row.status]?.type] || 'slate',
      levelText: level ? level.text : '',
      levelTone: scoreLevelTone(row.staffLevel),
      sales,
      salesPercent: sales > 0 ? Math.max(6, Math.round((sales / maxSales) * 100)) : 0,
      durationLabel: durationText(row.durationMinutes),
    }
  })
})

function durationText(minutes) {
  const value = Number(minutes)
  if (!Number.isFinite(value) || value <= 0) return '按次服务'
  if (value >= 60) {
    const hours = value / 60
    return `约 ${Number.isInteger(hours) ? hours : hours.toFixed(1)} 小时`
  }
  return `约 ${value} 分钟`
}

function selectCategory(value) {
  query.category = value
  search()
}

function selectSort(value) {
  if (query.sort === value) return
  query.sort = value
  search()
}

function goDetail(row) {
  if (!row?.id) return
  router.push({ name: 'item-detail', params: { id: row.id } })
}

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
  <!-- 管理端：保持原有表格与行内操作不变 -->
  <div v-if="isAdmin">
    <PageHeader
      title="服务项目"
      description="管理上架状态与价格，调价只影响新订单"
    >
      <template #actions>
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
        <el-form-item label="状态">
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
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><StatusTag :dict="ITEM_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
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

  <!-- 用户端：卡片式可视化展示 -->
  <div v-else class="vis-page">
    <PageHeader title="服务项目" description="上架服务项目与价格一览" />

    <section class="vis-panel">
      <div class="vis-toolbar">
        <div class="vis-search">
          <el-input
            v-model="query.keyword"
            placeholder="搜索项目名称"
            clearable
            :prefix-icon="Search"
            @keyup.enter="search"
            @clear="search"
          />
          <el-button type="primary" @click="search">查询</el-button>
        </div>
        <div class="vis-segment" role="tablist" aria-label="排序方式">
          <button
            v-for="opt in SORT_OPTIONS"
            :key="opt.value"
            type="button"
            role="tab"
            :aria-selected="query.sort === opt.value"
            :class="{ 'is-active': query.sort === opt.value }"
            @click="selectSort(opt.value)"
          >
            <el-icon><component :is="opt.icon" /></el-icon>{{ opt.label }}
          </button>
        </div>
      </div>

      <div class="vis-chips" role="group" aria-label="服务分类筛选">
        <button
          v-for="chip in categoryChips"
          :key="chip.value || 'all'"
          type="button"
          class="vis-chip"
          :class="[{ 'is-active': query.category === chip.value }, `vis-tone-${chip.tone}`]"
          @click="selectCategory(chip.value)"
        >
          <el-icon><component :is="chip.icon" /></el-icon>{{ chip.label }}
        </button>
        <el-button link class="vis-reset" @click="reset">重置筛选</el-button>
      </div>
    </section>

    <div class="vis-result">
      <span>共 <b>{{ total }}</b> 个服务项目</span>
      <span class="vis-result__divider" />
      <span>当前分类：<b>{{ query.category || '全部' }}</b></span>
      <span class="vis-result__divider" />
      <span>排序：<b>{{ sortLabel }}</b></span>
    </div>

    <div v-loading="loading" class="vis-body">
      <el-empty v-if="!loading && cardRows.length === 0" description="暂无符合条件的服务项目" />
      <div v-else class="vis-grid">
        <article
          v-for="row in cardRows"
          :key="row.id"
          class="vis-card item-card"
          role="link"
          tabindex="0"
          :aria-label="`查看 ${row.name} 详情`"
          @click="goDetail(row)"
          @keyup.enter="goDetail(row)"
        >
          <div class="item-cover" :class="`vis-tone-${row.tone}`">
            <span class="item-cover__icon">
              <el-icon :size="26"><component :is="row.icon" /></el-icon>
            </span>
            <span class="item-cover__cat">{{ row.category || '未分类' }}</span>
            <span class="vis-status item-status" :class="`vis-status--${row.statusTone}`">
              <i class="dot" />{{ row.statusText }}
            </span>
          </div>

          <div class="item-body">
            <div class="item-title-row">
              <h3>{{ row.name }}</h3>
              <span
                v-if="row.levelText"
                class="vis-level"
                :class="`vis-tone-${row.levelTone}`"
              >
                <el-icon><Medal /></el-icon>{{ row.levelText }}
              </span>
            </div>
            <p class="item-desc">{{ row.summary || row.description || '专业上门服务，明码标价' }}</p>

            <div class="item-meta">
              <span class="item-meta__item">
                <el-icon><Clock /></el-icon>{{ row.durationLabel }}
              </span>
              <span v-if="!row.levelText" class="item-meta__item item-meta__muted">人员等级：暂无</span>
            </div>

            <div class="item-sales">
              <div class="item-sales__head">
                <span>已售热度</span>
                <b>{{ row.sales }} 单</b>
              </div>
              <div class="progress" role="progressbar" :aria-valuenow="row.salesPercent" aria-valuemin="0" aria-valuemax="100">
                <i :style="{ width: `${row.salesPercent}%` }" />
              </div>
            </div>

            <div class="item-foot">
              <span class="item-price">
                {{ fenToYuan(row.priceFen) }}<small>/ {{ row.unit }}</small>
              </span>
              <span class="item-detail-link">
                查看详情<el-icon><ArrowRight /></el-icon>
              </span>
            </div>
          </div>
        </article>
      </div>
    </div>

    <div class="vis-pager">
      <el-pagination
        layout="prev, pager, next, total"
        :total="total"
        :page-size="query.pageSize"
        :current-page="query.page"
        @current-change="changePage"
      />
    </div>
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

/* ---------- 用户端服务项目卡片 ---------- */
.item-card {
  cursor: pointer;
}

.item-card:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.item-cover {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 104px;
  padding: 0 18px;
  background: linear-gradient(135deg, var(--tone-bg) 0%, #ffffff 100%);
  border-bottom: 1px solid var(--hs-line-soft);
  overflow: hidden;
}

.item-cover::after {
  content: '';
  position: absolute;
  right: -30px;
  top: -42px;
  width: 124px;
  height: 124px;
  border-radius: 50%;
  background: var(--tone-soft);
  opacity: 0.45;
  pointer-events: none;
}

.item-cover__icon {
  position: relative;
  z-index: 1;
  width: 50px;
  height: 50px;
  border-radius: 15px;
  display: grid;
  place-items: center;
  flex: none;
  color: var(--tone-fg);
  background: #fff;
  border: 1px solid var(--tone-soft);
  box-shadow: 0 8px 18px rgba(15, 23, 42, 0.06);
}

.item-cover__cat {
  position: relative;
  z-index: 1;
  font-size: 13px;
  font-weight: 700;
  color: var(--tone-fg);
  letter-spacing: 0.01em;
}

.item-status {
  position: absolute;
  top: 12px;
  right: 12px;
  z-index: 1;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
  color: var(--st-fg);
}

.item-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 16px 18px 18px;
}

.item-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.item-title-row h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--hs-text);
}

.item-title-row .vis-level {
  flex: none;
  margin-top: 2px;
}

.item-desc {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--hs-text-muted);
  min-height: 40px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.item-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-top: 10px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.item-meta__item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.item-meta__item .el-icon {
  font-size: 14px;
  color: var(--hs-primary);
}

.item-meta__muted {
  color: #94a3b8;
}

.item-sales {
  margin-top: 12px;
  margin-bottom: 14px;
}

.item-sales__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 6px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.item-sales__head b {
  color: var(--hs-text);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.item-foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  padding-top: 14px;
  border-top: 1px dashed var(--hs-line-soft);
}

.item-price {
  color: #dc2626;
  font-size: 21px;
  font-weight: 750;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.item-price small {
  margin-left: 2px;
  font-size: 12px;
  font-weight: 400;
  color: var(--hs-text-muted);
}

.item-detail-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--hs-primary);
  white-space: nowrap;
}

.item-detail-link .el-icon {
  font-size: 12px;
  transition: transform 0.18s ease;
}

.item-card:hover .item-detail-link .el-icon {
  transform: translateX(2px);
}

@media (max-width: 640px) {
  .item-cover {
    height: 92px;
    padding: 0 14px;
  }

  .item-body {
    padding: 14px;
  }
}
</style>
