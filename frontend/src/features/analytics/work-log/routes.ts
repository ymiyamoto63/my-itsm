import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import WorkReportPage from './WorkReportPage.vue'

export const workLogRoutes: RouteRecordRaw[] = [
  {
    path: '/work-report/:supportDeskKey?',
    name: 'work-report',
    component: WorkReportPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
