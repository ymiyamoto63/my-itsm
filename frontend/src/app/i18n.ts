import { createI18n } from 'vue-i18n'
import { assetMessages } from '@/features/asset'
import { authMessages } from '@/features/auth'
import { knowledgeMessages } from '@/features/knowledge'
import { alertMessages } from '@/features/alert'
import { onCallMessages } from '@/features/on-call'
import { replyTemplateMessages } from '@/features/reply-template'
import { organizationMessages } from '@/features/organization'
import { serviceAccountMessages } from '@/features/service-account'
import { portalMessages } from '@/features/portal'
import { projectAdminMessages } from '@/features/project-admin'
import { queueMessages } from '@/features/queue'
import { reportMessages } from '@/features/report'
import { teamMessages } from '@/features/team'
import { helpCenterMessages } from '@/features/help-center'
import { staffFieldMessages } from '@/features/staff-field'
import { workLogMessages } from '@/features/work-log'
import { requestMessages } from '@/features/request'
import { announcementMessages } from '@/features/announcement'
import { serviceCatalogMessages } from '@/features/service-catalog'
import { majorIncidentMessages } from '@/features/major-incident'
import { problemMessages } from '@/features/problem'
import { approverMessages } from '@/features/approver'
import { changeMessages } from '@/features/change'
import { taskMessages } from '@/features/task'
import { triageMessages } from '@/features/triage'
import { onBehalfMessages } from '@/features/on-behalf'
import { auditLogMessages } from '@/features/audit-log'
import { userAdminMessages } from '@/features/user-admin'
import { brandingMessages } from '@/features/branding'
import { operatorMessages } from '@/features/operator'
import { sharedMessages } from '@/shared/i18n/messages'
import { glossaryMessages } from './glossary-messages'
import { manualMessages } from './manual-messages'

export const i18n = createI18n({
  legacy: false,
  locale: 'ja',
  messages: {
    ja: {
      ...sharedMessages,
      ...authMessages,
      ...operatorMessages,
      ...portalMessages,
      ...requestMessages,
      ...queueMessages,
      ...projectAdminMessages,
      ...organizationMessages,
      ...serviceAccountMessages,
      ...knowledgeMessages,
      ...replyTemplateMessages,
      ...assetMessages,
      ...reportMessages,
      ...teamMessages,
      ...workLogMessages,
      ...staffFieldMessages,
      ...helpCenterMessages,
      ...announcementMessages,
      ...serviceCatalogMessages,
      ...majorIncidentMessages,
      ...problemMessages,
      ...approverMessages,
      ...changeMessages,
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
    },
  },
})
