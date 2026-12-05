import type { RouteRecordRaw } from 'vue-router'

export const itServiceAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/services',
    name: 'admin-services',
    component: () => import('./ItServiceListPage.vue'),
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/admin/services/:itServiceKey',
    name: 'admin-it-service',
    component: () => import('./ItServiceDetailPage.vue'),
    props: true,
    meta: { roles: ['ADMIN'] },
  },
]
