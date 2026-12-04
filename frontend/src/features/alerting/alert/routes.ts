import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import AlertPage from './AlertPage.vue'
import AlertsPage from './AlertsPage.vue'

export const alertRoutes: RouteRecordRaw[] = [
  {
    path: '/alerts',
    name: 'alerts',
    component: AlertsPage,
    meta: { roles: staffRoles },
  },
  {
    path: '/alerts/:id',
    name: 'alert',
    component: AlertPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
