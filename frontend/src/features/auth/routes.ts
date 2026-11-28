import type { RouteRecordRaw } from 'vue-router'
const SignInPage = () => import('./SignInPage.vue')

export const authRoutes: RouteRecordRaw[] = [
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
]
