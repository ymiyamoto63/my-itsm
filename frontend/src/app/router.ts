import type { QueryClient } from '@tanstack/vue-query'
import { createRouter, createWebHistory, type RouterHistory } from 'vue-router'
import { currentUserQuery } from '@/features/auth/current-user'
import HomePage from '@/pages/home/HomePage.vue'
import SignInPage from '@/pages/sign-in/SignInPage.vue'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
  }
}

export function createAppRouter(
  queryClient: QueryClient,
  history: RouterHistory = createWebHistory(),
) {
  const router = createRouter({
    history,
    routes: [
      { path: '/', name: 'home', component: HomePage },
      { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
    ],
  })

  router.beforeEach(async (to) => {
    const user = await queryClient.query({ ...currentUserQuery, staleTime: 'static' })
    if (user === null && to.meta.public !== true) {
      return { name: 'sign-in', query: { redirect: to.fullPath } }
    }
    if (user !== null && to.name === 'sign-in') {
      return { name: 'home' }
    }
    return true
  })

  return router
}
