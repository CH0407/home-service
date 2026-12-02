<script setup>
defineProps({
  title: { type: String, default: '' },
  status: { type: String, default: 'idle' }, // idle | loading | online | offline
  detail: { type: String, default: '' },
})
</script>

<template>
  <el-card class="status-card" shadow="never">
    <div class="status-card__head">
      <span class="status-card__title">{{ title }}</span>
      <el-tag :type="status === 'online' ? 'success' : status === 'offline' ? 'danger' : 'info'" effect="light">
        {{ status === 'online' ? '在线' : status === 'offline' ? '离线' : '检测中' }}
      </el-tag>
    </div>
    <div class="status-card__body">
      <slot />
    </div>
    <p v-if="detail" class="status-card__detail">{{ detail }}</p>
  </el-card>
</template>

<style scoped>
.status-card {
  border-radius: var(--hs-radius);
  border: 1px solid #e5e7eb;
}

.status-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.status-card__title {
  font-weight: 600;
  color: var(--hs-text);
}

.status-card__body {
  margin-top: 16px;
}

.status-card__detail {
  margin: 14px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}
</style>
