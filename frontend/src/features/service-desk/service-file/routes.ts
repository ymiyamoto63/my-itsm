import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import ServiceFilesPage from './ServiceFilesPage.vue'

export const serviceFileRoutes: RouteRecordRaw[] = [
  {
    path: '/service-files/:itServiceKey?',
    name: 'service-files',
    component: ServiceFilesPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
