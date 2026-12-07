import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { customerScopeKinds } from '@/features/platform/it-service'
import { getJson, remove, sendForJson, sendJson } from '@/shared/api/http'

export const tones = ['INFO', 'MAINTENANCE', 'OUTAGE'] as const
export type Tone = (typeof tones)[number]

const announcementSchema = z.object({
  id: z.uuid(),
  itServiceKey: z.string().nullable(),
  title: z.string(),
  body: z.string(),
  tone: z.enum(tones),
  startsAt: z.iso.datetime({ offset: true }),
  endsAt: z.iso.datetime({ offset: true }).nullable(),
})
const announcementsSchema = z.array(announcementSchema)
const managedAnnouncementSchema = announcementSchema.extend({
  customers: z.array(z.object({ kind: z.enum(customerScopeKinds), id: z.uuid() })),
  notifiedAt: z.iso.datetime({ offset: true }).nullable(),
})

const serviceConditions = ['OPERATIONAL', 'MAINTENANCE', 'OUTAGE'] as const
export type ServiceCondition = (typeof serviceConditions)[number]

const serviceStatusSchema = z.object({
  itServiceKey: z.string(),
  itServiceName: z.string(),
  condition: z.enum(serviceConditions),
  current: announcementsSchema,
  upcoming: announcementsSchema,
})
const statusPageSchema = z.object({
  general: announcementsSchema,
  services: z.array(serviceStatusSchema),
})

export type ManagedAnnouncement = z.infer<typeof managedAnnouncementSchema>
export type AnnouncementBody = Omit<ManagedAnnouncement, 'id' | 'notifiedAt'>

export const TITLE_LIMIT = 100
export const BODY_LIMIT = 2_000
export const UPCOMING_DAYS = 30

export function useCurrentAnnouncements(itServiceKey: MaybeRefOrGetter<string | null>) {
  return useQuery(() => {
    const key = toValue(itServiceKey)
    return {
      queryKey: ['announcements', 'current', key],
      queryFn: () =>
        getJson('/api/announcements/current', announcementsSchema, {
          query: { itService: key ?? undefined },
        }),
    }
  })
}

export function useServiceStatus() {
  return useQuery({
    queryKey: ['announcements', 'status'],
    queryFn: () => getJson('/api/service-status', statusPageSchema),
  })
}

export function useAnnouncements() {
  return useQuery({
    queryKey: ['announcements', 'all'],
    queryFn: () => getJson('/api/announcements', z.array(managedAnnouncementSchema)),
  })
}

function useAnnouncementMutation<T, R>(mutationFn: (input: T) => Promise<R>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['announcements'] }),
  })
}

export function useSaveAnnouncement() {
  return useAnnouncementMutation(({ id, body }: { id: string | null; body: AnnouncementBody }) =>
    id === null
      ? sendJson('POST', '/api/announcements', body, managedAnnouncementSchema)
      : sendJson('PUT', '/api/announcements/{id}', body, managedAnnouncementSchema, {
          path: { id },
        }),
  )
}

export function useMailAnnouncement() {
  return useAnnouncementMutation((id: string) =>
    sendForJson('POST', '/api/announcements/{id}/mail', z.object({ recipients: z.number() }), {
      path: { id },
    }),
  )
}

export function useDeleteAnnouncement() {
  return useAnnouncementMutation((id: string) =>
    remove('/api/announcements/{id}', { path: { id } }),
  )
}
