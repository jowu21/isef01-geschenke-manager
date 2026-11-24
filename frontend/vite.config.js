
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api': {
        target: 'https://geschenke-manager.2-31-31-144.sslip.io',
        changeOrigin: true,
      },
    },
  },
})
