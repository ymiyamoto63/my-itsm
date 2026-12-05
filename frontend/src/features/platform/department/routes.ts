import type { RouteRecordRaw } from 'vue-router'
import DepartmentsPage from './DepartmentsPage.vue'

export const departmentRoutes: RouteRecordRaw[] = [
  {
    path: '/departments',
    name: 'departments',
    component: DepartmentsPage,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
]
