import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'

export const itServiceAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/services',
    name: 'services',
    component: () => import('./ItServiceListPage.vue'),
    meta: { roles: staffRoles },
  },
  {
    path: '/services/:itServiceKey',
    name: 'it-service',
    component: () => import('./ItServiceDetailPage.vue'),
    props: true,
    meta: { roles: staffRoles },
  },
]
