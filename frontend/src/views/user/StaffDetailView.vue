<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  Box,
  Brush,
  CircleCheck,
  Female,
  FirstAidKit,
  Food,
  House,
  Male,
  Medal,
  Tools,
  User,
  Van,
} from '@element-plus/icons-vue'
import { getStaff } from '@/api/staff'
import { useAuthStore } from '@/stores/auth'
import {
  GENDER,
  SCORE_LEVEL,
  STAFF_STATUS,
  categoryVisual,
  scoreLevelTone,
  splitSkills,
} from '@/utils/constants'

/** 服务人员详情：展示公开人员档案、技能、等级、状态与评分信息 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const CATEGORY_ICONS = { Brush, House, Tools, FirstAidKit, User, Food, Van, Box }
const AVATAR_TONES = ['blue', 'teal', 'amber', 'violet']
const STAFF_STATUS_TONES = {
  IDLE: 'green',
  BOOKED: 'amber',
  SERVED: 'blue',
  PENDING_REVIEW: 'slate',
  REJECTED: 'red',
}

const staff = ref(null)
const loading = ref(true)
const notFound = ref(false)

const guarantees = ['资料人工审核', '平台审核通过', '评分公开']

const statusText = computed(() => STAFF_STATUS[staff.value?.status]?.text || '未知')
const statusTone = computed(() => STAFF_STATUS_TONES[staff.value?.status] || 'slate')
const isIdle = computed(() => staff.value?.status === 'IDLE')
const genderText = computed(() => GENDER[staff.value?.gender]?.text || '')
const genderIcon = computed(() => {
  if (staff.value?.gender === 'FEMALE') return Female
  if (staff.value?.gender === 'MALE') return Male
  return null
})
const levelText = computed(() => {
  const current = staff.value
  if (!current?.level) return ''
  return current.levelLabel || SCORE_LEVEL[current.level]?.text || ''
})
const levelTone = computed(() => scoreLevelTone(staff.value?.level))
const rating = computed(() => Number(staff.value?.rating))
const hasRating = computed(() => Number.isFinite(rating.value) && rating.value > 0)
const ratingText = computed(() => (hasRating.value ? String(Number(rating.value.toFixed(2))) : '暂无'))
const ratingPercent = computed(() =>
  hasRating.value ? Math.min(100, Math.round((rating.value / 5) * 100)) : 0,
)
const skills = computed(() =>
  splitSkills(staff.value?.serviceType).map((skill) => {
    const meta = categoryVisual(skill)
    return {
      label: skill,
      icon: CATEGORY_ICONS[meta.icon] || Box,
      tone: meta.tone,
    }
  }),
)
const avatarText = computed(() => String(staff.value?.name || '服').trim().slice(0, 1) || '服')
const avatarTone = computed(() => AVATAR_TONES[(Number(staff.value?.id) || 0) % AVATAR_TONES.length])

async function load(id) {
  const numericId = Number(id)
  loading.value = true
  notFound.value = false
  staff.value = null

  if (!Number.isInteger(numericId) || numericId <= 0) {
    loading.value = false
    notFound.value = true
    return
  }

  try {
    const data = await getStaff(numericId)
    if (!data) {
      notFound.value = true
      return
    }
    staff.value = data
  } catch {
    notFound.value = true
  } finally {
    loading.value = false
  }
}

function goList() {
  router.push('/staffs')
}

function goItems() {
  router.push('/items')
}

/** B-06：指定该人员下单，订单表单自动预选上门人员 */
function goOrder() {
  if (!staff.value?.id) return
  router.push({ path: '/orders/new', query: { staffId: staff.value.id } })
}

function goAdminEdit() {
  if (!staff.value?.id) return
  router.push(`/admin/staffs/${staff.value.id}/edit`)
}

watch(
  () => route.params.id,
  (id) => load(id),
  { immediate: true },
)
</script>

