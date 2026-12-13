import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// 開發時用 Vite proxy 把 /api 與 /uploads 轉到後端 http://localhost:8083（同源）。
// 正式部署前後端不同網域時，改用 VITE_API_BASE_URL + 後端 CORS 白名單。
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
