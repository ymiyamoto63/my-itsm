import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import ReplyTemplatesPage from './ReplyTemplatesPage.vue'

export const replyTemplateRoutes: RouteRecordRaw[] = [
  {
    path: '/reply-templates/:supportDeskKey?',
    name: 'reply-templates',
    component: ReplyTemplatesPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
