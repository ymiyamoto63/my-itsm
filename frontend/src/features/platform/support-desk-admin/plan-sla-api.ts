import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { slaMetrics } from '@/features/service-desk/queue'
import { priorities } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

const planSlaSchema = z.object({
  planId: z.uuid(),
  planName: z.string(),
  serviceName: z.string(),
  aroundTheClock: z.boolean(),
  goals: z.array(
    z.object({
      metric: z.enum(slaMetrics),
      priority: z.enum(priorities),
      targetMinutes: z.number().int(),
    }),
  ),
  metricGoals: z.array(
    z.object({
      metric: z.string(),
      priority: z.enum(priorities),
      targetMinutes: z.number().int(),
    }),
  ),
})
export type PlanSla = z.infer<typeof planSlaSchema>
export type PlanSlaInput = Pick<PlanSla, 'aroundTheClock' | 'goals' | 'metricGoals'>

function planSlasQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'plan-slas'],
    queryFn: () =>
      getJson(`/api/support-desks/${encodeURIComponent(key)}/plan-slas`, z.array(planSlaSchema)),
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
        `/api/support-desks/${encodeURIComponent(toValue(key))}/plan-slas/${encodeURIComponent(toValue(planId))}`,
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
