import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import AssetsPage from './AssetsPage.vue'

export const assetRoutes: RouteRecordRaw[] = [
  {
    path: '/assets',
    name: 'assets',
    component: AssetsPage,
    meta: { roles: staffRoles },
  },
  {
    path: '/assets/:assetId',
    name: 'asset',
    component: AssetsPage,
    props: true,
    meta: { roles: staffRoles },
  },
]
