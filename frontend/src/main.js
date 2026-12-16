import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import { ElMessage } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import pinia from './stores'
import { useAuthStore } from './stores/auth'
import { setSessionExpiredHandler } from './utils/session'
import './style.css'

const app = createApp(App)
app.use(pinia).use(router).use(ElementPlus, { locale: zhCn })

// 登录失效：清本地登录态并跳回登录页，保留回跳地址
setSessionExpiredHandler((message = '登录已失效，请重新登录') => {
  useAuthStore(pinia).clear()
  const current = router.currentRoute.value
  if (current.name !== 'login') {
    router
      .replace({ name: 'login', query: { redirect: current.fullPath, required: '1' } })
      .catch(() => {})
  }
  ElMessage.error(message)
})

app.mount('#app')
