import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { slaMetrics } from '@/features/service-desk/queue'
import { priorities } from '@/features/service-desk/request'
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

function slaGoalsPath(key: string, requestTypeId: string | null) {
  const supportDesk = `/api/support-desks/${encodeURIComponent(key)}`
  return requestTypeId === null
    ? `${supportDesk}/sla-goals`
    : `${supportDesk}/request-types/${encodeURIComponent(requestTypeId)}/sla-goals`
}

function slaGoalsQuery(key: string, requestTypeId: string | null) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'sla-goals', requestTypeId],
    queryFn: () => getJson(slaGoalsPath(key, requestTypeId), slaGoalsSchema),
  })
}

export function useSlaGoals(
  key: MaybeRefOrGetter<string>,
  requestTypeId: MaybeRefOrGetter<string | null> = null,
) {
  return useQuery(() => slaGoalsQuery(toValue(key), toValue(requestTypeId)))
}

export function useSaveSlaGoals(
  key: MaybeRefOrGetter<string>,
  requestTypeId: MaybeRefOrGetter<string | null> = null,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: SlaGoals) =>
      sendJson('PUT', slaGoalsPath(toValue(key), toValue(requestTypeId)), input, slaGoalsSchema),
    onSuccess: (goals) => {
      queryClient.setQueryData(slaGoalsQuery(toValue(key), toValue(requestTypeId)).queryKey, goals)
    },
  })
}
