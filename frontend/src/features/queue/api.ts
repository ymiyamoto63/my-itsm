import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { requestSchema } from '@/features/request'
import { getJson } from '@/shared/api/http'

export const queueViews = ['MINE', 'UNASSIGNED', 'OPEN', 'DONE'] as const
export type QueueView = (typeof queueViews)[number]

function queueQuery(view: QueueView) {
  return queryOptions({
    queryKey: ['queue', view],
    queryFn: () => getJson(`/api/queue?view=${view}`, z.array(requestSchema)),
  })
}

export function useQueue(view: MaybeRefOrGetter<QueueView>) {
  return useQuery(() => queueQuery(toValue(view)))
}

export const slaMetrics = ['FIRST_RESPONSE', 'RESOLUTION'] as const
export type SlaMetric = (typeof slaMetrics)[number]

const slaClockSchema = z.object({
  metric: z.enum(slaMetrics),
  phase: z.enum(['RUNNING', 'PAUSED', 'STOPPED']),
  goalMinutes: z.number().int(),
  elapsedMinutes: z.number().int(),
})
export type SlaClock = z.infer<typeof slaClockSchema>

const slaSchema = z.array(z.object({ request: z.string(), clocks: z.array(slaClockSchema) }))

const SLA_REFRESH_MS = 60_000

export function useSla(keys: MaybeRefOrGetter<string[]>) {
  return useQuery(() => {
    const requests = toValue(keys)
    return {
      queryKey: ['queue', 'sla', requests],
      queryFn: async () => {
        const measured = await getJson(
          `/api/sla?requests=${requests.map(encodeURIComponent).join(',')}`,
          slaSchema,
        )
        return new Map(measured.map((entry) => [entry.request, entry.clocks]))
      },
      enabled: requests.length > 0,
      refetchInterval: SLA_REFRESH_MS,
    }
  })
}
