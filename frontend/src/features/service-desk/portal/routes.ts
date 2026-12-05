import type { RouteRecordRaw } from 'vue-router'
import ApprovalsPage from './ApprovalsPage.vue'
import MyRequestsPage from './MyRequestsPage.vue'
import NewRequestPage from './NewRequestPage.vue'
import PortalHomePage from './PortalHomePage.vue'
import PortalSupportDeskPage from './PortalSupportDeskPage.vue'
import RequestPage from './RequestPage.vue'

export const portalRoutes: RouteRecordRaw[] = [
  { path: '/', name: 'home', component: PortalHomePage },
  {
    path: '/portal/:supportDeskKey',
    name: 'portal-support-desk',
    component: PortalSupportDeskPage,
    props: true,
  },
  {
    path: '/portal/:supportDeskKey/:requestTypeId',
    name: 'portal-new-request',
    component: NewRequestPage,
    props: true,
  },
  { path: '/requests', name: 'my-requests', component: MyRequestsPage },
  { path: '/approvals', name: 'approvals', component: ApprovalsPage },
  { path: '/requests/:requestKey', name: 'request', component: RequestPage, props: true },
]
