import type { RouteRecordRaw } from 'vue-router'
import DepartmentDocumentsPage from './DepartmentDocumentsPage.vue'
import DepartmentsPage from './DepartmentsPage.vue'

export const departmentRoutes: RouteRecordRaw[] = [
  {
    path: '/departments',
    name: 'departments',
    component: DepartmentsPage,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
  {
    path: '/departments/:departmentId/documents',
    name: 'department-documents',
    component: DepartmentDocumentsPage,
    props: true,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
]
