import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5174,
    strictPort: true,
    open: false,
    proxy: {
      // 本地开发：/api 统一转发到 Spring Boot 后端（后端默认端口已改为 8081）
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
      // 上传的现场照片 / 证据图片由后端静态映射，开发环境同样需要转发
      '/uploads': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
    },
  },
  build: {
    // element-plus 目前按全量引入，其 vendor chunk 体积偏大，阈值相应放宽
    chunkSizeWarningLimit: 900,
    // 依赖体积较大，单独拆包，避免主包超过 500 kB 告警
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) return
          if (id.includes('element-plus') || id.includes('@element-plus')) return 'vendor-element'
          if (id.includes('vue-router') || id.includes('pinia') || id.includes('/vue/') || id.includes('@vue')) {
            return 'vendor-vue'
          }
          return 'vendor'
        },
      },
    },
  },
})
