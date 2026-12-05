import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import ArticlePage from './ArticlePage.vue'
import KnowledgePage from './KnowledgePage.vue'

export const knowledgeRoutes: RouteRecordRaw[] = [
  {
    path: '/knowledge/:supportDeskKey?',
    name: 'knowledge',
    component: KnowledgePage,
    props: true,
    meta: { roles: staffRoles },
  },
  {
    path: '/portal/:supportDeskKey/articles/:articleId',
    name: 'portal-article',
    component: ArticlePage,
    props: true,
  },
]
