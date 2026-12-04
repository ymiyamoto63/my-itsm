import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import ServicesPage from './ServicesPage.vue'

export const serviceCatalogRoutes: RouteRecordRaw[] = [
  {
    path: '/services',
    name: 'services',
    component: ServicesPage,
    meta: { roles: staffRoles },
  },
]
