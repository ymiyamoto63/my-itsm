import type { RouteRecordRaw } from 'vue-router'
import SignInPage from './SignInPage.vue'

export const authRoutes: RouteRecordRaw[] = [
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
]
