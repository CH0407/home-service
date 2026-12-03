import { reactive, ref } from 'vue'
import { PAGE_SIZE } from '@/utils/constants'

/**
 * 列表页通用逻辑：筛选 + 分页 + 加载态。
 * 兼容两种后端返回：{ records, total }（分页对象）或数组。
 */
export function useList(fetcher, initialFilters = {}) {
  const rows = ref([])
  const total = ref(0)
  const loading = ref(false)
  const query = reactive({ page: 1, pageSize: PAGE_SIZE, ...initialFilters })

  async function load() {
    loading.value = true
    try {
      const data = await fetcher({ ...query })
      if (Array.isArray(data)) {
        rows.value = data
        total.value = data.length
      } else {
        rows.value = data?.records ?? data?.list ?? data?.content ?? []
        total.value = Number(data?.total ?? data?.totalElements ?? rows.value.length)
      }
    } catch {
      // 接口未实现时保持空态，不阻塞页面
      rows.value = []
      total.value = 0
    } finally {
      loading.value = false
    }
  }

  function search() {
    query.page = 1
    load()
  }

  function reset() {
    Object.keys(initialFilters).forEach((key) => {
      query[key] = initialFilters[key]
    })
    query.page = 1
    load()
  }

  function changePage(page) {
    query.page = page
    load()
  }

  return { rows, total, loading, query, load, search, reset, changePage }
}
