import './app/main.css'
import { createApp } from 'vue'
import { z } from 'zod'
import { VueQueryPlugin } from '@tanstack/vue-query'
import { createWebHistory } from 'vue-router'
import { createOperatorRouter, MissingTenantPage, OperatorApp } from '@/features/operator'
import App from './app/App.vue'
import { detectContext } from './app/context'
import { createAppRouter } from './app/router'
import { createAppQueryClient } from './app/query-client'
import { i18n } from './app/i18n'
import { applyTenantBase } from './app/tenant-base'

z.config({ jitless: true })

const queryClient = createAppQueryClient()
const base = applyTenantBase(document, window.location.pathname)
const context = await detectContext()

if (context === 'missing') {
  createApp(MissingTenantPage).use(i18n).mount('#app')
} else if (context === 'platform') {
  createApp(OperatorApp)
    .use(VueQueryPlugin, { queryClient })
    .use(createOperatorRouter(queryClient, createWebHistory(base)))
    .use(i18n)
    .mount('#app')
} else {
  createApp(App)
    .use(VueQueryPlugin, { queryClient })
    .use(createAppRouter(queryClient, createWebHistory(base)))
    .use(i18n)
    .mount('#app')
}
