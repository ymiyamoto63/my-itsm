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

export function useAssessment(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assessment', toValue(key)],
    queryFn: () =>
      getJson('/api/requests/{key}/assessment', assessmentSchema, { path: { key: toValue(key) } }),
  }))
}

export function useAssess(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { impact: Level; urgency: Level }) =>
      sendJson('PUT', '/api/requests/{key}/assessment', body, assessmentSchema, {
        path: { key: toValue(key) },
      }),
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
