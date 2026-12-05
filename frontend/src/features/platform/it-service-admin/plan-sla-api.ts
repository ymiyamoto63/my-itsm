import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'
import { metricGoalSchema } from './sla-goals-api'

const planSlaSchema = z.object({
  planId: z.uuid(),
  planName: z.string(),
  serviceName: z.string(),
  aroundTheClock: z.boolean(),
  goals: z.array(metricGoalSchema),
})
export type PlanSla = z.infer<typeof planSlaSchema>
export type PlanSlaInput = Pick<PlanSla, 'aroundTheClock' | 'goals'>

function planSlasQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'plan-slas'],
    queryFn: () =>
      getJson(`/api/services/${encodeURIComponent(key)}/plan-slas`, z.array(planSlaSchema)),
  })
}

export function usePlanSlas(key: MaybeRefOrGetter<string>) {
  return useQuery(() => planSlasQuery(toValue(key)))
}

export function useSavePlanSla(key: MaybeRefOrGetter<string>, planId: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: PlanSlaInput) =>
      sendJson(
        'PUT',
        `/api/services/${encodeURIComponent(toValue(key))}/plan-slas/${encodeURIComponent(toValue(planId))}`,
        input,
        planSlaSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(planSlasQuery(toValue(key)).queryKey, (current: PlanSla[] = []) =>
        current.map((plan) => (plan.planId === saved.planId ? saved : plan)),
      )
    },
  })
}
