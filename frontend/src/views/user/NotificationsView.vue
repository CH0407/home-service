<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { useList } from '@/composables/useList'
import { listNotifications, markNotificationRead } from '@/api/notifications'
import { useNotificationStore } from '@/stores/notification'
import { formatDateTime } from '@/utils'

/** 消息通知：列表 + 全部标为已读；点击通知标记已读并跳转到关联业务页面 */
const router = useRouter()
const notificationStore = useNotificationStore()
const { rows, total, loading, query, load, changePage, search } = useList(listNotifications)

/** 关联业务类型 -> 用户端业务页面（携带 relatedId 定位到具体记录） */
const RELATED_TARGETS = {
  ORDER: {
    label: '查看订单',
    path: (note) => (note.relatedId ? `/orders/${note.relatedId}` : '/orders'),
  },
  APPLICATION: {
    label: '查看申请',
    path: () => '/my-application',
    query: (note) => (note.relatedId ? { id: note.relatedId } : {}),
  },
  COMPLAINT: {
    label: '查看投诉',
    path: () => '/my-complaints',
    query: (note) => (note.relatedId ? { id: note.relatedId } : {}),
  },
  SERVICE_ITEM: {
    label: '查看服务项目',
    path: () => '/my-items',
    query: (note) => (note.relatedId ? { id: note.relatedId } : {}),
  },
}

function targetOf(note) {
  const target = note.relatedType ? RELATED_TARGETS[note.relatedType] : null
  if (!target) return null
  return {
    label: target.label,
    path: typeof target.path === 'function' ? target.path(note) : target.path,
    query: target.query ? target.query(note) : {},
  }
}

async function openNote(note) {
  if (!note.readFlag) {
    try {
      await markNotificationRead(note.id)
      note.readFlag = true
      await notificationStore.refreshUnread()
    } catch {
      // 标记已读失败不阻断跳转，错误已由请求拦截器提示
    }
  }
  const target = targetOf(note)
  if (target) {
    router.push({ path: target.path, query: target.query })
  }
}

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
        <li
          v-for="note in rows"
          :key="note.id"
          class="notice-item"
          :class="{ 'is-unread': !note.readFlag, 'is-clickable': !note.readFlag || !!targetOf(note) }"
          @click="openNote(note)"
        >
          <div class="notice-item__head">
            <span class="notice-item__title">{{ note.title }}</span>
            <el-tag v-if="!note.readFlag" size="small" type="danger" effect="light">未读</el-tag>
            <span class="notice-item__time">{{ formatDateTime(note.createdAt) }}</span>
          </div>
          <p class="notice-item__content">{{ note.content }}</p>
          <span v-if="targetOf(note)" class="notice-item__link">{{ targetOf(note).label }} →</span>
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

.notice-item.is-clickable {
  cursor: pointer;
}

.notice-item.is-clickable:hover {
  background: #f8fafc;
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

.notice-item__link {
  display: inline-block;
  margin-top: 6px;
  font-size: 12px;
  font-weight: 600;
  color: var(--hs-primary);
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}
</style>
