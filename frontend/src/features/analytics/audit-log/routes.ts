import type { RouteRecordRaw } from 'vue-router'
import AuditLogPage from './AuditLogPage.vue'

export const auditLogRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/audit-log',
    name: 'admin-audit-log',
    component: AuditLogPage,
    meta: { roles: ['ADMIN'] },
  },
]
