import type { RouteRecordRaw } from 'vue-router'

export const supportDeskAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/support-desks',
    name: 'admin-support-desks',
    component: () => import('./SupportDeskListPage.vue'),
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/admin/support-desks/:supportDeskKey',
    name: 'admin-support-desk',
    component: () => import('./SupportDeskDetailPage.vue'),
    props: true,
    meta: { roles: ['ADMIN'] },
  },
]
