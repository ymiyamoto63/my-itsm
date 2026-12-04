import type { RouteRecordRaw } from 'vue-router'
import BrandingPage from './BrandingPage.vue'

export const brandingRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/branding',
    name: 'admin-branding',
    component: BrandingPage,
    meta: { roles: ['ADMIN'] },
  },
]
