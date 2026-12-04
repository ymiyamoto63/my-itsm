import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { statusCategories } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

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

const incidentPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/major-incident`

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
      getJson(incidentPath(toValue(key)), z.object({ incident: incidentSchema.nullable() })),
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
  return useIncidentMutation(() => sendJson('PUT', incidentPath(toValue(key)), {}, incidentSchema))
}

export function useWithdrawMajorIncident(key: MaybeRefOrGetter<string>) {
  return useIncidentMutation(() => remove(incidentPath(toValue(key))))
}

export function useReviewMajorIncident(key: MaybeRefOrGetter<string>) {
  return useIncidentMutation((body: ReviewBody) =>
    sendJson('PUT', `${incidentPath(toValue(key))}/review`, body, incidentSchema),
  )
}
