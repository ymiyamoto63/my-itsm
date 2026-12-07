import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { statusCategories } from '@/features/service-desk/request'
import { getJson, remove, sendForJson, sendJson } from '@/shared/api/http'

const reviewSchema = z.object({
  cause: z.string(),
  actions: z.string(),
  reviewedBy: z.string(),
  reviewedAt: z.iso.datetime({ offset: true }),
})
const incidentSchema = z.object({
  declaredBy: z.string(),
  declaredAt: z.iso.datetime({ offset: true }),
  review: reviewSchema.nullable(),
})
const declaredSchema = incidentSchema.extend({
  key: z.string(),
  summary: z.string(),
  status: z.object({ name: z.string(), category: z.enum(statusCategories) }),
  assignee: z.string().nullable(),
})

export type DeclaredIncident = z.infer<typeof declaredSchema>
export interface ReviewBody {
  cause: string
  actions: string
}

export const REVIEW_LIMIT = 5_000

export function useMajorIncidents() {
  return useQuery({
    queryKey: ['major-incidents'],
    queryFn: () => getJson('/api/major-incidents', z.array(declaredSchema)),
    refetchInterval: 60_000,
  })
}

export function useMajorIncident(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['major-incidents', 'of-request', toValue(key)],
    queryFn: () =>
      getJson(
        '/api/requests/{key}/major-incident',
        z.object({ incident: incidentSchema.nullable() }),
        { path: { key: toValue(key) } },
      ),
  }))
}

function useIncidentMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['major-incidents'] }),
  })
}

export function useDeclareMajorIncident(key: MaybeRefOrGetter<string>) {
  return useIncidentMutation(() =>
    sendForJson('PUT', '/api/requests/{key}/major-incident', incidentSchema, {
      path: { key: toValue(key) },
    }),
  )
}

export function useWithdrawMajorIncident(key: MaybeRefOrGetter<string>) {
  return useIncidentMutation(() =>
    remove('/api/requests/{key}/major-incident', { path: { key: toValue(key) } }),
  )
}

export function useReviewMajorIncident(key: MaybeRefOrGetter<string>) {
  return useIncidentMutation((body: ReviewBody) =>
    sendJson('PUT', '/api/requests/{key}/major-incident/review', body, incidentSchema, {
      path: { key: toValue(key) },
    }),
  )
}
