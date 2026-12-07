import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const statusSchema = z.object({ enabled: z.boolean(), connected: z.boolean() })

const assistantStatusQuery = queryOptions({
  queryKey: ['assistant'],
  queryFn: () => getJson('/api/assistant', statusSchema),
})

export function useAssistantStatus(signedIn: MaybeRefOrGetter<boolean> = true) {
  return useQuery(() => ({ ...assistantStatusQuery, enabled: toValue(signedIn) }))
}

export function useSetAssistant() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (enabled: boolean) =>
      sendJson('PUT', '/api/settings/assistant', { enabled }, statusSchema),
    onSuccess: (status) => {
      queryClient.setQueryData(assistantStatusQuery.queryKey, status)
    },
  })
}
