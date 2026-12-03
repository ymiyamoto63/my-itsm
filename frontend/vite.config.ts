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
          includeDependenciesRecursively: false,
          groups: [
            { name: 'vendor', test: /node_modules/, priority: 3 },
            { name: 'messages', test: /messages\.ts$/, priority: 2 },
            {
              name: 'admin',
              test: /src\/features\/(project-admin|user-admin|operator|service-account|organization|audit-log|branding)\//,
              priority: 1,
            },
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