<template>
  <div class="vis-page staff-detail-page">
    <nav class="detail-crumb" aria-label="面包屑导航">
      <RouterLink to="/">首页</RouterLink>
      <span class="detail-crumb__sep">/</span>
      <RouterLink to="/staffs">服务人员</RouterLink>
      <span class="detail-crumb__sep">/</span>
      <span class="detail-crumb__current">{{ staff?.name || '人员详情' }}</span>
    </nav>

    <div v-loading="loading" class="detail-body">
      <el-empty v-if="!loading && notFound" description="服务人员不存在或暂未公开">
        <el-button type="primary" @click="goList">返回服务人员列表</el-button>
      </el-empty>

      <template v-else-if="staff">
        <section class="staff-hero">
          <div class="staff-profile">
            <span class="staff-profile__avatar" :class="`vis-avatar--${avatarTone}`">{{ avatarText }}</span>
            <span class="staff-profile__role">认证服务人员</span>
            <span class="vis-status staff-profile__status" :class="`vis-status--${statusTone}`">
              <i class="dot" :class="{ 'is-pulse': isIdle }" />{{ statusText }}
            </span>
          </div>

          <div class="staff-main">
            <div class="staff-title-row">
              <h1>{{ staff.name }}</h1>
              <span v-if="genderText" class="staff-gender">
                <el-icon v-if="genderIcon"><component :is="genderIcon" /></el-icon>{{ genderText }}
              </span>
              <span v-if="levelText" class="vis-level" :class="`vis-tone-${levelTone}`">
                <el-icon><Medal /></el-icon>{{ levelText }}
              </span>
              <span v-else class="vis-level vis-tone-slate">暂无等级</span>
            </div>

            <p class="staff-summary">{{ staff.intro || '这位服务人员暂未填写自我介绍' }}</p>

            <div class="staff-skills" aria-label="技能标签">
              <span
                v-for="skill in skills"
                :key="skill.label"
                class="staff-skill"
                :class="`vis-tone-${skill.tone}`"
              >
                <el-icon><component :is="skill.icon" /></el-icon>{{ skill.label }}
              </span>
              <span v-if="skills.length === 0" class="staff-skill vis-tone-slate">
                <el-icon><Box /></el-icon>其他
              </span>
            </div>

            <div class="staff-rating">
              <div class="staff-stars" role="img" :aria-label="`历史服务评分 ${ratingText}`">
                <span class="staff-stars__base">★★★★★</span>
                <span class="staff-stars__fill" :style="{ width: `${ratingPercent}%` }">★★★★★</span>
              </div>
              <b class="staff-rating__score">{{ ratingText }}</b>
              <span class="staff-rating__label">{{ hasRating ? '历史服务评分' : '暂无评分' }}</span>
            </div>

            <div class="staff-guarantees">
              <span v-for="text in guarantees" :key="text">
                <el-icon><CircleCheck /></el-icon>{{ text }}
              </span>
            </div>

            <div class="staff-actions">
              <el-button v-if="auth.isAdmin" type="primary" size="large" @click="goAdminEdit">
                编辑人员
              </el-button>
              <template v-else>
                <el-button type="primary" size="large" @click="goOrder">
                  选 TA 下单<el-icon class="el-icon--right"><ArrowRight /></el-icon>
                </el-button>
                <el-button size="large" @click="goItems">浏览服务项目</el-button>
              </template>
              <el-button size="large" @click="goList">
                <el-icon class="el-icon--left"><ArrowLeft /></el-icon>返回列表
              </el-button>
            </div>
          </div>
        </section>

        <section class="staff-grid">
          <el-card shadow="never" class="staff-panel">
            <template #header>
              <span class="staff-panel__title">个人简介</span>
            </template>
            <p class="staff-intro-full">{{ staff.intro || '暂无自我介绍' }}</p>
          </el-card>

          <el-card shadow="never" class="staff-panel">
            <template #header>
              <span class="staff-panel__title">人员信息</span>
            </template>
            <div class="staff-info">
              <div class="staff-info__row">
                <span>服务类型</span>
                <b>{{ staff.serviceType || '--' }}</b>
              </div>
              <div class="staff-info__row">
                <span>从业年限</span>
                <b>{{ staff.yearsOfExperience ?? 0 }} 年</b>
              </div>
              <div class="staff-info__row">
                <span>服务次数</span>
                <b>{{ staff.servedCount ?? 0 }} 次</b>
              </div>
              <div class="staff-info__row">
                <span>历史评分</span>
                <b>{{ ratingText }}</b>
              </div>
              <div class="staff-info__row">
                <span>人员等级</span>
                <b>{{ levelText || '暂无' }}</b>
              </div>
              <div class="staff-info__row">
                <span>接单状态</span>
                <b>
                  <span class="vis-status" :class="`vis-status--${statusTone}`">
                    <i class="dot" :class="{ 'is-pulse': isIdle }" />{{ statusText }}
                  </span>
                </b>
              </div>
              <div class="staff-info__row">
                <span>入职日期</span>
                <b>{{ staff.hireDate || '--' }}</b>
              </div>
            </div>
          </el-card>
        </section>
      </template>
    </div>

    <el-backtop
      class="staff-backtop"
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

