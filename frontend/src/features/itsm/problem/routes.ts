import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import KnownErrorsPage from './KnownErrorsPage.vue'

export const problemRoutes: RouteRecordRaw[] = [
  {
    path: '/known-errors',
    name: 'known-errors',
    component: KnownErrorsPage,
    meta: { roles: staffRoles },
  },
]
