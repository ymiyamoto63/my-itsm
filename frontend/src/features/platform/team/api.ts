import {
  queryOptions,
  useMutation,
  useQueries,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const assignmentMethods = ['MANUAL', 'ROUND_ROBIN', 'FEWEST_OPEN'] as const
type AssignmentMethod = (typeof assignmentMethods)[number]

const teamSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  members: z.array(z.object({ id: z.uuid(), displayName: z.string() })),
  assignment: z.enum(assignmentMethods),
  requestTypes: z.array(z.object({ id: z.uuid(), name: z.string(), itServiceName: z.string() })),
})
const teamsSchema = z.array(teamSchema)

export type Team = z.infer<typeof teamSchema>
export interface TeamBody {
  name: string
  memberIds: string[]
  assignment: AssignmentMethod
  requestTypeIds: string[]
}

export const TEAM_NAME_LIMIT = 50
export const MAX_TEAMS = 50

function teamsQuery(itServiceKey: string) {
  return queryOptions({
    queryKey: ['teams', itServiceKey],
    queryFn: () => getJson(`/api/services/${encodeURIComponent(itServiceKey)}/teams`, teamsSchema),
  })
}

export function useTeams(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => teamsQuery(toValue(itServiceKey)))
}

export function useTeamsOf(itServiceKeys: MaybeRefOrGetter<string[]>) {
  return useQueries({
    queries: computed(() => toValue(itServiceKeys).map((key) => teamsQuery(key))),
    combine: (results) =>
      toValue(itServiceKeys).flatMap((itService, index) =>
        (results[index]?.data ?? []).map((team) => ({ itService, team })),
      ),
  })
}

export function useDepartmentTeams(departmentId: MaybeRefOrGetter<string>) {
  return useQuery(() =>
    queryOptions({
      queryKey: ['teams', 'department', toValue(departmentId)],
      queryFn: () => getJson(`/api/departments/${toValue(departmentId)}/teams`, teamsSchema),
    }),
  )
}

function useTeamMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['teams'] }),
        queryClient.invalidateQueries({ queryKey: ['requests'] }),
      ]),
  })
}

export function useCreateTeam(departmentId: MaybeRefOrGetter<string>) {
  return useTeamMutation((body: TeamBody) =>
    sendJson('POST', `/api/departments/${toValue(departmentId)}/teams`, body, teamSchema),
  )
}

export function useChangeTeam() {
  return useTeamMutation(({ id, ...body }: TeamBody & { id: string }) =>
    sendJson('PUT', `/api/teams/${id}`, body, teamSchema),
  )
}

export function useDeleteTeam() {
  return useTeamMutation((id: string) => remove(`/api/teams/${id}`))
}
