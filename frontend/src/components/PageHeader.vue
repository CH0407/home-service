<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
</script>

<template>
  <div class="page-header">
    <div>
      <h2 class="page-header__title">{{ title }}</h2>
      <p v-if="description" class="page-header__desc">{{ description }}</p>
    </div>
    <div class="page-header__actions">
      <slot name="actions" />
    </div>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.page-header__title {
  margin: 0;
  font-size: 20px;
  letter-spacing: -0.01em;
}

.page-header__desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.page-header__actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}
</style>
