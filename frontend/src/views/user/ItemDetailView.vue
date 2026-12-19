<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  Box,
  Brush,
  CircleCheck,
  Clock,
  FirstAidKit,
  Food,
  House,
  Medal,
  PriceTag,
  Tools,
  User,
  Van,
} from '@element-plus/icons-vue'
import { getItem, listItems } from '@/api/catalog'
import { useAuthStore } from '@/stores/auth'
import { ITEM_STATUS, SCORE_LEVEL, categoryVisual, scoreLevelTone } from '@/utils/constants'
import { fenToYuan } from '@/utils/format'

/** 服务项目详情：展示公开项目信息，支持直接预约或返回列表 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const CATEGORY_ICONS = { Brush, House, Tools, FirstAidKit, User, Food, Van, Box }
const STATUS_TONES = { success: 'green', warning: 'amber', danger: 'red', primary: 'blue', info: 'slate' }

const item = ref(null)
const related = ref([])
const loading = ref(true)
const notFound = ref(false)

const meta = computed(() => categoryVisual(item.value?.category))
const categoryIcon = computed(() => CATEGORY_ICONS[meta.value.icon] || Box)
const statusText = computed(() => ITEM_STATUS[item.value?.status]?.text || '未知')
const statusTone = computed(() => STATUS_TONES[ITEM_STATUS[item.value?.status]?.type] || 'slate')
const levelText = computed(() => (item.value?.staffLevel ? SCORE_LEVEL[item.value.staffLevel]?.text : ''))
const levelTone = computed(() => scoreLevelTone(item.value?.staffLevel))
const sales = computed(() => Number(item.value?.salesCount) || 0)
const salesPercent = computed(() => {
  if (sales.value <= 0) return 0
  return Math.min(100, Math.max(10, Math.round((sales.value / 100) * 100)))
})
const durationLabel = computed(() => durationText(item.value?.durationMinutes))

const guarantees = ['审核通过项目', '明码标价', '预约上门']

function durationText(minutes) {
  const value = Number(minutes)
  if (!Number.isFinite(value) || value <= 0) return '按次服务'
  if (value >= 60) {
    const hours = value / 60
    return `约 ${Number.isInteger(hours) ? hours : hours.toFixed(1)} 小时`
  }
  return `约 ${value} 分钟`
}

function categoryIconOf(category) {
  const visual = categoryVisual(category)
  return CATEGORY_ICONS[visual.icon] || Box
}

function categoryToneOf(category) {
  return categoryVisual(category).tone
}

async function loadRelated(current) {
  if (!current?.category) {
    related.value = []
    return
  }
  try {
    const data = await listItems({ category: current.category, sort: 'latest', page: 1, pageSize: 4 })
    const list = Array.isArray(data) ? data : data?.records ?? data?.list ?? data?.content ?? []
    related.value = list.filter((entry) => entry.id !== current.id).slice(0, 3)
  } catch {
    related.value = []
  }
}

async function load(id) {
  const numericId = Number(id)
  loading.value = true
  notFound.value = false
  item.value = null
  related.value = []

  if (!Number.isInteger(numericId) || numericId <= 0) {
    loading.value = false
    notFound.value = true
    return
  }

  try {
    const data = await getItem(numericId)
    if (!data) {
      notFound.value = true
      return
    }
    item.value = data
    loadRelated(data)
  } catch {
    notFound.value = true
  } finally {
    loading.value = false
  }
}

function goBooking() {
  if (!item.value?.id) return
  router.push({ path: '/orders/new', query: { itemId: item.value.id } })
}

function goAdminEdit() {
  if (!item.value?.id) return
  router.push(`/admin/items/${item.value.id}/edit`)
}

function goList() {
  router.push('/items')
}

function goDetail(entry) {
  if (!entry?.id) return
  router.push({ name: 'item-detail', params: { id: entry.id } })
}

watch(
  () => route.params.id,
  (id) => load(id),
  { immediate: true },
)
</script>

<template>
  <div class="vis-page detail-page">
    <nav class="detail-crumb" aria-label="面包屑导航">
      <RouterLink to="/">首页</RouterLink>
      <span class="detail-crumb__sep">/</span>
      <RouterLink to="/items">服务项目</RouterLink>
      <span class="detail-crumb__sep">/</span>
      <span class="detail-crumb__current">{{ item?.name || '项目详情' }}</span>
    </nav>

    <div v-loading="loading" class="detail-body">
      <el-empty v-if="!loading && notFound" description="服务项目不存在或已下架">
        <el-button type="primary" @click="goList">返回服务项目列表</el-button>
      </el-empty>

      <template v-else-if="item">
        <section class="detail-hero">
          <div class="detail-cover" :class="`vis-tone-${meta.tone}`">
            <img
              v-if="item.coverUrl"
              :src="item.coverUrl"
              :alt="item.name"
              class="detail-cover__img"
            />
            <span v-else class="detail-cover__icon">
              <el-icon :size="46"><component :is="categoryIcon" /></el-icon>
            </span>
            <span class="vis-status detail-status" :class="`vis-status--${statusTone}`">
              <i class="dot" />{{ statusText }}
            </span>
            <span class="detail-cover__cat">{{ item.category || '未分类' }}</span>
          </div>

          <div class="detail-main">
            <div class="detail-title-row">
              <h1>{{ item.name }}</h1>
              <span v-if="levelText" class="vis-level" :class="`vis-tone-${levelTone}`">
                <el-icon><Medal /></el-icon>{{ levelText }}
              </span>
            </div>
            <p class="detail-summary">{{ item.summary || '专业上门服务，明码标价' }}</p>

            <div class="detail-tags">
              <span class="detail-tag">
                <el-icon><Clock /></el-icon>{{ durationLabel }}
              </span>
              <span class="detail-tag">
                <el-icon><PriceTag /></el-icon>{{ fenToYuan(item.priceFen) }} / {{ item.unit }}
              </span>
              <span class="detail-tag">
                <el-icon><Medal /></el-icon>人员等级：{{ levelText || '暂无' }}
              </span>
            </div>

            <div class="detail-guarantees">
              <span v-for="text in guarantees" :key="text">
                <el-icon><CircleCheck /></el-icon>{{ text }}
              </span>
            </div>

            <div class="detail-sales">
              <div class="detail-sales__head">
                <span>销售热度</span>
                <b>已售 {{ sales }} 单</b>
              </div>
              <div
                class="progress"
                role="progressbar"
                :aria-valuenow="salesPercent"
                aria-valuemin="0"
                aria-valuemax="100"
              >
                <i :style="{ width: `${salesPercent}%` }" />
              </div>
            </div>

            <div class="detail-actions">
              <el-button v-if="auth.isAdmin" type="primary" size="large" @click="goAdminEdit">
                编辑项目
              </el-button>
              <el-button v-else type="primary" size="large" @click="goBooking">
                立即下单<el-icon class="el-icon--right"><ArrowRight /></el-icon>
              </el-button>
              <el-button size="large" @click="goList">
                <el-icon class="el-icon--left"><ArrowLeft /></el-icon>返回列表
              </el-button>
            </div>
          </div>
        </section>

        <section class="detail-grid">
          <el-card shadow="never" class="detail-panel">
            <template #header>
              <span class="detail-panel__title">服务详情</span>
            </template>
            <p class="detail-desc">{{ item.description || item.summary || '暂无详细说明' }}</p>
          </el-card>

          <el-card shadow="never" class="detail-panel">
            <template #header>
              <span class="detail-panel__title">项目信息</span>
            </template>
            <div class="detail-info">
              <div class="detail-info__row">
                <span>服务分类</span>
                <b>{{ item.category || '未分类' }}</b>
              </div>
              <div class="detail-info__row">
                <span>计价单位</span>
                <b>{{ item.unit || '--' }}</b>
              </div>
              <div class="detail-info__row">
                <span>服务时长</span>
                <b>{{ durationLabel }}</b>
              </div>
              <div class="detail-info__row">
                <span>累计销量</span>
                <b>{{ sales }} 单</b>
              </div>
              <div class="detail-info__row">
                <span>人员等级</span>
                <b>{{ levelText || '暂无' }}</b>
              </div>
              <div class="detail-info__row">
                <span>项目状态</span>
                <b>
                  <span class="vis-status" :class="`vis-status--${statusTone}`">
                    <i class="dot" />{{ statusText }}
                  </span>
                </b>
              </div>
            </div>
          </el-card>
        </section>

        <section v-if="related.length" class="detail-related">
          <div class="detail-related__head">
            <h2>同类推荐</h2>
            <el-button link type="primary" @click="goList">
              查看全部<el-icon class="el-icon--right"><ArrowRight /></el-icon>
            </el-button>
          </div>
          <div class="related-grid">
            <article
              v-for="entry in related"
              :key="entry.id"
              class="vis-card related-card"
              role="link"
              tabindex="0"
              :aria-label="`查看 ${entry.name} 详情`"
              @click="goDetail(entry)"
              @keyup.enter="goDetail(entry)"
            >
              <div class="related-card__head">
                <span class="related-card__icon" :class="`vis-tone-${categoryToneOf(entry.category)}`">
                  <el-icon :size="20"><component :is="categoryIconOf(entry.category)" /></el-icon>
                </span>
                <span class="related-card__cat">{{ entry.category || '未分类' }}</span>
              </div>
              <h3>{{ entry.name }}</h3>
              <p>{{ entry.summary || entry.description || '专业上门服务，明码标价' }}</p>
              <div class="related-card__foot">
                <span class="related-price">
                  {{ fenToYuan(entry.priceFen) }}<small>/ {{ entry.unit }}</small>
                </span>
                <span class="related-more">
                  查看详情<el-icon><ArrowRight /></el-icon>
                </span>
              </div>
            </article>
          </div>
        </section>
      </template>
    </div>

    <el-backtop
      class="detail-backtop"
      :right="24"
      :bottom="32"
      :visibility-height="260"
      aria-label="返回顶部"
    />
  </div>
</template>

<style scoped>
.detail-crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
  font-size: 12.5px;
  color: var(--hs-text-muted);
}

.detail-backtop {
  --el-backtop-bg-color: #fff;
  --el-backtop-text-color: var(--hs-primary);
  --el-backtop-hover-bg-color: var(--hs-primary-50);
  border: 1px solid var(--hs-line);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.12);
}

.detail-crumb a {
  color: var(--hs-text-muted);
  transition: color 0.18s ease;
}

.detail-crumb a:hover {
  color: var(--hs-primary);
}

.detail-crumb__sep {
  color: #cbd5e1;
}

.detail-crumb__current {
  color: var(--hs-text);
  font-weight: 600;
}

.detail-body {
  min-height: 360px;
}

.detail-hero {
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  box-shadow: var(--hs-shadow);
  overflow: hidden;
}

.detail-cover {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 300px;
  background: linear-gradient(135deg, var(--tone-bg) 0%, #ffffff 100%);
  border-right: 1px solid var(--hs-line-soft);
  overflow: hidden;
}

.detail-cover::after {
  content: '';
  position: absolute;
  right: -70px;
  top: -80px;
  width: 220px;
  height: 220px;
  border-radius: 50%;
  background: var(--tone-soft);
  opacity: 0.45;
  pointer-events: none;
}

.detail-cover__img {
  width: 100%;
  height: 100%;
  min-height: 300px;
  object-fit: cover;
  display: block;
}

.detail-cover__icon {
  position: relative;
  z-index: 1;
  width: 96px;
  height: 96px;
  border-radius: 28px;
  display: grid;
  place-items: center;
  color: var(--tone-fg);
  background: #fff;
  border: 1px solid var(--tone-soft);
  box-shadow: 0 14px 30px rgba(15, 23, 42, 0.08);
}

.detail-status {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 1;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
}

.detail-cover__cat {
  position: absolute;
  left: 16px;
  bottom: 16px;
  z-index: 1;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--tone-soft);
  color: var(--tone-fg);
  font-size: 12.5px;
  font-weight: 700;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
}

.detail-main {
  padding: 26px 28px;
  min-width: 0;
}

.detail-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.detail-title-row h1 {
  margin: 0;
  font-size: 26px;
  line-height: 1.3;
  letter-spacing: -0.02em;
  color: var(--hs-text);
}

.detail-summary {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: var(--hs-text-muted);
}

.detail-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.detail-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 999px;
  background: #f8fafc;
  border: 1px solid var(--hs-line-soft);
  color: var(--hs-text-2);
  font-size: 12.5px;
  font-weight: 600;
}

.detail-tag .el-icon {
  color: var(--hs-primary);
  font-size: 14px;
}

.detail-guarantees {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 12px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.detail-guarantees span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.detail-guarantees .el-icon {
  color: var(--hs-green);
  font-size: 14px;
}

.detail-sales {
  margin-top: 18px;
}

.detail-sales__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 6px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.detail-sales__head b {
  color: var(--hs-text);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.detail-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px dashed var(--hs-line-soft);
}

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 16px;
  margin-top: 16px;
}

.detail-panel {
  border-radius: var(--hs-radius);
}

.detail-panel__title {
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.detail-desc {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.85;
  color: var(--hs-text-2);
  white-space: pre-line;
}

.detail-info {
  display: flex;
  flex-direction: column;
}

.detail-info__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 0;
  font-size: 13px;
}

.detail-info__row + .detail-info__row {
  border-top: 1px dashed var(--hs-line-soft);
}

.detail-info__row > span {
  color: var(--hs-text-muted);
}

.detail-info__row b {
  color: var(--hs-text);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.detail-related {
  margin-top: 26px;
}

.detail-related__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.detail-related__head h2 {
  margin: 0;
  font-size: 18px;
  letter-spacing: -0.01em;
  color: var(--hs-text);
}

.related-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.related-card {
  padding: 16px;
  cursor: pointer;
}

.related-card:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.related-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.related-card__icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: grid;
  place-items: center;
  background: var(--tone-bg);
  color: var(--tone-fg);
}

.related-card__cat {
  font-size: 12px;
  font-weight: 700;
  color: var(--hs-text-muted);
}

.related-card h3 {
  margin: 12px 0 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.related-card p {
  margin: 5px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--hs-text-muted);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 40px;
}

.related-card__foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--hs-line-soft);
}

.related-price {
  color: #dc2626;
  font-size: 18px;
  font-weight: 750;
  font-variant-numeric: tabular-nums;
}

.related-price small {
  margin-left: 2px;
  font-size: 11.5px;
  font-weight: 400;
  color: var(--hs-text-muted);
}

.related-more {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--hs-primary);
}

@media (max-width: 900px) {
  .detail-hero {
    grid-template-columns: 1fr;
  }

  .detail-cover {
    min-height: 180px;
    border-right: none;
    border-bottom: 1px solid var(--hs-line-soft);
  }

  .detail-cover__img {
    min-height: 180px;
    max-height: 220px;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }

  .related-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .detail-main {
    padding: 18px 16px;
  }

  .detail-title-row h1 {
    font-size: 21px;
  }

  .related-grid {
    grid-template-columns: 1fr;
  }

  .detail-actions :deep(.el-button) {
    flex: 1 1 auto;
    margin-left: 0;
  }
}
</style>
