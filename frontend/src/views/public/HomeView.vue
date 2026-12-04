<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listItems, listCategories } from '@/api/catalog'
import { listStaff } from '@/api/staff'
import { fenToYuan } from '@/utils/format'
import { categoryImage, SCORE_LEVEL } from '@/utils/constants'

/** 公开首页：对应旧版 index.html（Hero / 服务保障 / 平台数据 / 热门服务 / 服务团队 / 四步流程 / CTA） */
const router = useRouter()
const items = ref([])
const categories = ref([])
const staffList = ref([])
const loading = ref(false)

const guarantees = [
  { title: '实名认证', desc: '服务人员入驻审核通过后才公开' },
  { title: '价格透明', desc: '单价与计价单位下单前可见' },
  { title: '准时上门', desc: '预约时段内到达，改约需提前确认' },
  { title: '售后无忧', desc: '服务完成后可评价与投诉' },
]

const steps = [
  { no: '01', title: '选择服务', desc: '按分类浏览项目与价格' },
  { no: '02', title: '预约上门', desc: '选择地址与上门时间下单' },
  { no: '03', title: '人员接单', desc: '确认接单后在线支付' },
  { no: '04', title: '完成评价', desc: '服务完成后确认与评价' },
]

const topItems = computed(() => items.value.slice(0, 6))
const topStaff = computed(() => staffList.value.slice(0, 4))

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

onMounted(load)
</script>

<template>
  <div class="home">
    <section class="hero">
      <div class="hero__content">
        <el-tag effect="plain" round>已审核人员 · 明码标价 · 预约上门</el-tag>
        <h1>把家务交给专业的人</h1>
        <p>保洁清洗、家电维修、母婴护理、老人陪护、烹饪保姆、搬家搬运，一站式预约上门服务。</p>
        <div class="hero__actions">
          <el-button type="primary" size="large" @click="router.push('/items')">浏览服务项目</el-button>
          <el-button size="large" @click="router.push('/register')">免费注册</el-button>
        </div>
      </div>
      <figure class="hero__media">
        <img src="/images/home/hero.jpg" alt="家政服务人员携带清洁工具上门服务" width="1280" height="720" />
        <figcaption>服务时间 08:00 - 21:00</figcaption>
      </figure>
    </section>

    <section class="section">
      <div class="grid grid--4">
        <el-card v-for="g in guarantees" :key="g.title" shadow="never" class="mini-card">
          <p class="mini-card__title">{{ g.title }}</p>
          <p class="mini-card__desc">{{ g.desc }}</p>
        </el-card>
      </div>
    </section>

    <section class="section">
      <div class="section__head">
        <h2>热门服务</h2>
        <RouterLink to="/items">查看全部 →</RouterLink>
      </div>
      <el-skeleton v-if="loading" :rows="3" animated />
      <el-empty v-else-if="topItems.length === 0" description="暂无上架的服务项目" />
      <div v-else class="grid grid--3">
        <el-card v-for="item in topItems" :key="item.id" shadow="hover" class="service-card">
          <img class="service-card__img" :src="categoryImage(item.category || item.categoryName)" :alt="item.name" />
          <div class="service-card__body">
            <p class="service-card__name">
              <span>{{ item.name }}</span>
              <el-tag
                v-if="item.staffLevel && SCORE_LEVEL[item.staffLevel]"
                :type="SCORE_LEVEL[item.staffLevel].type"
                size="small"
                effect="plain"
              >{{ SCORE_LEVEL[item.staffLevel].text }}</el-tag>
            </p>
            <p class="service-card__meta">
              <span>{{ fenToYuan(item.priceFen) }}</span>
              <span class="muted">/ {{ item.unit }}</span>
            </p>
            <el-button size="small" type="primary" plain @click="goOrder(item)">立即预约</el-button>
          </div>
        </el-card>
      </div>
    </section>

    <section class="section">
      <div class="section__head">
        <h2>服务团队</h2>
        <RouterLink to="/staffs">全部人员 →</RouterLink>
      </div>
      <el-empty v-if="topStaff.length === 0" description="暂无公开的服务人员" />
      <div v-else class="grid grid--4">
        <el-card v-for="staff in topStaff" :key="staff.id" shadow="never" class="staff-card">
          <span class="staff-card__avatar">{{ (staff.name || 'U').slice(0, 1) }}</span>
          <p class="staff-card__name">{{ staff.name }}</p>
          <p class="staff-card__skill">{{ staff.serviceType }}</p>
          <p class="staff-card__meta">
            评分 {{ staff.rating ?? '暂无' }} · 服务 {{ staff.servedCount ?? 0 }} 次
          </p>
        </el-card>
      </div>
    </section>

    <section class="section">
      <h2 class="section__title">四步完成一次上门服务</h2>
      <div class="grid grid--4">
        <div v-for="step in steps" :key="step.no" class="step">
          <span class="step__no">{{ step.no }}</span>
          <p class="step__title">{{ step.title }}</p>
          <p class="step__desc">{{ step.desc }}</p>
        </div>
      </div>
    </section>

    <section class="cta">
      <h2>现在预约，最快当天上门</h2>
      <el-button type="primary" size="large" @click="router.push('/appointments/new')">立即预约</el-button>
    </section>
  </div>
