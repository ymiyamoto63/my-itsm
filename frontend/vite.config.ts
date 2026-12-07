import { readFileSync } from 'node:fs'
import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import tailwindcss from '@tailwindcss/vite'

const productionPolicy = /add_header Content-Security-Policy "([^"]+)"/.exec(
  readFileSync(new URL('./nginx.conf', import.meta.url), 'utf8'),
)?.[1]

if (productionPolicy === undefined) throw new Error('nginx.conf has no Content-Security-Policy')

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
      '^/api/': 'http://localhost:8080',
      '^/\\.well-known/oauth-': 'http://localhost:8080',
      '/actuator': 'http://localhost:8080',
    },
  },
  preview: {
    headers: { 'Content-Security-Policy': productionPolicy },
  },
})
