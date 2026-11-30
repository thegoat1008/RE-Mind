import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig(({ mode }) => ({
  plugins: [react()],
  server: {
    proxy: {
      '/api/chatbot': 'http://127.0.0.1:8083',
      '/api': mode === 'community' ? 'http://127.0.0.1:8081' : 'http://localhost:8080',
    },
  },
}))
