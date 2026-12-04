import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import TasksPage from './TasksPage.vue'

export const taskRoutes: RouteRecordRaw[] = [
  { path: '/tasks', name: 'tasks', component: TasksPage, meta: { roles: staffRoles } },
]
