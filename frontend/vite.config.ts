import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [vue(), tailwindcss()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  build: {
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'vendor', test: /node_modules/ },
            { name: 'messages', test: /messages\.ts$/ },
          ],
        },
      },
    },
  },
  server: {
    proxy: {
      '^/t/[^/]+/api/': 'http://localhost:8080',
      '^/api/': 'http://localhost:8080',
      '/actuator': 'http://localhost:8080',
    },
  },
})
