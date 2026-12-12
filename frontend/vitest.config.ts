import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// 前端測試：Vitest + jsdom，只測 API 封裝與評分元件，不打真後端。
export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
  },
})
