import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const emailChannelSchema = z.object({
  address: z.string(),
  requestTypeId: z.string(),
})
export type EmailChannel = z.infer<typeof emailChannelSchema>

const emailChannelResponseSchema = z.object({
  channel: emailChannelSchema.nullable(),
  domain: z.string().nullable(),
})

function emailChannelPath(key: string) {
  return `api/projects/${encodeURIComponent(key)}/email-channel`
}

function emailChannelQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'email-channel'],
    queryFn: () => getJson(emailChannelPath(key), emailChannelResponseSchema),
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
        ? remove(emailChannelPath(toValue(key))).then(() =>
            emailChannelResponseSchema.parse({
              channel: null,
              domain:
                queryClient.getQueryData(emailChannelQuery(toValue(key)).queryKey)?.domain ?? null,
            }),
          )
        : sendJson('PUT', emailChannelPath(toValue(key)), channel, emailChannelResponseSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(emailChannelQuery(toValue(key)).queryKey, saved)
    },
  })
}
