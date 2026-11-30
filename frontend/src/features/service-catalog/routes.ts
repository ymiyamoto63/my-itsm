import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/auth'
import ServicesPage from './ServicesPage.vue'

export const serviceCatalogRoutes: RouteRecordRaw[] = [
  {
    path: '/services',
    name: 'services',
    component: ServicesPage,
    meta: { roles: staffRoles },
  },
]
