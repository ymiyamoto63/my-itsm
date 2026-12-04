import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

export const portalAccesses = ['EVERYONE', 'INVITED'] as const
export type PortalAccess = (typeof portalAccesses)[number]

const portalAccessSchema = z.object({
  access: z.enum(portalAccesses),
  customers: z.array(z.object({ id: z.uuid(), displayName: z.string(), email: z.string() })),
  organizations: z.array(z.object({ id: z.uuid(), name: z.string() })),
})

export interface PortalAccessInput {
  access: PortalAccess
  customerIds: string[]
  organizationIds: string[]
}

function portalAccessQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'portal-access'],
    queryFn: () =>
      getJson(`/api/projects/${encodeURIComponent(key)}/portal-access`, portalAccessSchema),
  })
}

export function usePortalAccess(key: MaybeRefOrGetter<string>) {
  return useQuery(() => portalAccessQuery(toValue(key)))
}

export function useSavePortalAccess(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: PortalAccessInput) =>
      sendJson(
        'PUT',
        `/api/projects/${encodeURIComponent(toValue(key))}/portal-access`,
        input,
        portalAccessSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(portalAccessQuery(toValue(key)).queryKey, saved)
    },
  })
}
