import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const maxWebhooks = 10

const webhookSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  requestTypeId: z.string(),
  createdAt: z.string(),
  lastReceivedAt: z.string().nullable(),
})
export type Webhook = z.infer<typeof webhookSchema>

const createdSchema = z.object({ webhook: webhookSchema, url: z.string() })

function webhooksQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'webhooks'],
    queryFn: () =>
      getJson('/api/services/{key}/webhooks', z.array(webhookSchema), { path: { key } }),
  })
}

export function useWebhooks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => webhooksQuery(toValue(key)))
}

export function useCreateWebhook(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (draft: { name: string; requestTypeId: string }) =>
      sendJson('POST', '/api/services/{key}/webhooks', draft, createdSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: () => queryClient.invalidateQueries(webhooksQuery(toValue(key))),
  })
}

export function useDeleteWebhook(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/services/{key}/webhooks/{id}', { path: { key: toValue(key), id } }),
    onSuccess: () => queryClient.invalidateQueries(webhooksQuery(toValue(key))),
  })
}
