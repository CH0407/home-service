<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Calendar,
  ChatDotRound,
  CircleCheck,
  Clock,
  Grid,
  List,
  Star,
  Wallet,
} from '@element-plus/icons-vue'
import { listItems, listCategories } from '@/api/catalog'
import { listStaff } from '@/api/staff'
import { useAuthStore } from '@/stores/auth'
import { fenToYuan } from '@/utils/format'
import { categoryImage, SCORE_LEVEL } from '@/utils/constants'

/** 公开首页：Hero / 服务保障 / 热门服务 / 服务团队 / 四步流程 / CTA */
const router = useRouter()
const auth = useAuthStore()
const items = ref([])
const categories = ref([])
const staffList = ref([])
const totals = ref({ items: 0, staff: 0 })
const loading = ref(false)

const guarantees = [
  { title: '资料人工审核', desc: '姓名、证件与资质材料由平台审核', tone: 'ico-blue', icon: CircleCheck },
  { title: '价格与时长透明', desc: '计价类型、数量与预计服务时长下单前可见', tone: 'ico-teal', icon: Wallet },
  { title: '平台担保交易', desc: '接单后支付，未支付不能开始服务', tone: 'ico-amber', icon: Clock },
  { title: '7 天售后保障', desc: '售后工单 24 小时内首次响应', tone: 'ico-green', icon: ChatDotRound },
]

const steps = [
  { no: '01', title: '选择服务', desc: '按分类浏览项目与价格', tone: 'ico-blue', icon: Grid },
  { no: '02', title: '预约上门', desc: '选择地址与上门时间下单', tone: 'ico-teal', icon: Calendar },
  { no: '03', title: '人员接单', desc: '确认接单后在线支付', tone: 'ico-amber', icon: List },
  { no: '04', title: '完成评价', desc: '服务完成后确认与评价', tone: 'ico-green', icon: Star },
]

const topItems = computed(() => items.value.slice(0, 6))
const topStaff = computed(() => staffList.value.slice(0, 4))

const averageRating = computed(() => {
  const ratings = staffList.value
    .map((staff) => Number(staff.rating))
    .filter((value) => Number.isFinite(value) && value > 0)
  if (ratings.length === 0) return '--'
  const avg = ratings.reduce((sum, value) => sum + value, 0) / ratings.length
  return `${avg.toFixed(1)} / 5.0`
})

const heroStats = computed(() => [
  { value: totals.value.staff || '--', label: '认证服务人员' },
  { value: totals.value.items || '--', label: '上架服务项目' },
  { value: averageRating.value, label: '平均服务评分' },
])

function durationText(minutes) {
  const value = Number(minutes)
  if (!Number.isFinite(value) || value <= 0) return '按次服务'
  if (value >= 60) {
    const hours = value / 60
    return `约 ${Number.isInteger(hours) ? hours : hours.toFixed(1)} 小时`
  }
  return `约 ${value} 分钟`
}

function staffLevelText(staff) {
  if (staff.levelLabel) return staff.levelLabel
  return SCORE_LEVEL[staff.level]?.text || ''
}

function staffTone(index) {
  return ['av-blue', 'av-teal', 'av-violet', 'av-amber'][index % 4]
}

async function load() {
  loading.value = true
  try {
    const [itemPage, categoryList, staffPage] = await Promise.all([
      listItems({ page: 1, pageSize: 6 }),
      listCategories(),
      listStaff({ page: 1, pageSize: 4 }),
    ])
    items.value = itemPage?.records ?? itemPage?.list ?? []
    categories.value = categoryList ?? []
    staffList.value = staffPage?.records ?? staffPage?.list ?? []
    totals.value = {
      items: Number(itemPage?.total ?? items.value.length),
      staff: Number(staffPage?.total ?? staffList.value.length),
    }
  } catch {
    // 后端接口尚未实现时保持空态，页面仍可正常浏览
  } finally {
    loading.value = false
  }
}

