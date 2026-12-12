import type { RouteRecordRaw } from 'vue-router'
import AnnouncementsPage from './AnnouncementsPage.vue'
import ServiceStatusPage from './ServiceStatusPage.vue'

export const announcementRoutes: RouteRecordRaw[] = [
  { path: '/status', name: 'service-status', component: ServiceStatusPage },
  {
    path: '/admin/announcements',
    name: 'admin-announcements',
    component: AnnouncementsPage,
    meta: { roles: ['AGENT', 'ADMIN'] },
  },
]
