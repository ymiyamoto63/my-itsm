import type { RouteRecordRaw } from 'vue-router'
import OrganizationsPage from './OrganizationsPage.vue'

export const organizationRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/organizations',
    name: 'admin-organizations',
    component: OrganizationsPage,
    meta: { roles: ['ADMIN'] },
  },
]
