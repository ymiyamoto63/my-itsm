import type { RouteRecordRaw } from 'vue-router'
import AccountPage from './AccountPage.vue'
import AppAuthorizePage from './AppAuthorizePage.vue'
import AccountSetupPage from './AccountSetupPage.vue'
import PasswordResetPage from './PasswordResetPage.vue'
import SignInPage from './SignInPage.vue'
import SignUpPage from './SignUpPage.vue'

export const authRoutes: RouteRecordRaw[] = [
  { path: '/login', name: 'sign-in', component: SignInPage, meta: { public: true } },
  {
    path: '/password-reset',
    name: 'password-reset',
    component: PasswordResetPage,
    meta: { public: true },
  },
  { path: '/sign-up', name: 'sign-up', component: SignUpPage, meta: { public: true } },
  { path: '/account', name: 'account', component: AccountPage },
  { path: '/oauth/authorize', name: 'app-authorization', component: AppAuthorizePage },
  {
    path: '/account-setup/:token',
    name: 'account-setup',
    component: AccountSetupPage,
    meta: { public: true },
  },
]
