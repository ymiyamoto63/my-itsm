import type { RouteRecordRaw } from 'vue-router'
import DepartmentsPage from './DepartmentsPage.vue'

export const departmentRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/departments',
    name: 'admin-departments',
    component: DepartmentsPage,
    meta: { roles: ['ADMIN'] },
  },
]
