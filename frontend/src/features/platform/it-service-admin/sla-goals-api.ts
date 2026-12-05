import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { priorities } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

export const metricGoalSchema = z.object({
  metricId: z.uuid(),
  priority: z.enum(priorities),
  targetMinutes: z.number().int(),
})
export type MetricGoal = z.infer<typeof metricGoalSchema>

const typeGoalsSchema = z.object({ goals: z.array(metricGoalSchema) })
export type TypeGoals = z.infer<typeof typeGoalsSchema>

function typeGoalsPath(key: string, requestTypeId: string) {
  return `/api/services/${encodeURIComponent(key)}/request-types/${encodeURIComponent(requestTypeId)}/sla-goals`
}

function typeGoalsQuery(key: string, requestTypeId: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'sla-goals', requestTypeId],
    queryFn: () => getJson(typeGoalsPath(key, requestTypeId), typeGoalsSchema),
  })
}

export function useTypeGoals(
  key: MaybeRefOrGetter<string>,
  requestTypeId: MaybeRefOrGetter<string>,
) {
  return useQuery(() => typeGoalsQuery(toValue(key), toValue(requestTypeId)))
}

export function useSaveTypeGoals(
  key: MaybeRefOrGetter<string>,
  requestTypeId: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: TypeGoals) =>
      sendJson('PUT', typeGoalsPath(toValue(key), toValue(requestTypeId)), input, typeGoalsSchema),
    onSuccess: (goals) => {
      queryClient.setQueryData(typeGoalsQuery(toValue(key), toValue(requestTypeId)).queryKey, goals)
    },
  })
}
