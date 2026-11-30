import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const tiers = ['TIER_1', 'TIER_2', 'TIER_3', 'TIER_4'] as const
export type Tier = (typeof tiers)[number]

const serviceSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  description: z.string(),
  tier: z.enum(tiers),
})

export type ItService = z.infer<typeof serviceSchema>
export type ServiceBody = Omit<ItService, 'id'>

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
