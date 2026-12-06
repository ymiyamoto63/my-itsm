import type { RouteRecordRaw } from 'vue-router'
import { staffRoles } from '@/features/platform/auth'
import AssetsPage from './AssetsPage.vue'
import MyAssetsPage from './MyAssetsPage.vue'

export const assetRoutes: RouteRecordRaw[] = [
  { path: '/my-assets', name: 'my-assets', component: MyAssetsPage },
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
