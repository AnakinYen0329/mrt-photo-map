import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// 後端沒有開 CORS，所以開發時用 Vite proxy 把 /api 與 /uploads
// 轉到後端 http://localhost:8083，瀏覽器看起來就是同源，不會被擋。
// 後端要先跑起來（Port 8083），再 npm run dev。
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': 'http://localhost:8083',
      '/uploads': 'http://localhost:8083',
    },
  },
})
