import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const emailChannelSchema = z.object({
  address: z.string(),
  requestTypeId: z.string(),
})
export type EmailChannel = z.infer<typeof emailChannelSchema>

const emailChannelResponseSchema = z.object({ channel: emailChannelSchema.nullable() })

function emailChannelQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'email-channel'],
    queryFn: () =>
      getJson('/api/services/{key}/email-channel', emailChannelResponseSchema, { path: { key } }),
  })
}

export function useEmailChannel(key: MaybeRefOrGetter<string>) {
  return useQuery(() => emailChannelQuery(toValue(key)))
}

export function useSaveEmailChannel(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (channel: EmailChannel | null) =>
      channel === null
        ? remove('/api/services/{key}/email-channel', { path: { key: toValue(key) } }).then(() => ({
            channel: null,
          }))
        : sendJson(
            'PUT',
            '/api/services/{key}/email-channel',
            channel,
            emailChannelResponseSchema,
            { path: { key: toValue(key) } },
          ),
    onSuccess: (saved) => {
      queryClient.setQueryData(emailChannelQuery(toValue(key)).queryKey, saved)
    },
  })
}
