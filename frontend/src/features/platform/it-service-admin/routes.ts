import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'

export const itServiceAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/services',
    name: 'admin-services',
    component: () => import('./ItServiceListPage.vue'),
    meta: { roles: staffRoles },
  },
  {
    path: '/admin/services/:itServiceKey',
    name: 'admin-it-service',
    component: () => import('./ItServiceDetailPage.vue'),
    props: true,
    meta: { roles: staffRoles },
  },
]
