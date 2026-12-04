import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import OnCallPage from './OnCallPage.vue'

export const onCallRoutes: RouteRecordRaw[] = [
  {
    path: '/on-call',
    name: 'on-call',
    component: OnCallPage,
    meta: { roles: staffRoles },
  },
]
