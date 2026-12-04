import type { RouteRecordRaw } from 'vue-router'
import AnnouncementsPage from './AnnouncementsPage.vue'

export const announcementRoutes: RouteRecordRaw[] = [
  {
    path: '/admin/announcements',
    name: 'admin-announcements',
    component: AnnouncementsPage,
    meta: { roles: ['ADMIN'] },
  },
]
