<script setup>
import { onMounted, ref } from 'vue'
import PageHeader from '@/components/PageHeader.vue'
import { getMyScore } from '@/api/catalog'
import { SCORE_LEVEL } from '@/utils/constants'

/** 我的信用：服务人员查看总分、等级、五维度得分与最该改进的建议 */
const loading = ref(false)
const score = ref(null)

async function load() {
  loading.value = true
  try {
    score.value = await getMyScore()
  } catch {
    score.value = null
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <PageHeader title="我的信用" description="五维度评分构成与改进建议，分数由已完成订单与评价自动计算" />

    <el-card v-loading="loading" shadow="never" class="card">
      <el-empty v-if="!score" description="暂无评分数据" />

      <template v-else>
        <div class="summary">
          <div>
            <p class="summary__label">当前信用分</p>
            <p class="summary__score">{{ score.score }}</p>
          </div>
          <el-tag :type="SCORE_LEVEL[score.level]?.type || 'info'" size="large" effect="light">
            {{ score.levelLabel || SCORE_LEVEL[score.level]?.text || '新手' }}
          </el-tag>
        </div>

        <el-alert
          v-if="score.suggestion"
          :title="score.suggestion"
          type="warning"
          :closable="false"
          show-icon
          class="advice"
        />

        <div class="dims">
          <div v-for="dim in score.dimensions" :key="dim.key" class="dim">
            <div class="dim__head">
              <span class="dim__label">{{ dim.label }}</span>
              <span class="dim__value" :class="{ 'dim__value--minus': dim.deduction }">
                {{ dim.deduction ? '-' : '' }}{{ Math.abs(Number(dim.value)) }}
              </span>
            </div>
            <el-progress
              :percentage="dim.percent"
              :color="dim.deduction ? '#f56c6c' : '#409eff'"
              :show-text="false"
              :stroke-width="10"
            />
            <p class="dim__hint">{{ dim.deduction ? '该项为扣分项，越低越好' : '该项为得分项' }}</p>
          </div>
        </div>
      </template>
    </el-card>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 18px;
  border-bottom: 1px solid #f1f5f9;
}

.summary__label {
  margin: 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.summary__score {
  margin: 6px 0 0;
  font-size: 40px;
  font-weight: 700;
  line-height: 1;
}

.advice {
  margin: 18px 0;
}

.dims {
  display: grid;
  gap: 18px;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
}

.dim__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 6px;
}

.dim__label {
  font-weight: 600;
}

.dim__value {
  color: #1d4ed8;
  font-weight: 600;
}

.dim__value--minus {
  color: #dc2626;
}

.dim__hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}
</style>