function goOrder(item) {
  if (!item?.id) return
  router.push({ path: '/orders/new', query: { itemId: item.id } })
}

function goDetail(item) {
  if (!item?.id) return
  router.push({ name: 'item-detail', params: { id: item.id } })
}

function goStaffDetail(staff) {
  if (!staff?.id) return
  router.push({ name: 'staff-detail', params: { id: staff.id } })
}

onMounted(load)
</script>

<template>
  <div class="home">
    <!-- Hero -->
    <section class="hero-wrap">
      <div class="hero">
        <div class="hero-copy">
          <span class="pill">
            <el-icon><CircleCheck /></el-icon>已审核人员 · 明码标价 · 预约上门
          </span>
          <h1>把家务交给<br /><em>专业的人</em></h1>
          <p class="lead">
            保洁清洗、家电维修、母婴护理、老人陪护、烹饪保姆、搬家搬运，一站式预约上门服务。
          </p>
          <div class="hero-actions">
            <el-button type="primary" class="btn-lg" @click="router.push('/items')">
              浏览服务项目<el-icon class="el-icon--right"><ArrowRight /></el-icon>
            </el-button>
            <el-button v-if="!auth.isLoggedIn" class="btn-lg" @click="router.push('/register')">免费注册</el-button>
            <el-button v-else class="btn-lg" @click="router.push('/dashboard')">进入工作台</el-button>
          </div>
          <div class="hero-stats">
            <div v-for="stat in heroStats" :key="stat.label">
              <strong>{{ stat.value }}</strong>
              <span>{{ stat.label }}</span>
            </div>
          </div>
        </div>

        <div class="hero-visual">
          <figure class="hero-photo">
            <img src="/images/home/hero.jpg" alt="家政服务人员携带清洁工具上门服务" width="1280" height="720" />
          </figure>
          <div class="float-card float-card--top">
            <span class="row-ico ico-green">
              <el-icon :size="16"><CircleCheck /></el-icon>
            </span>
            <div>
              <strong>资料审核人员</strong>
              <small>入驻审核通过后才公开</small>
            </div>
          </div>
          <div class="float-card float-card--bottom">
            <span class="row-ico ico-blue">
              <el-icon :size="16"><Clock /></el-icon>
            </span>
            <div>
              <strong>服务时间 08:00 - 21:00</strong>
              <small>最快当天上门</small>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 服务保障 -->
    <section class="trust">
      <div class="trust-grid">
        <div v-for="g in guarantees" :key="g.title" class="trust-card">
          <span class="row-ico" :class="g.tone">
            <el-icon :size="18"><component :is="g.icon" /></el-icon>
          </span>
          <div>
            <h3>{{ g.title }}</h3>
            <p>{{ g.desc }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- 热门服务 -->
    <section class="section" id="services">
      <div class="sec-head">
        <div>
          <p class="eyebrow">精选服务</p>
          <h2>热门服务</h2>
          <p class="sec-sub">按分类浏览项目与价格，下单前明码标价</p>
        </div>
        <el-button class="btn-sm" @click="router.push('/items')">
          查看全部<el-icon class="el-icon--right"><ArrowRight /></el-icon>
        </el-button>
      </div>

      <el-skeleton v-if="loading" :rows="6" animated />
      <el-empty v-else-if="topItems.length === 0" description="暂无上架的服务项目" />
      <div v-else class="svc-grid">
        <article
          v-for="item in topItems"
          :key="item.id"
          class="svc"
          role="link"
          tabindex="0"
          :aria-label="`查看 ${item.name} 详情`"
          @click="goDetail(item)"
          @keyup.enter="goDetail(item)"
        >
          <div class="svc-media">
            <img :src="categoryImage(item.category || item.categoryName)" :alt="item.name" />
            <span class="svc-cat">{{ item.category || item.categoryName || '家政服务' }}</span>
          </div>
          <div class="svc-body">
            <div class="svc-title">
              <h3>{{ item.name }}</h3>
              <el-tag
                v-if="item.staffLevel && SCORE_LEVEL[item.staffLevel]"
                :type="SCORE_LEVEL[item.staffLevel].type"
                size="small"
                effect="light"
              >
                {{ SCORE_LEVEL[item.staffLevel].text }}
              </el-tag>
            </div>
            <p class="svc-desc">{{ item.summary || item.description || '专业上门服务，明码标价' }}</p>
            <div class="svc-meta">
              <span>{{ durationText(item.durationMinutes) }}</span>
              <i class="dot" />
              <span>已售 {{ item.salesCount ?? 0 }} 单</span>
            </div>
            <div class="svc-foot">
              <span class="svc-price">{{ fenToYuan(item.priceFen) }}<small>/ {{ item.unit }}</small></span>
              <el-button size="small" type="primary" @click.stop="goOrder(item)">立即下单</el-button>
            </div>
          </div>
        </article>
      </div>
    </section>

    <!-- 服务团队 -->
    <section class="section" id="team">
      <div class="sec-head">
        <div>
          <p class="eyebrow">专业团队</p>
          <h2>服务团队</h2>
          <p class="sec-sub">姓名与证件资料由平台人工审核，资质材料按服务类别核验</p>
        </div>
        <el-button class="btn-sm" @click="router.push('/staffs')">
          全部人员<el-icon class="el-icon--right"><ArrowRight /></el-icon>
        </el-button>
      </div>

      <el-empty v-if="topStaff.length === 0" description="暂无公开的服务人员" />
      <div v-else class="team-grid">
        <div
          v-for="(staff, index) in topStaff"
          :key="staff.id"
          class="team-card"
          role="link"
          tabindex="0"
          :aria-label="`查看 ${staff.name} 详情`"
          @click="goStaffDetail(staff)"
          @keyup.enter="goStaffDetail(staff)"
        >
          <span class="team-avatar" :class="staffTone(index)">{{ (staff.name || 'U').slice(0, 1) }}</span>
          <p class="team-name">{{ staff.name }}</p>
          <p class="team-skill">{{ staff.serviceType }}</p>
          <div class="team-tags">
            <el-tag
              v-if="staff.level && SCORE_LEVEL[staff.level]"
              :type="SCORE_LEVEL[staff.level].type"
              size="small"
              effect="light"
            >
              {{ staffLevelText(staff) }}
            </el-tag>
            <span v-if="staff.yearsOfExperience" class="team-years">从业 {{ staff.yearsOfExperience }} 年</span>
          </div>
          <div class="team-meta">
            <span class="stars">★ {{ staff.rating ?? '暂无' }}</span>
            <span>服务 <b>{{ staff.servedCount ?? 0 }}</b> 次</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 四步流程 -->
    <section class="section">
      <div class="sec-head sec-head--center">
        <p class="eyebrow">服务流程</p>
        <h2>四步完成一次上门服务</h2>
        <p class="sec-sub">从选服务到完成评价，全程线上可追踪</p>
      </div>
      <div class="steps">
        <div v-for="step in steps" :key="step.no" class="step-card">
          <span class="step-ico" :class="step.tone">
            <el-icon :size="20"><component :is="step.icon" /></el-icon>
          </span>
          <p class="step-no">STEP {{ step.no }}</p>
          <h3>{{ step.title }}</h3>
          <p>{{ step.desc }}</p>
        </div>
      </div>
    </section>

    <!-- CTA -->
    <section class="cta">
      <div>
        <p class="cta-eyebrow">现在预约</p>
        <h2>现在预约，最快当天上门</h2>
        <p class="cta-sub">在线提交客服工单 · 24 小时内首次响应 · 7 天售后保障</p>
      </div>
      <div class="cta-actions">
        <el-button class="cta-btn-primary" @click="router.push('/orders/new')">立即下单</el-button>
        <el-button class="cta-btn-ghost" @click="router.push('/items')">浏览服务项目</el-button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px 64px;
}

