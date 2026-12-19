<script setup>
/**
 * 统计卡：图标色块 + 大数字 + 底部说明，对应优化稿中的 KPI 卡片。
 * icon 可传 @element-plus/icons-vue 的组件。
 */
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '--' },
  unit: { type: String, default: '' },
  hint: { type: String, default: '' },
  tone: { type: String, default: 'blue' },
  icon: { type: [Object, Function], default: null },
  /** 可点击卡片：用于 KPI 直达对应列表 */
  clickable: { type: Boolean, default: false },
})
defineEmits(['click'])
</script>

<template>
  <div
    class="stat-card"
    :class="{ 'stat-card--clickable': clickable }"
    @click="clickable && $emit('click')"
  >
    <div v-if="icon" class="stat-card__ico" :class="`ico-${tone}`">
      <el-icon :size="18"><component :is="icon" /></el-icon>
    </div>
    <p class="stat-card__label">{{ label }}</p>
    <p class="stat-card__value">
      {{ value }}<small v-if="unit">{{ unit }}</small>
    </p>
    <p v-if="hint || $slots.foot" class="stat-card__foot">
      <slot name="foot">{{ hint }}</slot>
    </p>
  </div>
</template>

<style scoped>
.stat-card {
  background: #fff;
  border: 1px solid var(--hs-line);
  border-radius: var(--hs-radius);
  padding: 16px 18px;
  box-shadow: var(--hs-shadow);
  min-width: 0;
}

.stat-card--clickable {
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.stat-card--clickable:hover {
  transform: translateY(-2px);
  box-shadow: var(--hs-shadow-hover);
  border-color: #dbeafe;
}

.stat-card__ico {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  margin-bottom: 12px;
}

.stat-card__label {
  margin: 0 0 4px;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.stat-card__value {
  margin: 0;
  font-size: 26px;
  font-weight: 750;
  line-height: 1.15;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  color: var(--hs-text);
}

.stat-card__value small {
  font-size: 13px;
  font-weight: 600;
  color: var(--hs-text-muted);
  margin-left: 3px;
}

.stat-card__foot {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
</style>
