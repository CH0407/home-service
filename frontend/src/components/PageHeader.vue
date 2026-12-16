<script setup>
defineProps({
  title: { type: String, required: true },
  description: { type: String, default: '' },
  eyebrow: { type: String, default: '' },
})
</script>

<template>
  <div class="page-header">
    <div class="page-header__main">
      <p v-if="eyebrow" class="page-header__eyebrow">{{ eyebrow }}</p>
      <h1 class="page-header__title">{{ title }}</h1>
      <p v-if="description" class="page-header__desc">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="page-header__actions">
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
  margin-bottom: 20px;
}

.page-header__main {
  min-width: 0;
}

.page-header__eyebrow {
  margin: 0 0 4px;
  font-size: 12px;
  color: var(--hs-text-muted);
  letter-spacing: 0.02em;
}

.page-header__title {
  margin: 0;
  font-size: 24px;
  line-height: 1.3;
  letter-spacing: -0.02em;
  color: var(--hs-text);
}

.page-header__desc {
  margin: 5px 0 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.page-header__actions {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-shrink: 0;
  flex-wrap: wrap;
}

@media (max-width: 768px) {
  .page-header {
    flex-direction: column;
    gap: 12px;
  }

  .page-header__title {
    font-size: 21px;
  }

  .page-header__actions {
    width: 100%;
  }

  .page-header__actions :deep(.el-button) {
    margin-left: 0;
  }
}
</style>
