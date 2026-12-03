<script setup>
import { onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useList } from '@/composables/useList'
import { listNotifications } from '@/api/notifications'
import { useNotificationStore } from '@/stores/notification'
import { formatDateTime } from '@/utils'

/** 消息通知：对应旧版 notifications.html（列表 + 全部标为已读） */
const notificationStore = useNotificationStore()
const { rows, total, loading, query, load, changePage, search } = useList(listNotifications)

async function readAll() {
  await notificationStore.markAllRead()
  ElMessage.success('已全部标为已读')
  load()
}

onMounted(() => {
  load()
  notificationStore.refreshUnread()
})
</script>

<template>
  <div>
    <PageHeader title="消息通知" description="审核结果、订单与改约提醒">
      <template #actions>
        <el-button @click="search">刷新</el-button>
        <el-button type="primary" @click="readAll">全部标为已读</el-button>
      </template>
    </PageHeader>

    <el-card v-loading="loading" shadow="never" class="card">
      <el-empty v-if="rows.length === 0" description="暂无通知" />
      <ul v-else class="notice-list">
        <li v-for="note in rows" :key="note.id" class="notice-item" :class="{ 'is-unread': !note.readFlag }">
          <div class="notice-item__head">
            <span class="notice-item__title">{{ note.title }}</span>
            <el-tag v-if="!note.readFlag" size="small" type="danger" effect="light">未读</el-tag>
            <span class="notice-item__time">{{ formatDateTime(note.createdAt) }}</span>
          </div>
          <p class="notice-item__content">{{ note.content }}</p>
        </li>
      </ul>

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
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.notice-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.notice-item {
  padding: 14px 4px;
  border-bottom: 1px solid #f1f5f9;
}

.notice-item.is-unread {
  background: #f8fbff;
}

.notice-item__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.notice-item__title {
  font-weight: 600;
}

.notice-item__time {
  margin-left: auto;
  font-size: 12px;
  color: var(--hs-text-muted);
}

.notice-item__content {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--hs-text-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
