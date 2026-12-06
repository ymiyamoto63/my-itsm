import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { tones } from '@/features/self-service/announcement'
import type { BodyOf } from '@/shared/api/contract'
import { getJson, sendJson } from '@/shared/api/http'

const requestAnnouncementSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  tone: z.enum(tones),
  startsAt: z.iso.datetime({ offset: true }),
  endsAt: z.iso.datetime({ offset: true }).nullable(),
  notifiedAt: z.iso.datetime({ offset: true }).nullable(),
})

export function useRequestAnnouncements(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['announcements', 'of-request', toValue(key)],
    queryFn: () =>
      getJson('/api/requests/{key}/announcements', z.array(requestAnnouncementSchema), {
        path: { key: toValue(key) },
      }),
  }))
}

export function useAnnounceRequest(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: BodyOf<'POST', '/api/requests/{key}/announcements'>) =>
      sendJson('POST', '/api/requests/{key}/announcements', body, requestAnnouncementSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['announcements'] }),
  })
}
