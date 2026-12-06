import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { tones, type AnnouncementBody } from '@/features/self-service/announcement'
import { getJson, sendJson } from '@/shared/api/http'

const requestAnnouncementSchema = z.object({
  id: z.uuid(),
  itServiceKey: z.string().nullable(),
  title: z.string(),
  tone: z.enum(tones),
  startsAt: z.iso.datetime({ offset: true }),
  endsAt: z.iso.datetime({ offset: true }).nullable(),
  notifiedAt: z.iso.datetime({ offset: true }).nullable(),
})

const path = (key: string) => `/api/requests/${encodeURIComponent(key)}/announcements`

export function useRequestAnnouncements(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['announcements', 'of-request', toValue(key)],
    queryFn: () => getJson(path(toValue(key)), z.array(requestAnnouncementSchema)),
  }))
}

export function useAnnounceRequest(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: AnnouncementBody) =>
      sendJson('POST', path(toValue(key)), body, requestAnnouncementSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['announcements'] }),
  })
}
