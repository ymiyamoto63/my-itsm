import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { priorities, statusCategories } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

export const slaStarts = ['REQUEST_CREATED', 'WORK_STARTED'] as const
export const slaStops = ['FIRST_REPLY', 'WORK_STARTED', 'RESOLVED'] as const

const slaMetricsSchema = z.object({
  metrics: z.array(
    z.object({
      id: z.uuid().nullable(),
      name: z.string(),
      startsOn: z.enum(slaStarts),
      stopsOn: z.enum(slaStops),
      pausedIn: z.array(z.enum(statusCategories)),
      goals: z.array(z.object({ priority: z.enum(priorities), targetMinutes: z.number().int() })),
    }),
  ),
})
export type SlaMetrics = z.infer<typeof slaMetricsSchema>
export type SlaMetric = SlaMetrics['metrics'][number]

function slaMetricsQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'sla-metrics'],
    queryFn: () =>
      getJson(`/api/services/${encodeURIComponent(key)}/sla-metrics`, slaMetricsSchema),
  })
}

export function useSlaMetrics(key: MaybeRefOrGetter<string>) {
  return useQuery(() => slaMetricsQuery(toValue(key)))
}

export function useSaveSlaMetrics(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: SlaMetrics) =>
      sendJson(
        'PUT',
        `/api/services/${encodeURIComponent(toValue(key))}/sla-metrics`,
        input,
        slaMetricsSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(slaMetricsQuery(toValue(key)).queryKey, saved)
    },
  })
}
