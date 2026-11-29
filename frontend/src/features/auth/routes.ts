import type { RouteRecordRaw } from 'vue-router'
import AccountSetupPage from './AccountSetupPage.vue'
import SignInPage from './SignInPage.vue'

export const authRoutes: RouteRecordRaw[] = [
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
  {
    path: '/account-setup/:token',
    name: 'account-setup',
    component: AccountSetupPage,
    meta: { public: true },
  },
]
