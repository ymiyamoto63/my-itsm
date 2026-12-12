import { createI18n } from 'vue-i18n'
import { assetMessages } from '@/features/configuration/asset'
import { authMessages } from '@/features/platform/auth'
import { assistantMessages } from '@/features/platform/assistant'
import { knowledgeMessages } from '@/features/self-service/knowledge'
import { serviceFileMessages } from '@/features/service-desk/service-file'
import { retentionMessages } from '@/features/service-desk/retention'
import { vendorMessages } from '@/features/service-desk/vendor'
import { alertMessages } from '@/features/alerting/alert'
import { onCallMessages } from '@/features/alerting/on-call'
import { replyTemplateMessages } from '@/features/service-desk/reply-template'
import { departmentMessages } from '@/features/platform/department'
import { organizationMessages } from '@/features/platform/organization'
import { portalMessages } from '@/features/service-desk/portal'
import { itServiceAdminMessages } from '@/features/platform/it-service-admin'
import { queueMessages } from '@/features/service-desk/queue'
import { reportMessages } from '@/features/analytics/report'
import { teamMessages } from '@/features/platform/team'
import { helpCenterMessages } from '@/features/self-service/help-center'
import { staffFieldMessages } from '@/features/service-desk/staff-field'
import { workLogMessages } from '@/features/analytics/work-log'
import { requestMessages } from '@/features/service-desk/request'
import { announcementMessages } from '@/features/self-service/announcement'
import { contractMessages } from '@/features/configuration/contract'
import { monthlyReportMessages } from '@/features/analytics/monthly-report'
import { maintenanceWindowMessages } from '@/features/itsm/maintenance-window'
import { serviceCatalogMessages } from '@/features/configuration/service-catalog'
import { majorIncidentMessages } from '@/features/itsm/major-incident'
import { problemMessages } from '@/features/itsm/problem'
import { approverMessages } from '@/features/service-desk/approver'
import { changeMessages } from '@/features/itsm/change'
import { requestAnnouncementMessages } from '@/features/itsm/request-announcement'
import { taskMessages } from '@/features/service-desk/task'
import { triageMessages } from '@/features/service-desk/triage'
import { onBehalfMessages } from '@/features/service-desk/on-behalf'
import { auditLogMessages } from '@/features/analytics/audit-log'
import { userAdminMessages } from '@/features/platform/user-admin'
import { brandingMessages } from '@/features/platform/branding'
import { myWorkMessages } from '@/features/analytics/my-work'
import { sharedMessages } from '@/shared/i18n/messages'
import { functionalSpecMessages } from './functional-spec-messages'
import { glossaryMessages } from './glossary-messages'
import { manualMessages } from './manual-messages'

export const i18n = createI18n({
  legacy: false,
  locale: 'ja',
  messages: {
    ja: {
      ...sharedMessages,
      ...authMessages,
      ...assistantMessages,
      ...portalMessages,
      ...requestMessages,
      ...queueMessages,
      ...myWorkMessages,
      ...itServiceAdminMessages,
      ...departmentMessages,
      ...organizationMessages,
      ...knowledgeMessages,
      ...serviceFileMessages,
      ...retentionMessages,
      ...vendorMessages,
      ...replyTemplateMessages,
      ...assetMessages,
      ...reportMessages,
      ...teamMessages,
      ...workLogMessages,
      ...staffFieldMessages,
      ...helpCenterMessages,
      ...announcementMessages,
      ...serviceCatalogMessages,
      ...contractMessages,
      ...monthlyReportMessages,
      ...maintenanceWindowMessages,
      ...majorIncidentMessages,
      ...problemMessages,
      ...approverMessages,
      ...changeMessages,
      ...requestAnnouncementMessages,
      ...taskMessages,
      ...triageMessages,
      ...onBehalfMessages,
      ...onCallMessages,
      ...alertMessages,
      ...userAdminMessages,
      ...brandingMessages,
      ...auditLogMessages,
      ...manualMessages,
      ...glossaryMessages,
      ...functionalSpecMessages,
    },
  },
})
