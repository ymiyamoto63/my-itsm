import type { RouteRecordRaw } from 'vue-router'
import RetentionPage from './RetentionPage.vue'

export const retentionRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/retention',
    name: 'admin-retention',
    component: RetentionPage,
    meta: { roles: ['ADMIN'] },
  },
]
