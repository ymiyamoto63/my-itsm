import type { RouteRecordRaw } from 'vue-router'
import QueuePage from './QueuePage.vue'
import QueueRequestPage from './QueueRequestPage.vue'

export const queueRoutes: RouteRecordRaw[] = [
  {
    path: '/queue',
    name: 'queue',
    component: QueuePage,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
  {
    path: '/queue/:requestKey',
    name: 'queue-request',
    component: QueueRequestPage,
    props: true,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
]
