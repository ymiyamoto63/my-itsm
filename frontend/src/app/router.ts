import type { QueryClient } from '@tanstack/vue-query'
import { createRouter, createWebHistory, type RouterHistory } from 'vue-router'
import { assetRoutes } from '@/features/asset'
import { authRoutes, currentUserQuery, type Role } from '@/features/auth'
import { knowledgeRoutes } from '@/features/knowledge'
import { alertRoutes } from '@/features/alert'
import { onCallRoutes } from '@/features/on-call'
import { organizationRoutes } from '@/features/organization'
import { serviceAccountRoutes } from '@/features/service-account'
import { portalRoutes } from '@/features/portal'
import { projectAdminRoutes } from '@/features/project-admin'
import { queueRoutes } from '@/features/queue'
import { replyTemplateRoutes } from '@/features/reply-template'
import { reportRoutes } from '@/features/report'
import { workLogRoutes } from '@/features/work-log'
import { taskRoutes } from '@/features/task'
import { announcementRoutes } from '@/features/announcement'
import { serviceCatalogRoutes } from '@/features/service-catalog'
import { majorIncidentRoutes } from '@/features/major-incident'
import { problemRoutes } from '@/features/problem'
import { onBehalfRoutes } from '@/features/on-behalf'
import { auditLogRoutes } from '@/features/audit-log'
import { userAdminRoutes } from '@/features/user-admin'
import { brandingRoutes } from '@/features/branding'
import GlossaryPage from './GlossaryPage.vue'
import ManualPage from './ManualPage.vue'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    roles?: Role[]
  }
}

export function createAppRouter(
  queryClient: QueryClient,
  history: RouterHistory = createWebHistory(),
) {
  const router = createRouter({
    history,
    routes: [
      ...authRoutes,
      ...portalRoutes,
      ...queueRoutes,
      ...knowledgeRoutes,
      ...replyTemplateRoutes,
      ...assetRoutes,
      ...reportRoutes,
      ...workLogRoutes,
      ...taskRoutes,
      ...onCallRoutes,
      ...alertRoutes,
      ...projectAdminRoutes,
      ...organizationRoutes,
      ...serviceAccountRoutes,
      ...userAdminRoutes,
      ...brandingRoutes,
      ...auditLogRoutes,
      ...announcementRoutes,
      ...serviceCatalogRoutes,
      ...majorIncidentRoutes,
      ...problemRoutes,
      ...onBehalfRoutes,
      { path: '/manual', name: 'manual', component: ManualPage },
      { path: '/glossary', name: 'glossary', component: GlossaryPage },
    ],
  })

  router.beforeEach(async (to) => {
    const user = await queryClient.query({ ...currentUserQuery, staleTime: 'static' })
    if (user === null) {
      return to.meta.public === true ? true : { name: 'sign-in', query: { redirect: to.fullPath } }
    }
    if (to.name === 'sign-in') {
      return { name: 'home' }
    }
    if (to.meta.roles !== undefined && !to.meta.roles.includes(user.role)) {
      return { name: 'home' }
    }
    return true
  })

  return router
}
