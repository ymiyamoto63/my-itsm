import type { RouteRecordRaw } from 'vue-router'
const ApprovalsPage = () => import('./ApprovalsPage.vue')
const MyRequestsPage = () => import('./MyRequestsPage.vue')
const NewRequestPage = () => import('./NewRequestPage.vue')
const PortalHomePage = () => import('./PortalHomePage.vue')
const PortalProjectPage = () => import('./PortalProjectPage.vue')
const RequestPage = () => import('./RequestPage.vue')

export const portalRoutes: RouteRecordRaw[] = [
  { path: '/', name: 'home', component: PortalHomePage },
  {
    path: '/portal/:projectKey',
    name: 'portal-project',
    component: PortalProjectPage,
    props: true,
  },
  {
    path: '/portal/:projectKey/:requestTypeId',
    name: 'portal-new-request',
    component: NewRequestPage,
    props: true,
  },
  { path: '/requests', name: 'my-requests', component: MyRequestsPage },
  { path: '/approvals', name: 'approvals', component: ApprovalsPage },
  { path: '/requests/:requestKey', name: 'request', component: RequestPage, props: true },
]
