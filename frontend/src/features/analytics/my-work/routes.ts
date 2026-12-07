import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import MyWorkPage from './MyWorkPage.vue'

export const myWorkRoutes: RouteRecordRaw[] = [
  { path: '/work', name: 'my-work', component: MyWorkPage, meta: { roles: staffRoles } },
]
