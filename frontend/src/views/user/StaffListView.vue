<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight,
  Box,
  Brush,
  Female,
  FirstAidKit,
  Food,
  Grid,
  House,
  Male,
  Medal,
  Search,
  Sort,
  Tools,
  Trophy,
  User,
  Van,
} from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import { useList } from '@/composables/useList'
import { listStaff, listAdminStaff, deleteStaff } from '@/api/staff'
import {
  GENDER,
  SCORE_LEVEL,
  SERVICE_TYPES,
  STAFF_STATUS,
  categoryVisual,
  scoreLevelTone,
  splitSkills,
} from '@/utils/constants'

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

/* ---------- 用户端可视化展示（仅调整展示，筛选 / 排序 / 分页逻辑不变） ---------- */
const CATEGORY_ICONS = { Brush, House, Tools, FirstAidKit, User, Food, Van, Box }
const AVATAR_TONES = ['blue', 'teal', 'amber', 'violet']
const STAFF_STATUS_TONES = {
  IDLE: 'green',
  BOOKED: 'amber',
  SERVED: 'blue',
  PENDING_REVIEW: 'slate',
  REJECTED: 'red',
}

const SORT_OPTIONS = [
  { value: 'rank', label: '综合排名', icon: Trophy },
  { value: 'default', label: '默认排序', icon: Sort },
]

const serviceTypeChips = computed(() => [
  { value: '', label: '全部', icon: Grid, tone: 'slate' },
  ...SERVICE_TYPES.map((type) => {
    const meta = categoryVisual(type)
    return {
      value: type,
      label: type,
      icon: CATEGORY_ICONS[meta.icon] || Box,
      tone: meta.tone,
    }
  }),
])

const sortLabel = computed(() => SORT_OPTIONS.find((opt) => opt.value === query.sort)?.label || '综合排名')

const cardRows = computed(() =>
  rows.value.map((row, index) => {
    const rating = Number(row.rating)
    const hasRating = Number.isFinite(rating) && rating > 0
    const skills = splitSkills(row.serviceType).map((skill) => {
      const meta = categoryVisual(skill)
      return {
        label: skill,
        icon: CATEGORY_ICONS[meta.icon] || Box,
        tone: meta.tone,
      }
    })
    const level = row.level && SCORE_LEVEL[row.level]
    return {
      ...row,
      avatarText: String(row.name || '服').trim().slice(0, 1) || '服',
      avatarTone: AVATAR_TONES[index % AVATAR_TONES.length],
      genderText: GENDER[row.gender]?.text || '',
      genderIcon: row.gender === 'FEMALE' ? Female : row.gender === 'MALE' ? Male : null,
      levelText: level ? row.levelLabel || level.text : '',
      levelTone: scoreLevelTone(row.level),
      skills,
      hasRating,
      ratingText: hasRating ? String(Number(rating.toFixed(2))) : '暂无',
      ratingPercent: hasRating ? Math.min(100, Math.round((rating / 5) * 100)) : 0,
      statusText: STAFF_STATUS[row.status]?.text || '未知',
      statusTone: STAFF_STATUS_TONES[row.status] || 'slate',
      isIdle: row.status === 'IDLE',
    }
  }),
)

function selectServiceType(value) {
  query.serviceType = value
  search()
}

function selectSort(value) {
  if (query.sort === value) return
  query.sort = value
  search()
}