</template>

<style scoped>
.home {
  max-width: 1240px;
  margin: 0 auto;
  padding: 28px clamp(16px, 4vw, 32px) 60px;
}

.hero {
  display: grid;
  grid-template-columns: 1.3fr 1fr;
  gap: 28px;
  align-items: center;
  padding: 36px 0 20px;
}

.hero h1 {
  margin: 14px 0 12px;
  font-size: clamp(30px, 4vw, 44px);
  letter-spacing: -0.03em;
}

.hero p {
  margin: 0;
  max-width: 560px;
  color: var(--hs-text-muted);
  line-height: 1.8;
}

.hero__actions {
  margin-top: 22px;
  display: flex;
  gap: 12px;
}

.hero__media {
  margin: 0;
  position: relative;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 18px 40px rgba(15, 23, 42, 0.12);
}

.hero__media img {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 220px;
  object-fit: cover;
}

.hero__media figcaption {
  position: absolute;
  left: 14px;
  bottom: 14px;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.62);
  color: #fff;
  font-size: 13px;
  backdrop-filter: blur(4px);
}

.section {
  margin-top: 44px;
}

.section__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 16px;
}

.section__head h2,
.section__title {
  margin: 0;
  font-size: 20px;
}

.section__title {
  margin-bottom: 16px;
}

.grid {
  display: grid;
  gap: 14px;
}

.grid--3 {
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
}

.grid--4 {
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
}

.mini-card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.mini-card__title {
  margin: 0;
  font-weight: 600;
}

.mini-card__desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.service-card {
  border-radius: 16px;
  overflow: hidden;
  border: 1px solid #e5e7eb;
}

.service-card__img {
  width: 100%;
  height: 120px;
  object-fit: cover;
  background: #eef2ff;
}

.service-card__body {
  padding-top: 10px;
}

.service-card__name {
  margin: 0;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.service-card__meta {
  margin: 6px 0 10px;
  color: #dc2626;
  font-weight: 600;
}

.muted {
  color: var(--hs-text-muted);
  font-weight: 400;
  font-size: 13px;
}

.staff-card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
  text-align: center;
}

.staff-card__avatar {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  display: inline-grid;
  place-items: center;
  background: #dbeafe;
  color: #1d4ed8;
  font-weight: 700;
}

.staff-card__name {
  margin: 10px 0 2px;
  font-weight: 600;
}

.staff-card__skill {
  margin: 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.staff-card__meta {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.step {
  padding: 18px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e5e7eb;
}

.step__no {
  font-size: 12px;
  color: var(--hs-primary);
  font-weight: 700;
}

.step__title {
  margin: 6px 0 4px;
  font-weight: 600;
}

.step__desc {
  margin: 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.cta {
  margin-top: 52px;
  padding: 34px;
  border-radius: 20px;
  background: linear-gradient(120deg, #1d4ed8, #0ea5e9);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
}

.cta h2 {
  margin: 0;
  font-size: 22px;
}

@media (max-width: 860px) {
  .hero {
    grid-template-columns: 1fr;
  }
}
</style>
