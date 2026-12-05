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
}
export interface OptionBody {
  name: string
  description: string
}

export const PLAN_NAME_LIMIT = 100
export const PLAN_DESCRIPTION_LIMIT = 1_000
export const MAX_PLANS = 10
export const MAX_OPTIONS = 20

const offeringKey = (serviceId: string) => ['services', serviceId, 'offering']

export function useOffering(serviceId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: offeringKey(toValue(serviceId)),
    queryFn: () =>
      getJson(
        `/api/service-catalog/${encodeURIComponent(toValue(serviceId))}/offering`,
        offeringSchema,
      ),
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

const servicePath = (serviceId: MaybeRefOrGetter<string>) =>
  `/api/service-catalog/${encodeURIComponent(toValue(serviceId))}`

export function useSavePlan(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, ({ id, body }: { id: string | null; body: PlanBody }) =>
    id === null
      ? sendJson('POST', `${servicePath(serviceId)}/plans`, body, offeringSchema)
      : sendJson('PUT', `/api/service-plans/${id}`, body, offeringSchema),
  )
}

export function useDeletePlan(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (id: string) => remove(`/api/service-plans/${id}`))
}

export function useReorderPlans(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (planIds: string[]) =>
    sendJson('PUT', `${servicePath(serviceId)}/plan-order`, { planIds }, offeringSchema),
  )
}

export function useSaveOption(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, ({ id, body }: { id: string | null; body: OptionBody }) =>
    id === null
      ? sendJson('POST', `${servicePath(serviceId)}/options`, body, offeringSchema)
      : sendJson('PUT', `/api/service-options/${id}`, body, offeringSchema),
  )
}

export function useDeleteOption(serviceId: MaybeRefOrGetter<string>) {
  return useOfferingMutation(serviceId, (id: string) => remove(`/api/service-options/${id}`))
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
