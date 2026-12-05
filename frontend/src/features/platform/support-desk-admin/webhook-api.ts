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

function webhooksPath(key: string) {
  return `/api/support-desks/${encodeURIComponent(key)}/webhooks`
}

function webhooksQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'webhooks'],
    queryFn: () => getJson(webhooksPath(key), z.array(webhookSchema)),
  })
}

export function useWebhooks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => webhooksQuery(toValue(key)))
}

export function useCreateWebhook(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (draft: { name: string; requestTypeId: string }) =>
      sendJson('POST', webhooksPath(toValue(key)), draft, createdSchema),
    onSuccess: () => queryClient.invalidateQueries(webhooksQuery(toValue(key))),
  })
}

export function useDeleteWebhook(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => remove(`${webhooksPath(toValue(key))}/${encodeURIComponent(id)}`),
    onSuccess: () => queryClient.invalidateQueries(webhooksQuery(toValue(key))),
  })
}
