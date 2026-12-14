import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig(({ mode }) => ({
  plugins: [react()],
  build: {
    rollupOptions: {
      input: {
        main: fileURLToPath(new URL('./index.html', import.meta.url)),
        // Local page for the account that sends signup codes.
        mailSettings: fileURLToPath(new URL('./mail-settings.html', import.meta.url)),
      },
    },
  },
  server: {
    proxy: {
      '/api/chatbot': 'http://127.0.0.1:8083',
      // xfwd passes the real client address, so the backend can keep the mail settings API to this PC
      // even when other devices use the app through this Vite server on the Wi-Fi address.
      '/api/auth/admin': { target: mode === 'community' ? 'http://127.0.0.1:8081' : 'http://localhost:8080', xfwd: true },
      '/api': mode === 'community' ? 'http://127.0.0.1:8081' : 'http://localhost:8080',
    },
  },
}))
