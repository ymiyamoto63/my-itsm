import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

export const agentAccesses = ['ALL_AGENTS', 'LISTED'] as const
export type AgentAccess = (typeof agentAccesses)[number]

const supportDeskAgentsSchema = z.object({
  access: z.enum(agentAccesses),
  agents: z.array(z.object({ id: z.uuid(), displayName: z.string(), email: z.string() })),
})

export interface SupportDeskAgentsInput {
  access: AgentAccess
  agentIds: string[]
}

function supportDeskAgentsQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'agents'],
    queryFn: () =>
      getJson(`/api/support-desks/${encodeURIComponent(key)}/agents`, supportDeskAgentsSchema),
  })
}

export function useSupportDeskAgents(key: MaybeRefOrGetter<string>) {
  return useQuery(() => supportDeskAgentsQuery(toValue(key)))
}

export function useSaveSupportDeskAgents(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: SupportDeskAgentsInput) =>
      sendJson(
        'PUT',
        `/api/support-desks/${encodeURIComponent(toValue(key))}/agents`,
        input,
        supportDeskAgentsSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(supportDeskAgentsQuery(toValue(key)).queryKey, saved)
    },
  })
}
