import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/auth'
const ArticlePage = () => import('./ArticlePage.vue')
const KnowledgePage = () => import('./KnowledgePage.vue')

export const knowledgeRoutes: RouteRecordRaw[] = [
  {
    path: '/knowledge/:projectKey?',
    name: 'knowledge',
    component: KnowledgePage,
    props: true,
    meta: { roles: staffRoles },
  },
  {
    path: '/portal/:projectKey/articles/:articleId',
    name: 'portal-article',
    component: ArticlePage,
    props: true,
  },
]
