import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import RaiseOnBehalfPage from './RaiseOnBehalfPage.vue'

export const onBehalfRoutes: RouteRecordRaw[] = [
  {
    path: '/raise-request',
    name: 'raise-on-behalf',
    component: RaiseOnBehalfPage,
    meta: { roles: staffRoles },
  },
]
