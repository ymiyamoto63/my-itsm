import { useInfiniteQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson } from '@/shared/api/http'

export const auditAreas = ['USERS', 'SUPPORT_DESKS', 'ASSETS', 'HELP_CENTER', 'SERVICES'] as const
export type AuditArea = (typeof auditAreas)[number]

const changeSchema = z.object({ field: z.string(), before: z.string(), after: z.string() })
export type SettingChange = z.infer<typeof changeSchema>

const entrySchema = z.object({
  id: z.uuid(),
  occurredAt: z.string(),
  actor: z.object({ id: z.uuid(), displayName: z.string() }),
  action: z.enum([
    'USER_INVITED',
    'ACCOUNT_CHANGED',
    'SIGN_UP_CHANGED',
    'SERVICE_DESK_RENAMED',
    'LOGO_CHANGED',
    'LOGO_REMOVED',
    'DEPARTMENT_CREATED',
    'DEPARTMENT_CHANGED',
    'DEPARTMENT_DELETED',
    'CUSTOMER_COMPANY_CREATED',
    'CUSTOMER_COMPANY_RENAMED',
    'CUSTOMER_COMPANY_DELETED',
    'ORGANIZATION_CREATED',
    'ORGANIZATION_RENAMED',
    'ORGANIZATION_DELETED',
    'ORGANIZATION_MOVED',
    'ORGANIZATION_MEMBER_ADDED',
    'ORGANIZATION_MEMBER_REMOVED',
    'SUPPORT_DESK_CREATED',
    'SUPPORT_DESK_DETAILS_CHANGED',
    'PORTAL_CHANGED',
    'CALENDAR_CHANGED',
    'REQUEST_TYPE_CREATED',
    'REQUEST_TYPE_CHANGED',
    'REQUEST_TYPE_DELETED',
    'EMAIL_CHANNEL_CHANGED',
    'EMAIL_CHANNEL_DELETED',
    'WEBHOOK_CREATED',
    'WEBHOOK_DELETED',
    'ON_CALL_CHANGED',
    'ON_CALL_DELETED',
    'ALERT_INTEGRATION_CREATED',
    'ALERT_INTEGRATION_DELETED',
    'ESCALATION_CHANGED',
    'WORKFLOW_CHANGED',
    'SLA_GOALS_CHANGED',
    'CUSTOMER_NOTICE_CHANGED',
    'CUSTOMER_NOTICE_RESET',
    'AUTOMATION_RULE_CREATED',
    'AUTOMATION_RULE_CHANGED',
    'AUTOMATION_RULE_DELETED',
    'ASSET_TYPE_CREATED',
    'ASSET_TYPE_CHANGED',
    'ASSET_TYPE_DELETED',
    'ANNOUNCEMENT_CREATED',
    'ANNOUNCEMENT_CHANGED',
    'ANNOUNCEMENT_DELETED',
    'SERVICE_CREATED',
    'SERVICE_CHANGED',
    'SERVICE_DELETED',
    'CONTRACT_CREATED',
    'CONTRACT_CHANGED',
    'CONTRACT_DELETED',
    'TEAM_CREATED',
    'TEAM_CHANGED',
    'TEAM_DELETED',
    'STAFF_FIELDS_CHANGED',
    'SLA_METRICS_CHANGED',
    'PORTAL_ACCESS_CHANGED',
  ]),
  subject: z.string(),
  changes: z.array(changeSchema),
})

const pageSchema = z.object({ entries: z.array(entrySchema), next: z.uuid().nullable() })

export function useAuditLog(area: MaybeRefOrGetter<AuditArea | ''>) {
  return useInfiniteQuery(() => ({
    queryKey: ['audit-log', toValue(area)],
    queryFn: ({ pageParam }: { pageParam: string | null }) => {
      const params = new URLSearchParams()
      const chosen = toValue(area)
      if (chosen !== '') params.set('area', chosen)
      if (pageParam !== null) params.set('before', pageParam)
      return getJson(`/api/audit-log?${params.toString()}`, pageSchema)
    },
    initialPageParam: null,
    getNextPageParam: (page: z.infer<typeof pageSchema>) => page.next,
  }))
}
