import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const organizationSchema = z.object({ id: z.uuid(), name: z.string() })
type Organization = z.infer<typeof organizationSchema>

const memberSchema = z.object({ id: z.uuid(), email: z.string(), displayName: z.string() })
const organizationsQuery = queryOptions({
  queryKey: ['organizations'],
  queryFn: () => getJson('/api/organizations', z.array(organizationSchema)),
})

const myOrganizationsQuery = queryOptions({
  queryKey: ['organizations', 'mine'],
  queryFn: () => getJson('/api/organizations/mine', z.array(organizationSchema)),
})

function membersQuery(id: string) {
  return queryOptions({
    queryKey: ['organizations', id, 'members'],
    queryFn: () =>
      getJson(`/api/organizations/${encodeURIComponent(id)}/members`, z.array(memberSchema)),
  })
}

export function useOrganizations() {
  return useQuery(organizationsQuery)
}

export function useMyOrganizations() {
  return useQuery(myOrganizationsQuery)
}

export function useMembers(id: MaybeRefOrGetter<string>) {
  return useQuery(() => membersQuery(toValue(id)))
}

function useOrganizationMutation<T, R>(mutationFn: (input: T) => Promise<R>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['organizations'] }),
  })
}

export function useCreateOrganization() {
  return useOrganizationMutation((name: string) =>
    sendJson('POST', '/api/organizations', { name }, organizationSchema),
  )
}

export function useRenameOrganization() {
  return useOrganizationMutation(({ id, name }: Organization) =>
    sendJson('PUT', `/api/organizations/${encodeURIComponent(id)}`, { name }, organizationSchema),
  )
}

export function useDeleteOrganization() {
  return useOrganizationMutation((id: string) =>
    remove(`/api/organizations/${encodeURIComponent(id)}`),
  )
}

export function useAddMember(id: MaybeRefOrGetter<string>) {
  return useOrganizationMutation((email: string) =>
    sendJson(
      'POST',
      `/api/organizations/${encodeURIComponent(toValue(id))}/members`,
      { email },
      memberSchema,
    ),
  )
}

export function useRemoveMember(id: MaybeRefOrGetter<string>) {
  return useOrganizationMutation((userId: string) =>
    remove(
      `/api/organizations/${encodeURIComponent(toValue(id))}/members/${encodeURIComponent(userId)}`,
    ),
  )
}
