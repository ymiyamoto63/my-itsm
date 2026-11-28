import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { slaMetrics } from '@/features/queue'
import { priorities } from '@/features/request'
import { getJson, sendJson } from '@/shared/api/http'

const slaGoalsSchema = z.object({
  goals: z.array(
    z.object({
      metric: z.enum(slaMetrics),
      priority: z.enum(priorities),
      targetMinutes: z.number().int(),
    }),
  ),
})
export type SlaGoals = z.infer<typeof slaGoalsSchema>

function slaGoalsQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'sla-goals'],
    queryFn: () => getJson(`/api/projects/${encodeURIComponent(key)}/sla-goals`, slaGoalsSchema),
  })
}

export function useSlaGoals(key: MaybeRefOrGetter<string>) {
  return useQuery(() => slaGoalsQuery(toValue(key)))
}

export function useSaveSlaGoals(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: SlaGoals) =>
      sendJson(
        'PUT',
        `/api/projects/${encodeURIComponent(toValue(key))}/sla-goals`,
        input,
        slaGoalsSchema,
      ),
    onSuccess: (goals) => {
      queryClient.setQueryData(slaGoalsQuery(toValue(key)).queryKey, goals)
    },
  })
}