.btn-lg {
  height: 44px;
  padding: 0 20px;
  font-size: 14px;
  border-radius: 11px;
}

.btn-sm {
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
  border-radius: 9px;
}

/* ---------- Hero ---------- */
.hero-wrap {
  position: relative;
  padding: 48px 0 30px;
  overflow: hidden;
}

.hero-wrap::before {
  content: '';
  position: absolute;
  width: 520px;
  height: 520px;
  left: -220px;
  top: -180px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(37, 99, 235, 0.14) 0%, rgba(37, 99, 235, 0) 68%);
  pointer-events: none;
}

.hero-wrap::after {
  content: '';
  position: absolute;
  width: 460px;
  height: 460px;
  right: -160px;
  bottom: -240px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(13, 148, 136, 0.15) 0%, rgba(13, 148, 136, 0) 68%);
  pointer-events: none;
}

.hero {
  position: relative;
  display: grid;
  grid-template-columns: 1.08fr 0.92fr;
  gap: 46px;
  align-items: center;
}

.pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid var(--hs-line);
  color: var(--hs-primary-ink);
  font-size: 12px;
  font-weight: 600;
  box-shadow: var(--hs-shadow);
}

.pill .el-icon {
  color: var(--hs-teal);
}

.hero h1 {
  margin: 16px 0 14px;
  font-size: clamp(34px, 4.4vw, 50px);
  line-height: 1.18;
  letter-spacing: -0.035em;
}

