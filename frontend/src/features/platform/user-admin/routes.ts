import type { RouteRecordRaw } from 'vue-router'
import UsersPage from './UsersPage.vue'

export const userAdminRoutes: RouteRecordRaw[] = [
  { path: '/admin/users', name: 'admin-users', component: UsersPage, meta: { roles: ['ADMIN'] } },
]
