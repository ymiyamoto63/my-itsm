import type { QueryClient } from '@tanstack/vue-query'
import { createRouter, createWebHistory, type RouterHistory } from 'vue-router'
import { assetRoutes } from '@/features/configuration/asset'
import { authRoutes, currentUserQuery, homeRouteOf, type Role } from '@/features/platform/auth'
import { knowledgeRoutes } from '@/features/self-service/knowledge'
import { alertRoutes } from '@/features/alerting/alert'
import { onCallRoutes } from '@/features/alerting/on-call'
import { departmentRoutes } from '@/features/platform/department'
import { organizationRoutes } from '@/features/platform/organization'
import { portalRoutes } from '@/features/service-desk/portal'
import { itServiceAdminRoutes } from '@/features/platform/it-service-admin'
import { queueRoutes } from '@/features/service-desk/queue'
import { replyTemplateRoutes } from '@/features/service-desk/reply-template'
import { serviceFileRoutes } from '@/features/service-desk/service-file'
import { reportRoutes } from '@/features/analytics/report'
import { workLogRoutes } from '@/features/analytics/work-log'
import { taskRoutes } from '@/features/service-desk/task'
import { announcementRoutes } from '@/features/self-service/announcement'
import { contractRoutes } from '@/features/configuration/contract'
import { majorIncidentRoutes } from '@/features/itsm/major-incident'
import { problemRoutes } from '@/features/itsm/problem'
import { onBehalfRoutes } from '@/features/service-desk/on-behalf'
import { auditLogRoutes } from '@/features/analytics/audit-log'
import { retentionRoutes } from '@/features/service-desk/retention'
import { vendorRoutes } from '@/features/service-desk/vendor'
import { userAdminRoutes } from '@/features/platform/user-admin'
import { brandingRoutes } from '@/features/platform/branding'
import { myWorkRoutes } from '@/features/analytics/my-work'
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
      ...myWorkRoutes,
      ...queueRoutes,
      ...knowledgeRoutes,
      ...replyTemplateRoutes,
      ...serviceFileRoutes,
      ...assetRoutes,
      ...reportRoutes,
      ...workLogRoutes,
      ...taskRoutes,
      ...onCallRoutes,
      ...alertRoutes,
      ...itServiceAdminRoutes,
      ...departmentRoutes,
      ...organizationRoutes,
      ...userAdminRoutes,
      ...brandingRoutes,
      ...auditLogRoutes,
      ...retentionRoutes,
      ...vendorRoutes,
      ...announcementRoutes,
      ...contractRoutes,
      ...majorIncidentRoutes,
      ...problemRoutes,
      ...onBehalfRoutes,
      { path: '/manual', name: 'manual', component: ManualPage },
      { path: '/glossary', name: 'glossary', component: GlossaryPage },
      {
        path: '/functional-spec',
        name: 'functional-spec',
        component: () => import('./FunctionalSpecPage.vue'),
        meta: { roles: ['AGENT', 'ADMIN'] },
      },
    ],
  })

  router.beforeEach(async (to) => {
    const user = await queryClient.query({ ...currentUserQuery, staleTime: 'static' })
    if (user === null) {
      if (to.meta.public === true) return true
      return to.fullPath === '/'
        ? { name: 'sign-in' }
        : { name: 'sign-in', query: { redirect: to.fullPath } }
    }
    if (to.name === 'sign-in') {
      return { name: homeRouteOf(user.role) }
    }
    if (to.meta.roles !== undefined && !to.meta.roles.includes(user.role)) {
      return { name: homeRouteOf(user.role) }
    }
    return true
  })

  return router
}