.hero h1 em {
  font-style: normal;
  background: linear-gradient(120deg, #2563eb 0%, #0d9488 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero .lead {
  margin: 0;
  max-width: 520px;
  font-size: 15px;
  line-height: 1.85;
  color: var(--hs-text-muted);
}

.hero-actions {
  margin-top: 26px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.hero-stats {
  margin-top: 34px;
  display: flex;
  gap: 30px;
  flex-wrap: wrap;
}

.hero-stats strong {
  display: block;
  font-size: 22px;
  font-weight: 750;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  color: var(--hs-text);
}

.hero-stats span {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.hero-stats > div + div {
  padding-left: 30px;
  border-left: 1px solid var(--hs-line);
}

.hero-visual {
  position: relative;
}

.hero-photo {
  margin: 0;
  border-radius: 22px;
  overflow: hidden;
  border: 4px solid #fff;
  box-shadow: 0 22px 50px rgba(15, 23, 42, 0.14);
}

.hero-photo img {
  display: block;
  width: 100%;
  height: 372px;
  object-fit: cover;
}

.hero-photo::after {
  content: '';
  position: absolute;
  inset: 4px;
  border-radius: 18px;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0) 55%, rgba(15, 23, 42, 0.28) 100%);
  pointer-events: none;
}

.float-card {
  position: absolute;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px 10px 10px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid var(--hs-line);
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.12);
  backdrop-filter: blur(8px);
  white-space: nowrap;
}

.float-card strong {
  display: block;
  font-size: 13px;
  color: var(--hs-text);
}

.float-card small {
  display: block;
  font-size: 11px;
  color: var(--hs-text-muted);
  margin-top: 1px;
}

.float-card .row-ico {
  width: 34px;
  height: 34px;
  border-radius: 10px;
}

.float-card--top {
  top: 22px;
  left: -28px;
}

.float-card--bottom {
  right: -20px;
  bottom: 24px;
}

/* ---------- 服务保障 ---------- */
.trust-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.trust-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px 18px;
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  box-shadow: var(--hs-shadow);
}

.trust-card .row-ico {
  width: 38px;
  height: 38px;
  border-radius: 11px;
}

