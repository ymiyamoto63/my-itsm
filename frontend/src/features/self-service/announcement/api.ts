import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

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

export type Announcement = z.infer<typeof announcementSchema>
export type AnnouncementBody = Omit<Announcement, 'id'>

export const TITLE_LIMIT = 100
export const BODY_LIMIT = 2_000
export const UPCOMING_DAYS = 30

export function useCurrentAnnouncements(itServiceKey: MaybeRefOrGetter<string | null>) {
  return useQuery(() => {
    const key = toValue(itServiceKey)
    return {
      queryKey: ['announcements', 'current', key],
      queryFn: () =>
        getJson(
          key === null
            ? '/api/announcements/current'
            : `/api/announcements/current?${new URLSearchParams({ itService: key }).toString()}`,
          announcementsSchema,
        ),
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
    queryFn: () => getJson('/api/announcements', announcementsSchema),
  })
}

function useAnnouncementMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['announcements'] }),
  })
}

export function useSaveAnnouncement() {
  return useAnnouncementMutation(({ id, body }: { id: string | null; body: AnnouncementBody }) =>
    id === null
      ? sendJson('POST', '/api/announcements', body, announcementSchema)
      : sendJson('PUT', `/api/announcements/${id}`, body, announcementSchema),
  )
}

export function useDeleteAnnouncement() {
  return useAnnouncementMutation((id: string) => remove(`/api/announcements/${id}`))
}
