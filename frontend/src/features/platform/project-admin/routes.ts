import type { RouteRecordRaw } from 'vue-router'

export const projectAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/projects',
    name: 'admin-projects',
    component: () => import('./ProjectListPage.vue'),
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/admin/projects/:projectKey',
    name: 'admin-project',
    component: () => import('./ProjectDetailPage.vue'),
    props: true,
    meta: { roles: ['ADMIN'] },
  },
]
