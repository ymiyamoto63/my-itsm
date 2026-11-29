import { useInfiniteQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson } from '@/shared/api/http'

export const auditAreas = ['USERS', 'PROJECTS'] as const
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
    'PROJECT_CREATED',
    'PROJECT_DETAILS_CHANGED',
    'PORTAL_CHANGED',
    'CALENDAR_CHANGED',
    'REQUEST_TYPE_CREATED',
    'REQUEST_TYPE_CHANGED',
    'REQUEST_TYPE_DELETED',
    'EMAIL_CHANNEL_CHANGED',
    'EMAIL_CHANNEL_DELETED',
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
