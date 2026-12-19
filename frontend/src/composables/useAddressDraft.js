import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'

/**
 * C-11 地址簿往返草稿：前往地址簿前保存表单快照，返回时取出并删除；
 * 离开到非地址簿页面时自动清理，避免草稿残留污染下次填写。
 */
export function useAddressDraft(key) {
  const route = useRoute()
  const router = useRouter()

  function clear() {
    sessionStorage.removeItem(key)
  }

  /** 保存快照并跳转地址簿，from 携带当前完整路径以便返回后还原 query 预填；编辑态可传 null 仅跳转 */
  function goAddresses(snapshot) {
    if (snapshot) sessionStorage.setItem(key, JSON.stringify(snapshot))
    router.push({ path: '/addresses', query: { from: route.fullPath } })
  }

  /** 取出并删除草稿；解析失败按无草稿处理 */
  function take() {
    const raw = sessionStorage.getItem(key)
    if (!raw) return null
    clear()
    try {
      return JSON.parse(raw)
    } catch {
      return null
    }
  }

  onBeforeRouteLeave((to) => {
    // 前往地址簿时保留草稿，其余离开场景清理
    if (to.path !== '/addresses') clear()
  })

  return { clear, goAddresses, take }
}
