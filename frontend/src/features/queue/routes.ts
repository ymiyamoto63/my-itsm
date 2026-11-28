import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/auth'
const QueuePage = () => import('./QueuePage.vue')
const QueueRequestPage = () => import('./QueueRequestPage.vue')

export const queueRoutes: RouteRecordRaw[] = [
  {
    path: '/queue',
    name: 'queue',
    component: QueuePage,
    meta: { roles: staffRoles },
  },
  {
    path: '/queue/:requestKey',
    name: 'queue-request',
    component: QueueRequestPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