function goDetail(row) {
  if (!row?.id) return
  router.push({ name: 'staff-detail', params: { id: row.id } })
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除人员「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteStaff(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<template>
  <!-- 管理端：保持原有表格与行内操作不变 -->
  <div v-if="isAdmin">
    <PageHeader
      title="服务人员"
      description="管理服务人员档案与状态"
    >
      <template #actions>
        <el-button type="primary" @click="router.push('/admin/staffs/new')">新增人员</el-button>
      </template>
    </PageHeader>

    <el-card shadow="never" class="card">
      <el-form :inline="true" :model="query" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="姓名 / 电话" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="服务类型">
          <el-select v-model="query.serviceType" placeholder="全部" clearable style="width: 150px">
            <el-option v-for="t in SERVICE_TYPES" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in STAFF_STATUS" :key="k" :label="v.text" :value="k" />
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
        <el-table-column prop="phone" label="电话" width="130" />
        <el-table-column prop="serviceType" label="服务类型" min-width="140" />
        <el-table-column prop="yearsOfExperience" label="从业年限" width="100" />
        <el-table-column label="评分" width="80">
          <template #default="{ row }">{{ row.rating ?? '暂无' }}</template>
        </el-table-column>
        <el-table-column prop="servedCount" label="服务次数" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusTag :dict="STAFF_STATUS" :code="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="router.push(`/admin/staffs/${row.id}/edit`)">编辑</el-button>
            <el-button
              link
              type="primary"
              @click="router.push({ path: '/admin/staff-schedules', query: { staffId: row.id } })"
            >
              排班
            </el-button>
            <el-button
              link
              type="primary"
              @click="router.push({ path: '/admin/incomes', query: { staffId: row.id } })"
            >
              结算
            </el-button>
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

  <!-- 用户端：人员卡片可视化展示 -->
  <div v-else class="vis-page">
    <PageHeader title="服务人员" description="只有审核通过且未拉黑的人员才对游客公开" />

    <section class="vis-panel">
      <div class="vis-toolbar">
        <div class="vis-search">
          <el-input
            v-model="query.keyword"
            placeholder="搜索人员姓名"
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

      <div class="vis-chips" role="group" aria-label="服务类型筛选">
        <button
          v-for="chip in serviceTypeChips"
          :key="chip.value || 'all'"
          type="button"
          class="vis-chip"
          :class="[{ 'is-active': query.serviceType === chip.value }, `vis-tone-${chip.tone}`]"
          @click="selectServiceType(chip.value)"
        >
          <el-icon><component :is="chip.icon" /></el-icon>{{ chip.label }}
        </button>
        <el-button link class="vis-reset" @click="reset">重置筛选</el-button>
      </div>
    </section>

    <div class="vis-result">
      <span>共 <b>{{ total }}</b> 位服务人员</span>
      <span class="vis-result__divider" />
      <span>当前类型：<b>{{ query.serviceType || '全部' }}</b></span>
      <span class="vis-result__divider" />
      <span>排序：<b>{{ sortLabel }}</b></span>
    </div>

    <div v-loading="loading" class="vis-body">
      <el-empty v-if="!loading && cardRows.length === 0" description="暂无符合条件的服务人员" />
      <div v-else class="vis-grid">
        <article
          v-for="row in cardRows"
          :key="row.id"
          class="vis-card staff-card"
          role="link"
          tabindex="0"
          :aria-label="`查看 ${row.name} 详情`"
          @click="goDetail(row)"
          @keyup.enter="goDetail(row)"
        >
          <div class="staff-head">
            <span class="vis-avatar" :class="`vis-avatar--${row.avatarTone}`">{{ row.avatarText }}</span>
            <div class="staff-head__main">
              <div class="staff-name-row">
                <h3>{{ row.name }}</h3>
                <span v-if="row.genderText" class="vis-gender">
                  <el-icon v-if="row.genderIcon"><component :is="row.genderIcon" /></el-icon>
                  {{ row.genderText }}
                </span>
              </div>
              <div class="staff-badges">
                <span v-if="row.levelText" class="vis-level" :class="`vis-tone-${row.levelTone}`">
                  <el-icon><Medal /></el-icon>{{ row.levelText }}
                </span>
                <span v-else class="vis-level vis-tone-slate">暂无等级</span>
              </div>
            </div>
            <span class="vis-status staff-status" :class="`vis-status--${row.statusTone}`" title="当前接单状态">
              <i class="dot" :class="{ 'is-pulse': row.isIdle }" />{{ row.statusText }}
            </span>
          </div>

          <div class="staff-skills" aria-label="技能标签">
            <span
              v-for="skill in row.skills"
              :key="skill.label"
              class="staff-skill"
              :class="`vis-tone-${skill.tone}`"
            >
              <el-icon><component :is="skill.icon" /></el-icon>{{ skill.label }}
            </span>
            <span v-if="row.skills.length === 0" class="staff-skill vis-tone-slate">
              <el-icon><Box /></el-icon>其他
            </span>
          </div>

          <p v-if="row.intro" class="staff-intro">{{ row.intro }}</p>

          <div class="staff-rating">
            <div class="staff-stars" role="img" :aria-label="`历史服务评分 ${row.ratingText}`">
              <span class="staff-stars__base">★★★★★</span>
              <span class="staff-stars__fill" :style="{ width: `${row.ratingPercent}%` }">★★★★★</span>
            </div>
            <b class="staff-rating__score">{{ row.ratingText }}</b>
            <span class="staff-rating__label">{{ row.hasRating ? '历史服务评分' : '暂无评分' }}</span>
          </div>

          <div class="staff-stats">
            <div class="staff-stat">
              <span>服务次数</span>
              <b>{{ row.servedCount ?? 0 }} 次</b>
            </div>
            <div class="staff-stat">
              <span>从业年限</span>
              <b>{{ row.yearsOfExperience ?? 0 }} 年</b>
            </div>
          </div>

          <div class="staff-foot">
            <span class="staff-detail-link">
              查看详情<el-icon><ArrowRight /></el-icon>
            </span>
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

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

/* ---------- 用户端服务人员卡片 ---------- */
.staff-card {
  padding: 18px;
  gap: 12px;
  cursor: pointer;
}

.staff-card:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.staff-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: -4px;
}

.staff-detail-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--hs-primary);
  white-space: nowrap;
}

