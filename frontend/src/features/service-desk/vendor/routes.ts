import type { RouteRecordRaw } from 'vue-router'
import VendorsPage from './VendorsPage.vue'

export const vendorRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/vendors',
    name: 'admin-vendors',
    component: VendorsPage,
    meta: { roles: ['ADMIN'] },
  },
]
