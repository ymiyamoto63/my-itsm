import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import MajorIncidentsPage from './MajorIncidentsPage.vue'

export const majorIncidentRoutes: RouteRecordRaw[] = [
  {
    path: '/major-incidents',
    name: 'major-incidents',
    component: MajorIncidentsPage,
    meta: { roles: staffRoles },
  },
]
