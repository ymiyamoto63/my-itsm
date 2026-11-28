import type { RouteRecordRaw } from 'vue-router'
import ProjectDetailPage from './ProjectDetailPage.vue'
import ProjectListPage from './ProjectListPage.vue'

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
