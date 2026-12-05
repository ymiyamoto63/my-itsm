import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const customerSchema = z.object({ id: z.uuid(), displayName: z.string(), email: z.string() })
export type Customer = z.infer<typeof customerSchema>

export function useCustomers(text: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['customers', toValue(text)],
    queryFn: () =>
      getJson(
        `/api/customers?${new URLSearchParams({ text: toValue(text) }).toString()}`,
        z.array(customerSchema),
      ),
    enabled: toValue(text).trim() !== '',
  }))
}

export interface BehalfInput {
  customerId: string
  requestTypeId: string
  summary: string
  details: string
  answers: Record<string, string>
}

export function useRaiseOnBehalf(supportDeskKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: BehalfInput) =>
      sendJson(
        'POST',
        `/api/support-desks/${encodeURIComponent(toValue(supportDeskKey))}/requests/on-behalf`,
        input,
        z.object({ key: z.string() }),
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['queue'] }),
  })
}
