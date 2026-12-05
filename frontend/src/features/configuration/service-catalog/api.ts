import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { workCategories } from '@/features/platform/support-desk'
import { priorities, statusCategories } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const tiers = ['TIER_1', 'TIER_2', 'TIER_3', 'TIER_4'] as const
export type Tier = (typeof tiers)[number]

const serviceSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  description: z.string(),
  tier: z.enum(tiers),
  owner: z.object({ id: z.uuid(), displayName: z.string() }).nullable(),
  supportDesk: z.object({ key: z.string(), name: z.string() }).nullable(),
})

export type ItService = z.infer<typeof serviceSchema>
export interface ServiceBody {
  name: string
  description: string
  tier: Tier
  ownerId: string | null
  supportDesk: string | null
}

export function bodyOf(service: ItService): ServiceBody {
  return {
    name: service.name,
    description: service.description,
    tier: service.tier,
    ownerId: service.owner?.id ?? null,
    supportDesk: service.supportDesk?.key ?? null,
  }
}

export const NAME_LIMIT = 100
export const DESCRIPTION_LIMIT = 2_000
export const MAX_SERVICES = 200

export function useServices() {
  return useQuery({
    queryKey: ['services'],
    queryFn: () => getJson('/api/services', z.array(serviceSchema)),
  })
}

function useServiceMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['services'] }),
  })
}

export function useSaveService() {
  return useServiceMutation(({ id, body }: { id: string | null; body: ServiceBody }) =>
    id === null
      ? sendJson('POST', '/api/services', body, serviceSchema)
      : sendJson('PUT', `/api/services/${id}`, body, serviceSchema),
  )
}

export function useDeleteService() {
  return useServiceMutation((id: string) => remove(`/api/services/${id}`))
}

const linkedServiceSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  owner: z.string().nullable(),
})
const affectedRequestSchema = z.object({
  key: z.string(),
  summary: z.string(),
  workCategory: z.enum(workCategories),
  priority: z.enum(priorities),
  status: z.object({ name: z.string(), category: z.enum(statusCategories) }),
  assignee: z.string().nullable(),
  updatedAt: z.iso.datetime({ offset: true }),
})

export const MAX_SERVICES_PER_REQUEST = 10

const requestServicesPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/services`

export function useRequestServices(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['services', 'of-request', toValue(key)],
    queryFn: () => getJson(requestServicesPath(toValue(key)), z.array(linkedServiceSchema)),
  }))
}

export function useSuggestedServices(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['assets', 'suggested-services', toValue(key)],
    queryFn: () =>
      getJson(`${requestServicesPath(toValue(key))}/suggested`, z.array(linkedServiceSchema)),
  }))
}

export function useLinkServices(key: MaybeRefOrGetter<string>) {
  return useServiceMutation((ids: string[]) =>
    sendJson(
      'PUT',
      requestServicesPath(toValue(key)),
      { serviceIds: ids },
      z.array(linkedServiceSchema),
    ),
  )
}

export function useOpenRequestCounts() {
  return useQuery({
    queryKey: ['services', 'open-request-counts'],
    queryFn: () => getJson('/api/services/open-request-counts', z.record(z.string(), z.number())),
  })
}

export function useOpenRequests(id: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['services', toValue(id), 'open-requests'],
    queryFn: () =>
      getJson(
        `/api/services/${encodeURIComponent(toValue(id))}/open-requests`,
        z.array(affectedRequestSchema),
      ),
  }))
}