.trust-card h3 {
  margin: 1px 0 3px;
  font-size: 14px;
  font-weight: 700;
  color: var(--hs-text);
}

.trust-card p {
  margin: 0;
  font-size: 12px;
  color: var(--hs-text-muted);
  line-height: 1.55;
}

/* ---------- 通用区块 ---------- */
.section {
  margin-top: 58px;
}

.sec-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.eyebrow {
  margin: 0 0 6px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  color: var(--hs-primary);
  text-transform: uppercase;
}

.sec-head h2 {
  margin: 0;
  font-size: 26px;
  letter-spacing: -0.025em;
  color: var(--hs-text);
}

.sec-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.sec-head--center {
  flex-direction: column;
  align-items: center;
  text-align: center;
}

/* ---------- 热门服务 ---------- */
.svc-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.svc {
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  overflow: hidden;
  box-shadow: var(--hs-shadow);
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.svc:hover {
  transform: translateY(-3px);
  box-shadow: var(--hs-shadow-hover);
  border-color: #dbeafe;
}

.svc:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.svc-media {
  position: relative;
  height: 148px;
  overflow: hidden;
  background: #eef2ff;
}

.svc-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.svc-cat {
  position: absolute;
  left: 12px;
  top: 12px;
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.6;
  color: var(--hs-primary-ink);
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(6px);
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.08);
}

.svc-body {
  padding: 14px 16px 16px;
}

