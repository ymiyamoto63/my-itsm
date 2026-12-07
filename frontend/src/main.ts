import '@fontsource-variable/inter'
import '@fontsource-variable/noto-sans-jp'
import './app/main.css'
import { createApp } from 'vue'
import { z } from 'zod'
import { VueQueryPlugin } from '@tanstack/vue-query'
import App from './app/App.vue'
import { createAppRouter } from './app/router'
import { createAppQueryClient } from './app/query-client'
import { i18n } from './app/i18n'
import { applyStoredTheme } from './app/theme'

z.config({ jitless: true })
applyStoredTheme()

const queryClient = createAppQueryClient()

createApp(App)
  .use(VueQueryPlugin, { queryClient })
  .use(createAppRouter(queryClient))
  .use(i18n)
  .mount('#app')
