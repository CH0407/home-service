<script setup>
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '--' },
  hint: { type: String, default: '' },
})
</script>

<template>
  <el-card class="stat-card" shadow="never">
    <p class="stat-card__label">{{ label }}</p>
    <p class="stat-card__value">{{ value }}</p>
    <p v-if="hint" class="stat-card__hint">{{ hint }}</p>
  </el-card>
</template>

<style scoped>
.stat-card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.stat-card__label {
  margin: 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.stat-card__value {
  margin: 8px 0 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
}

.stat-card__hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}
</style>