.svc-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.svc-title h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.svc-desc {
  margin: 5px 0 0;
  font-size: 12.5px;
  color: var(--hs-text-muted);
  line-height: 1.55;
  min-height: 39px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.svc-meta {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.svc-meta .dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #cbd5e1;
}

.svc-foot {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--hs-line-soft);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.svc-price {
  color: #dc2626;
  font-size: 20px;
  font-weight: 750;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.svc-price small {
  font-size: 12px;
  font-weight: 400;
  color: var(--hs-text-muted);
  margin-left: 2px;
}

/* ---------- 服务团队 ---------- */
.team-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.team-card {
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  padding: 20px 16px 16px;
  box-shadow: var(--hs-shadow);
  text-align: center;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.team-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--hs-shadow-hover);
}

.team-card:focus-visible {
  outline: 2px solid var(--hs-primary);
  outline-offset: 2px;
}

.team-avatar {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  margin: 0 auto;
  display: grid;
  place-items: center;
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  box-shadow: 0 8px 16px rgba(37, 99, 235, 0.16);
}

.av-blue {
  background: linear-gradient(135deg, #3b82f6, #0d9488);
}

.av-teal {
  background: linear-gradient(135deg, #0d9488, #22c55e);
  box-shadow: 0 8px 16px rgba(13, 148, 136, 0.18);
}

.av-amber {
  background: linear-gradient(135deg, #f59e0b, #ef4444);
  box-shadow: 0 8px 16px rgba(245, 158, 11, 0.18);
}

.av-violet {
  background: linear-gradient(135deg, #8b5cf6, #ec4899);
  box-shadow: 0 8px 16px rgba(139, 92, 246, 0.18);
}

.team-name {
  margin: 12px 0 2px;
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.team-skill {
  margin: 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.team-tags {
  margin-top: 10px;
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  min-height: 22px;
}

.team-years {
  display: inline-flex;
  align-items: center;
  padding: 1px 8px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  font-size: 11px;
  font-weight: 600;
}

.team-meta {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--hs-line-soft);
  display: flex;
  justify-content: center;
  gap: 14px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.team-meta b {
  color: var(--hs-text);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.team-meta .stars {
  color: #f59e0b;
  font-weight: 600;
}

/* ---------- 四步流程 ---------- */
.steps {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  position: relative;
}

.steps::before {
  content: '';
  position: absolute;
  left: 9%;
  right: 9%;
  top: 39px;
  height: 2px;
  background: repeating-linear-gradient(90deg, #cbd5e1 0 6px, transparent 6px 12px);
}

.step-card {
  position: relative;
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  padding: 20px 18px 18px;
  text-align: center;
  box-shadow: var(--hs-shadow);
}

.step-ico {
  width: 46px;
  height: 46px;
  margin: 0 auto;
  border-radius: 14px;
  display: grid;
  place-items: center;
  position: relative;
  z-index: 1;
  border: 3px solid #fff;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.08);
}

.step-no {
  margin: 12px 0 0;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.1em;
  color: var(--hs-primary);
}

.step-card h3 {
  margin: 4px 0 5px;
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.step-card p {
  margin: 0;
  font-size: 12.5px;
  color: var(--hs-text-muted);
  line-height: 1.6;
}

/* ---------- CTA ---------- */
.cta {
  margin-top: 62px;
  position: relative;
  overflow: hidden;
  border-radius: 22px;
  padding: 38px 42px;
  background: linear-gradient(120deg, #1d4ed8 0%, #2563eb 48%, #0d9488 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
  box-shadow: 0 18px 40px rgba(37, 99, 235, 0.22);
}

.cta::before,
.cta::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  pointer-events: none;
}

.cta::before {
  width: 260px;
  height: 260px;
  right: 16%;
  top: -150px;
}

.cta::after {
  width: 200px;
  height: 200px;
  right: -50px;
  bottom: -110px;
}

.cta > * {
  position: relative;
  z-index: 1;
}

.cta-eyebrow {
  margin: 0 0 6px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.1em;
  color: rgba(255, 255, 255, 0.78);
  text-transform: uppercase;
}

.cta h2 {
  margin: 0;
  font-size: 26px;
  letter-spacing: -0.02em;
  color: #fff;
}

.cta-sub {
  margin: 8px 0 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.82);
}

.cta-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.cta-btn-primary {
  height: 44px;
  padding: 0 22px;
  font-size: 14px;
  border-radius: 11px;
  background: #fff;
  border-color: #fff;
  color: var(--hs-primary-ink);
}

.cta-btn-primary:hover,
.cta-btn-primary:focus {
  background: #eff6ff;
  border-color: #fff;
  color: var(--hs-primary-ink);
}

.cta-btn-ghost {
  height: 44px;
  padding: 0 22px;
  font-size: 14px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.14);
  border-color: rgba(255, 255, 255, 0.45);
  color: #fff;
}

.cta-btn-ghost:hover,
.cta-btn-ghost:focus {
  background: rgba(255, 255, 255, 0.24);
  border-color: rgba(255, 255, 255, 0.65);
  color: #fff;
}

@media (max-width: 1024px) {
  .svc-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .team-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .trust-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .steps {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .steps::before {
    display: none;
  }
}

@media (max-width: 860px) {
  .hero {
    grid-template-columns: 1fr;
    gap: 28px;
  }

  .hero-photo img {
    height: 280px;
  }

  .float-card--top {
    left: 10px;
  }

  .float-card--bottom {
    right: 10px;
  }
}

@media (max-width: 640px) {
  .home {
    padding: 0 14px 48px;
  }

  .hero-wrap {
    padding: 28px 0 22px;
  }

  .hero h1 {
    font-size: 32px;
  }

  .hero-stats {
    gap: 16px;
  }

  .hero-stats > div + div {
    padding-left: 16px;
  }

  .trust-grid,
  .svc-grid,
  .team-grid,
  .steps {
    grid-template-columns: 1fr;
  }

  .svc-media {
    height: 168px;
  }

  .sec-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .sec-head--center {
    align-items: center;
  }

  .cta {
    padding: 26px 20px;
    margin-top: 44px;
  }

  .cta h2 {
    font-size: 22px;
  }

  .section {
    margin-top: 44px;
  }

  .float-card--top {
    top: 12px;
  }

  .float-card--bottom {
    bottom: 12px;
  }
}
</style>
