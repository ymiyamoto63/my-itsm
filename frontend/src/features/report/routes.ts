import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/auth'
import ReportPage from './ReportPage.vue'

export const reportRoutes: RouteRecordRaw[] = [
  {
    path: '/reports',
    name: 'reports',
    component: ReportPage,
    meta: { roles: staffRoles },
  },
]
