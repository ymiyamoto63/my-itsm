import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

export const agentAccesses = ['ALL_AGENTS', 'LISTED'] as const
export type AgentAccess = (typeof agentAccesses)[number]

const projectAgentsSchema = z.object({
  access: z.enum(agentAccesses),
  agents: z.array(z.object({ id: z.uuid(), displayName: z.string(), email: z.string() })),
})

export interface ProjectAgentsInput {
  access: AgentAccess
  agentIds: string[]
}

function projectAgentsQuery(key: string) {
  return queryOptions({
    queryKey: ['projects', key, 'agents'],
    queryFn: () => getJson(`/api/projects/${encodeURIComponent(key)}/agents`, projectAgentsSchema),
  })
}

export function useProjectAgents(key: MaybeRefOrGetter<string>) {
  return useQuery(() => projectAgentsQuery(toValue(key)))
}

export function useSaveProjectAgents(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: ProjectAgentsInput) =>
      sendJson(
        'PUT',
        `/api/projects/${encodeURIComponent(toValue(key))}/agents`,
        input,
        projectAgentsSchema,
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData(projectAgentsQuery(toValue(key)).queryKey, saved)
    },
  })
}
