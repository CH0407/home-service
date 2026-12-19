import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import { TOKEN_KEY, USER_KEY, clearSessionStorage } from '@/utils/session'

/**
 * 登录态：替代旧版 Session 的 loginUser。
 * 旧版由拦截器 302 到 /login，这里改为「Token + 路由守卫」。
 */
export const useAuthStore = defineStore('auth', () => {
    const token = ref(localStorage.getItem(TOKEN_KEY) || '')
    const user = ref(readUser())

    const isLoggedIn = computed(() => Boolean(token.value))
    const role = computed(() => user.value?.role || '')
    const isAdmin = computed(() => role.value === 'ADMIN' || role.value === 'SUPER_ADMIN')
    /** 默认首页：游客回公开首页，管理员回管理端，其他已登录用户回工作台 */
    const homePath = computed(() => {
        if (!isLoggedIn.value) return '/'
        return isAdmin.value ? '/admin' : '/dashboard'
    })
    const displayName = computed(
        () => user.value?.nickname || user.value?.username || user.value?.phone || '未登录',
    )
    const avatarLetter = computed(() => (displayName.value || 'U').slice(0, 1).toUpperCase())

    async function login(payload) {
        const data = await authApi.login(payload)
        token.value = data.token
        user.value = {
            id: data.userId,
            username: data.username,
            nickname: data.nickname,
            role: data.role,
            permissions: data.permissions || [],
        }
        persist()
        return data
    }

    async function register(payload) {
        const data = await authApi.register(payload)
        // 旧版注册后自动登录；新版接口不返回 Token，这里交回页面决定是否引导登录
        return data
    }

    async function fetchMe() {
        if (!token.value) return null
        const data = await authApi.fetchMe()
        user.value = { ...(user.value || {}), ...data }
        persist()
        return user.value
    }

    async function logout() {
        try {
            if (token.value) await authApi.logout()
        } catch {
            // 退出接口失败也要清本地登录态
        } finally {
            clear()
        }
    }

    function clear() {
        token.value = ''
        user.value = null
        clearSessionStorage()
    }

    function persist() {
        localStorage.setItem(TOKEN_KEY, token.value)
        localStorage.setItem(USER_KEY, JSON.stringify(user.value))
    }

    function readUser() {
        try {
            return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
        } catch {
            return null
        }
    }

    return {
        token,
        user,
        isLoggedIn,
        role,
        isAdmin,
        homePath,
        displayName,
        avatarLetter,
        login,
        register,
        fetchMe,
        logout,
        clear,
    }
})
