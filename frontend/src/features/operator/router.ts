import type { QueryClient } from '@tanstack/vue-query'
import { createRouter, type RouterHistory } from 'vue-router'
import { operatorQuery } from './api'
import LandingPage from './LandingPage.vue'
import OperatorAccountPage from './OperatorAccountPage.vue'
import OperatorSignInPage from './OperatorSignInPage.vue'
import TenantsPage from './TenantsPage.vue'

declare module 'vue-router' {
  interface RouteMeta {
    operator?: boolean
  }
}

export function createOperatorRouter(queryClient: QueryClient, history: RouterHistory) {
  const router = createRouter({
    history,
    routes: [
      { path: '/', name: 'landing', component: LandingPage },
      { path: '/operator/login', name: 'operator-sign-in', component: OperatorSignInPage },
      {
        path: '/operator',
        name: 'operator-tenants',
        component: TenantsPage,
        meta: { operator: true },
      },
      {
        path: '/operator/account',
        name: 'operator-account',
        component: OperatorAccountPage,
        meta: { operator: true },
      },
      { path: '/:rest(.*)*', redirect: { name: 'landing' } },
    ],
  })

  router.beforeEach(async (to) => {
    if (to.meta.operator !== true && to.name !== 'operator-sign-in') return true
    const operator = await queryClient.query(operatorQuery)
    if (operator === null) {
      return to.name === 'operator-sign-in' ? true : { name: 'operator-sign-in' }
    }
    return to.name === 'operator-sign-in' ? { name: 'operator-tenants' } : true
  })

  return router
}
