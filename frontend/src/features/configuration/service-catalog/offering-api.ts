import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const offeringSchema = z.object({
  plans: z.array(
    z.object({
      id: z.uuid(),
      name: z.string(),
      description: z.string(),
      optionIds: z.array(z.uuid()),
      availabilityTarget: z.number().nullable(),
    }),
  ),
  options: z.array(z.object({ id: z.uuid(), name: z.string(), description: z.string() })),
})

type Offering = z.infer<typeof offeringSchema>
export type Plan = Offering['plans'][number]
export type ServiceOption = Offering['options'][number]
export interface PlanBody {
  name: string
  description: string
  optionIds: string[]
  availabilityTarget: number | null
}
export interface OptionBody {
  name: string
  description: string
}

export const PLAN_NAME_LIMIT = 100
export const PLAN_DESCRIPTION_LIMIT = 1_000
export const MAX_PLANS = 10
export const MAX_OPTIONS = 20

export function parseAvailabilityTarget(text: string): number | null | undefined {
  const trimmed = text.trim()
  if (trimmed === '') return null
  if (!/^\d{1,3}(\.\d{1,3})?$/.test(trimmed)) return undefined
  const percent = Number(trimmed)
  return percent > 0 && percent <= 100 ? percent : undefined
}

const offeringKey = (serviceId: string) => ['services', serviceId, 'offering']

export function useOffering(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: offeringKey(toValue(serviceId)),
    queryFn: () =>
      getJson('/api/service-catalog/{id}/offering', offeringSchema, {
        path: { id: toValue(serviceId) },
      }),
  }))
}

function useOfferingMutation<T>(
  serviceId: MaybeRefOrGetter<string>,
  mutationFn: (input: T) => Promise<unknown>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: offeringKey(toValue(serviceId)) }),
  })
}

export function useSavePlan(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, ({ id, body }: { id: string | null; body: PlanBody }) =>
    id === null
      ? sendJson('POST', '/api/service-catalog/{id}/plans', body, offeringSchema, {
          path: { id: toValue(serviceId) },
        })
      : sendJson('PUT', '/api/service-plans/{id}', body, offeringSchema, { path: { id } }),
  )
}

export function useDeletePlan(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (id: string) =>
    remove('/api/service-plans/{id}', { path: { id } }),
  )
}

export function useReorderPlans(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (planIds: string[]) =>
    sendJson('PUT', '/api/service-catalog/{id}/plan-order', { planIds }, offeringSchema, {
      path: { id: toValue(serviceId) },
    }),
  )
}

export function useSaveOption(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, ({ id, body }: { id: string | null; body: OptionBody }) =>
    id === null
      ? sendJson('POST', '/api/service-catalog/{id}/options', body, offeringSchema, {
          path: { id: toValue(serviceId) },
        })
      : sendJson('PUT', '/api/service-options/{id}', body, offeringSchema, { path: { id } }),
  )
}

export function useDeleteOption(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (id: string) =>
    remove('/api/service-options/{id}', { path: { id } }),
  )
}

export function moved(ids: string[], index: number, step: -1 | 1): string[] {
  const target = index + step
  if (target < 0 || target >= ids.length) return ids
  const next = [...ids]
  next.splice(target, 0, ...next.splice(index, 1))
  return next
}

const catalogPlansSchema = z.array(
  z.object({ id: z.uuid(), name: z.string(), serviceName: z.string() }),
)

export function useCatalogPlans() {
  return useQuery(() => ({
    queryKey: ['service-plans'],
    queryFn: () => getJson('/api/service-plans', catalogPlansSchema),
  }))
}
