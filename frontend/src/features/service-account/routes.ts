import type { RouteRecordRaw } from 'vue-router'
import ServiceAccountsPage from './ServiceAccountsPage.vue'

export const serviceAccountRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/service-accounts',
    name: 'admin-service-accounts',
    component: ServiceAccountsPage,
    meta: { roles: ['ADMIN'] },
  },
]
