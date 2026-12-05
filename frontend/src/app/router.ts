import type { QueryClient } from '@tanstack/vue-query'
import { createRouter, createWebHistory, type RouterHistory } from 'vue-router'
import { assetRoutes } from '@/features/configuration/asset'
import { authRoutes, currentUserQuery, type Role } from '@/features/platform/auth'
import { knowledgeRoutes } from '@/features/self-service/knowledge'
import { alertRoutes } from '@/features/alerting/alert'
import { onCallRoutes } from '@/features/alerting/on-call'
import { departmentRoutes } from '@/features/platform/department'
import { organizationRoutes } from '@/features/platform/organization'
import { portalRoutes } from '@/features/service-desk/portal'
import { supportDeskAdminRoutes } from '@/features/platform/support-desk-admin'
import { queueRoutes } from '@/features/service-desk/queue'
import { replyTemplateRoutes } from '@/features/service-desk/reply-template'
import { reportRoutes } from '@/features/analytics/report'
import { workLogRoutes } from '@/features/analytics/work-log'
import { taskRoutes } from '@/features/service-desk/task'
import { announcementRoutes } from '@/features/self-service/announcement'
import { serviceCatalogRoutes } from '@/features/configuration/service-catalog'
import { contractRoutes } from '@/features/configuration/contract'
import { majorIncidentRoutes } from '@/features/itsm/major-incident'
import { problemRoutes } from '@/features/itsm/problem'
import { onBehalfRoutes } from '@/features/service-desk/on-behalf'
import { auditLogRoutes } from '@/features/analytics/audit-log'
import { userAdminRoutes } from '@/features/platform/user-admin'
import { brandingRoutes } from '@/features/platform/branding'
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
      ...supportDeskAdminRoutes,
      ...departmentRoutes,
      ...organizationRoutes,
      ...userAdminRoutes,
      ...brandingRoutes,
      ...auditLogRoutes,
      ...announcementRoutes,
      ...serviceCatalogRoutes,
      ...contractRoutes,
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
