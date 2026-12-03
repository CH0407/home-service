import { ref } from 'vue'
import { defineStore } from 'pinia'
import { countUnread, markAllRead as apiMarkAllRead } from '@/api/notifications'

/** 未读通知角标：替代旧版 ControllerAdvice 注入的 unreadNotificationCount */
export const useNotificationStore = defineStore('notification', () => {
    const unreadCount = ref(0)

    async function refreshUnread() {
        try {
            const data = await countUnread()
            unreadCount.value = Number(data?.count ?? data ?? 0)
        } catch {
            unreadCount.value = 0
        }
        return unreadCount.value
    }

    async function markAllRead() {
        await apiMarkAllRead()
        unreadCount.value = 0
    }

    return { unreadCount, refreshUnread, markAllRead }
})
