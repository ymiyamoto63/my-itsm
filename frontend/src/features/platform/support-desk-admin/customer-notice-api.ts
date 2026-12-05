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

function noticesPath(key: string) {
  return `/api/support-desks/${encodeURIComponent(key)}/customer-notices`
}

function noticesQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'customer-notices'],
    queryFn: () => getJson(noticesPath(key), noticesSchema),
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
      const path = `${noticesPath(toValue(key))}/${event}`
      return input === null
        ? remove(path).then(() => getJson(noticesPath(toValue(key)), noticesSchema))
        : sendJson('PUT', path, input, noticesSchema)
    },
    onSuccess: (saved) => {
      queryClient.setQueryData(noticesQuery(toValue(key)).queryKey, saved)
    },
  })
}
