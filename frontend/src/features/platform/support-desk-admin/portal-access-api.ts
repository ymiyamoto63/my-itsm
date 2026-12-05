import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

export const portalAccesses = ['EVERYONE', 'CONTRACTED'] as const
export type PortalAccess = (typeof portalAccesses)[number]

const portalAccessSchema = z.object({ access: z.enum(portalAccesses) })

function portalAccessQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'portal-access'],
    queryFn: () =>
      getJson(`/api/support-desks/${encodeURIComponent(key)}/portal-access`, portalAccessSchema),
  })
}

export function usePortalAccess(key: MaybeRefOrGetter<string>) {
  return useQuery(() => portalAccessQuery(toValue(key)))
}

export function useSavePortalAccess(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (access: PortalAccess) =>
      sendJson(
        'PUT',
        `/api/support-desks/${encodeURIComponent(toValue(key))}/portal-access`,
        { access },
        portalAccessSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(portalAccessQuery(toValue(key)).queryKey, saved)
    },
  })
}
