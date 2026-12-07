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
      getJson('/api/customers', z.array(customerSchema), { query: { text: toValue(text) } }),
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

export function useRaiseOnBehalf(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: BehalfInput) =>
      sendJson(
        'POST',
        '/api/services/{itServiceKey}/requests/on-behalf',
        input,
        z.object({ key: z.string() }),
        { path: { itServiceKey: toValue(itServiceKey) } },
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['queue'] }),
  })
}
