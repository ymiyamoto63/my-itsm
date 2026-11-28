import type { RouteRecordRaw } from 'vue-router'
const ProjectDetailPage = () => import('./ProjectDetailPage.vue')
const ProjectListPage = () => import('./ProjectListPage.vue')

export const projectAdminRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/projects',
    name: 'admin-projects',
    component: ProjectListPage,
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/admin/projects/:projectKey',
    name: 'admin-project',
    component: ProjectDetailPage,
    props: true,
    meta: { roles: ['ADMIN'] },
  },
]