.staff-detail-link .el-icon {
  font-size: 12px;
  transition: transform 0.18s ease;
}

.staff-card:hover .staff-detail-link .el-icon {
  transform: translateX(2px);
}

.staff-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.vis-avatar {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  flex: none;
  color: #fff;
  font-size: 20px;
  font-weight: 700;
  box-shadow: 0 8px 16px rgba(37, 99, 235, 0.16);
}

.vis-avatar--blue {
  background: linear-gradient(135deg, #3b82f6, #0d9488);
}

.vis-avatar--teal {
  background: linear-gradient(135deg, #0d9488, #22c55e);
  box-shadow: 0 8px 16px rgba(13, 148, 136, 0.18);
}

.vis-avatar--amber {
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  box-shadow: 0 8px 16px rgba(245, 158, 11, 0.18);
}

.vis-avatar--violet {
  background: linear-gradient(135deg, #8b5cf6, #ec4899);
  box-shadow: 0 8px 16px rgba(139, 92, 246, 0.18);
}

.staff-head__main {
  flex: 1;
  min-width: 0;
}

.staff-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.staff-name-row h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--hs-text);
}

.vis-gender {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.6;
}

.vis-gender .el-icon {
  font-size: 11px;
}

.staff-badges {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 6px;
}

.staff-status {
  flex: none;
  margin-top: 2px;
}

.staff-skills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.staff-skill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--tone-bg);
  color: var(--tone-fg);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.5;
}

.staff-skill .el-icon {
  font-size: 13px;
}

.staff-intro {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--hs-text-muted);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.staff-rating {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 11px;
  border-radius: 10px;
  background: #fffbeb;
  border: 1px solid #fef3c7;
}

.staff-stars {
  position: relative;
  display: inline-block;
  font-size: 15px;
  line-height: 1;
  letter-spacing: 1px;
  white-space: nowrap;
}

.staff-stars__base {
  color: #e2e8f0;
}

.staff-stars__fill {
  position: absolute;
  left: 0;
  top: 0;
  overflow: hidden;
  white-space: nowrap;
  color: #f59e0b;
}

.staff-rating__score {
  font-size: 15px;
  font-weight: 750;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

.staff-rating__label {
  margin-left: auto;
  font-size: 11.5px;
  color: #b45309;
  opacity: 0.8;
}

.staff-stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px dashed var(--hs-line-soft);
}

.staff-stat {
  background: #f8fafc;
  border-radius: 10px;
  padding: 8px 10px;
}

.staff-stat span {
  display: block;
  font-size: 11.5px;
  color: var(--hs-text-muted);
}

.staff-stat b {
  display: block;
  margin-top: 2px;
  font-size: 14px;
  font-weight: 700;
  color: var(--hs-text);
  font-variant-numeric: tabular-nums;
}

@media (max-width: 640px) {
  .staff-card {
    padding: 14px;
  }
}
</style>
