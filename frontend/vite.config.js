import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

const backend = `http://127.0.0.1:${process.env.ERP_PORT || 8080}`
// Keep the browser's host so Spring sees the same origin on requests such as logout.
const proxy = {
  '/api': { target: backend, changeOrigin: false },
  '/oauth2': { target: backend, changeOrigin: false },
  '/login/oauth2': { target: backend, changeOrigin: false },
}

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy,
  },
  preview: { port: 5173, strictPort: true, proxy },
  test: {
    environment: 'jsdom',
  },
})
