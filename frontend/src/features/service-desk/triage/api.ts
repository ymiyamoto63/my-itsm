import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { priorities, type Priority } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

export const levels = ['HIGH', 'MEDIUM', 'LOW'] as const
export type Level = (typeof levels)[number]

const weights: Record<Level, number> = { HIGH: 2, MEDIUM: 1, LOW: 0 }

export function priorityOf(impact: Level, urgency: Level): Priority {
  return priorities[4 - weights[impact] - weights[urgency]] ?? 'LOWEST'
}

const assessmentSchema = z.object({
  impact: z.enum(levels).nullable(),
  urgency: z.enum(levels).nullable(),
  priority: z.enum(priorities).nullable(),
})

function path(key: string) {
  return `/api/requests/${encodeURIComponent(key)}/assessment`
}

export function useAssessment(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assessment', toValue(key)],
    queryFn: () => getJson(path(toValue(key)), assessmentSchema),
  }))
}

export function useAssess(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { impact: Level; urgency: Level }) =>
      sendJson('PUT', path(toValue(key)), body, assessmentSchema),
    onSuccess: (assessment) => {
      queryClient.setQueryData(['assessment', toValue(key)], assessment)
    },
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['requests', toValue(key)] }),
        queryClient.invalidateQueries({ queryKey: ['queue'] }),
      ]),
  })
}
