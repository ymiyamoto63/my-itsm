import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import CustomerReportPage from './CustomerReportPage.vue'
import MyReportPage from './MyReportPage.vue'
import ReportPage from './ReportPage.vue'

export const reportRoutes: RouteRecordRaw[] = [
  {
    path: '/reports',
    name: 'reports',
    component: ReportPage,
    meta: { roles: staffRoles },
  },
  {
    path: '/customer-reports',
    name: 'customer-reports',
    component: CustomerReportPage,
    meta: { roles: staffRoles },
  },
  { path: '/my-report', name: 'my-report', component: MyReportPage },
]
