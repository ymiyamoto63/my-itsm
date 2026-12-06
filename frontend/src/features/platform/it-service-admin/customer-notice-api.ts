import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const customerEvents = ['SUBMITTED', 'REPLIED', 'STATUS_CHANGED'] as const
type CustomerEvent = (typeof customerEvents)[number]

const customerNoticeSchema = z.object({
  event: z.enum(customerEvents),
  enabled: z.boolean(),
  subject: z.string(),
  body: z.string(),
  customized: z.boolean(),
  placeholders: z.array(z.string()),
})
export type CustomerNotice = z.infer<typeof customerNoticeSchema>

const noticesSchema = z.array(customerNoticeSchema)

function noticesQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'customer-notices'],
    queryFn: () =>
      getJson('/api/services/{key}/customer-notices', noticesSchema, { path: { key } }),
  })
}

export function useCustomerNotices(key: MaybeRefOrGetter<string>) {
  return useQuery(() => noticesQuery(toValue(key)))
}

export interface NoticeInput {
  enabled: boolean
  subject: string
  body: string
}

export function useSaveCustomerNotice(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ event, input }: { event: CustomerEvent; input: NoticeInput | null }) => {
      const path = { key: toValue(key), event }
      return input === null
        ? remove('/api/services/{key}/customer-notices/{event}', { path }).then(() =>
            getJson('/api/services/{key}/customer-notices', noticesSchema, {
              path: { key: path.key },
            }),
          )
        : sendJson('PUT', '/api/services/{key}/customer-notices/{event}', input, noticesSchema, {
            path,
          })
    },
    onSuccess: (saved) => {
      queryClient.setQueryData(noticesQuery(toValue(key)).queryKey, saved)
    },
  })
}
