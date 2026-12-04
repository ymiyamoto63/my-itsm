import type { RouteRecordRaw } from 'vue-router'
import MyContractsPage from './MyContractsPage.vue'

export const contractRoutes: RouteRecordRaw[] = [
  { path: '/contracts', name: 'my-contracts', component: MyContractsPage },
]
