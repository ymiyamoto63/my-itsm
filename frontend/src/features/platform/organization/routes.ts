import type { RouteRecordRaw } from 'vue-router'
import CustomerInvitationsPage from './CustomerInvitationsPage.vue'
import OrganizationsPage from './OrganizationsPage.vue'

export const organizationRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/organizations',
    name: 'admin-organizations',
    component: OrganizationsPage,
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/customer-invitations',
    name: 'customer-invitations',
    component: CustomerInvitationsPage,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
]