.staff-hero {
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  box-shadow: var(--hs-shadow);
  overflow: hidden;
}

.staff-profile {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  min-height: 300px;
  padding: 24px;
  background: linear-gradient(160deg, #eff6ff 0%, #ffffff 65%);
  border-right: 1px solid var(--hs-line-soft);
  overflow: hidden;
}

.staff-profile::after {
  content: '';
  position: absolute;
  right: -70px;
  top: -80px;
  width: 220px;
  height: 220px;
  border-radius: 50%;
  background: var(--hs-primary-100);
  opacity: 0.45;
  pointer-events: none;
}

.staff-profile__avatar {
  position: relative;
  z-index: 1;
  width: 104px;
  height: 104px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 38px;
  font-weight: 700;
  box-shadow: 0 16px 32px rgba(37, 99, 235, 0.2);
}

.vis-avatar--blue {
  background: linear-gradient(135deg, #3b82f6, #0d9488);
}

.vis-avatar--teal {
  background: linear-gradient(135deg, #0d9488, #22c55e);
  box-shadow: 0 16px 32px rgba(13, 148, 136, 0.22);
}

.vis-avatar--amber {
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  box-shadow: 0 16px 32px rgba(245, 158, 11, 0.22);
}

.vis-avatar--violet {
  background: linear-gradient(135deg, #8b5cf6, #ec4899);
  box-shadow: 0 16px 32px rgba(139, 92, 246, 0.22);
}

.staff-profile__role {
  position: relative;
  z-index: 1;
  padding: 4px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--hs-primary-100);
  color: var(--hs-primary-ink);
  font-size: 12.5px;
  font-weight: 700;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
}

.staff-profile__status {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 1;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
}

.staff-main {
  padding: 26px 28px;
  min-width: 0;
}

.staff-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.staff-title-row h1 {
  margin: 0;
  font-size: 26px;
  line-height: 1.3;
  letter-spacing: -0.02em;
  color: var(--hs-text);
}

.staff-gender {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 2px 9px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  font-size: 12px;
  font-weight: 600;
}

.staff-gender .el-icon {
  font-size: 12px;
}

.staff-summary {
  margin: 10px 0 0;
  font-size: 14px;
  line-height: 1.8;
  color: var(--hs-text-muted);
}

.staff-skills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}

.staff-skill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 11px;
  border-radius: 999px;
  background: var(--tone-bg);
  color: var(--tone-fg);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.5;
}

.staff-skill .el-icon {
  font-size: 14px;
}

.staff-rating {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fffbeb;
  border: 1px solid #fef3c7;
}

.staff-stars {
  position: relative;
  display: inline-block;
  font-size: 16px;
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
  font-size: 16px;
  font-weight: 750;
  color: #b45309;
  font-variant-numeric: tabular-nums;
}

.staff-rating__label {
  margin-left: auto;
  font-size: 12px;
  color: #b45309;
  opacity: 0.8;
}

.staff-guarantees {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 12px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.staff-guarantees span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.staff-guarantees .el-icon {
  color: var(--hs-green);
  font-size: 14px;
}

.staff-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px dashed var(--hs-line-soft);
}

.staff-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 16px;
  margin-top: 16px;
}

.staff-panel {
  border-radius: var(--hs-radius);
}

.staff-panel__title {
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.staff-intro-full {
  margin: 0;
  font-size: 13.5px;
  line-height: 1.85;
  color: var(--hs-text-2);
  white-space: pre-line;
}

.staff-info {
  display: flex;
  flex-direction: column;
}

.staff-info__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 0;
  font-size: 13px;
}

.staff-info__row + .staff-info__row {
  border-top: 1px dashed var(--hs-line-soft);
}

.staff-info__row > span {
  color: var(--hs-text-muted);
}

.staff-info__row b {
  color: var(--hs-text);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.staff-backtop {
  --el-backtop-bg-color: #fff;
  --el-backtop-text-color: var(--hs-primary);
  --el-backtop-hover-bg-color: var(--hs-primary-50);
  border: 1px solid var(--hs-line);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.12);
}

@media (max-width: 900px) {
  .staff-hero {
    grid-template-columns: 1fr;
  }

  .staff-profile {
    min-height: 200px;
    border-right: none;
    border-bottom: 1px solid var(--hs-line-soft);
  }

  .staff-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .staff-main {
    padding: 18px 16px;
  }

  .staff-title-row h1 {
    font-size: 21px;
  }

  .staff-actions :deep(.el-button) {
    flex: 1 1 auto;
    margin-left: 0;
  }
}
</style>
