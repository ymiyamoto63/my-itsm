import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const organizationSchema = z.object({ id: z.uuid(), name: z.string() })
type Organization = z.infer<typeof organizationSchema>

const companySchema = z.object({
  id: z.uuid(),
  name: z.string(),
  organizations: z.array(organizationSchema),
})
export type CustomerCompany = z.infer<typeof companySchema>

const companiesQuery = queryOptions({
  queryKey: ['organizations', 'companies'],
  queryFn: () => getJson('/api/customer-companies', z.array(companySchema)),
})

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

export function useCustomerCompanies() {
  return useQuery(companiesQuery)
}

export function useMyOrganizations() {
  return useQuery(myOrganizationsQuery)
}

const myCompaniesQuery = queryOptions({
  queryKey: ['organizations', 'companies', 'mine'],
  queryFn: () => getJson('/api/customer-companies/mine', z.array(organizationSchema)),
})

export function useMyCompanies() {
  return useQuery(myCompaniesQuery)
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
  return useOrganizationMutation(({ name, companyId }: { name: string; companyId?: string }) =>
    sendJson('POST', '/api/organizations', { name, companyId }, organizationSchema),
  )
}

export function useMoveOrganization() {
  return useOrganizationMutation(({ id, companyId }: { id: string; companyId: string }) =>
    sendJson(
      'PUT',
      `/api/organizations/${encodeURIComponent(id)}/company`,
      { companyId },
      organizationSchema,
    ),
  )
}

export function useCreateCompany() {
  return useOrganizationMutation((name: string) =>
    sendJson('POST', '/api/customer-companies', { name }, companySchema),
  )
}

export function useRenameCompany() {
  return useOrganizationMutation(({ id, name }: { id: string; name: string }) =>
    sendJson('PUT', `/api/customer-companies/${encodeURIComponent(id)}`, { name }, companySchema),
  )
}

export function useDeleteCompany() {
  return useOrganizationMutation((id: string) =>
    remove(`/api/customer-companies/${encodeURIComponent(id)}`),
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
