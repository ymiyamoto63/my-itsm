import type { RouteRecordRaw } from 'vue-router'
const OrganizationsPage = () => import('./OrganizationsPage.vue')

export const organizationRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/organizations',
    name: 'admin-organizations',
    component: OrganizationsPage,
    meta: { roles: ['ADMIN'] },
  },
]
