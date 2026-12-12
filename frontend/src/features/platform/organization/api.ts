import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'
import type { CustomerImportRow } from './customer-import'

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
      getJson('/api/organizations/{id}/members', z.array(memberSchema), { path: { id } }),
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
    sendJson('PUT', '/api/organizations/{id}/company', { companyId }, organizationSchema, {
      path: { id },
    }),
  )
}

export function useCreateCompany() {
  return useOrganizationMutation((name: string) =>
    sendJson('POST', '/api/customer-companies', { name }, companySchema),
  )
}

export function useRenameCompany() {
  return useOrganizationMutation(({ id, name }: { id: string; name: string }) =>
    sendJson('PUT', '/api/customer-companies/{id}', { name }, companySchema, { path: { id } }),
  )
}

export function useDeleteCompany() {
  return useOrganizationMutation((id: string) =>
    remove('/api/customer-companies/{id}', { path: { id } }),
  )
}

export function useRenameOrganization() {
  return useOrganizationMutation(({ id, name }: Organization) =>
    sendJson('PUT', '/api/organizations/{id}', { name }, organizationSchema, { path: { id } }),
  )
}

export function useDeleteOrganization() {
  return useOrganizationMutation((id: string) =>
    remove('/api/organizations/{id}', { path: { id } }),
  )
}

export function useAddMember(id: MaybeRefOrGetter<string>) {
  return useOrganizationMutation((email: string) =>
    sendJson('POST', '/api/organizations/{id}/members', { email }, memberSchema, {
      path: { id: toValue(id) },
    }),
  )
}

export function useRemoveMember(id: MaybeRefOrGetter<string>) {
  return useOrganizationMutation((userId: string) =>
    remove('/api/organizations/{id}/members/{userId}', { path: { id: toValue(id), userId } }),
  )
}

const customerImportProblems = [
  'COMPANY_MISSING',
  'COMPANY_TOO_LONG',
  'ORGANIZATION_TOO_LONG',
  'ORGANIZATION_IN_OTHER_COMPANY',
  'ORGANIZATION_MISSING',
  'INVALID_EMAIL',
  'NOT_A_CUSTOMER',
  'NAME_MISSING',
  'NAME_TOO_LONG',
] as const

const customerImportResultSchema = z.object({
  rows: z.number(),
  companies: z.number(),
  organizations: z.number(),
  invitations: z.number(),
  memberships: z.number(),
  imported: z.boolean(),
  problems: z.array(z.object({ row: z.number(), problem: z.enum(customerImportProblems) })),
})
export type CustomerImportResult = z.infer<typeof customerImportResultSchema>

export function useCheckCustomerImport() {
  return useMutation({
    mutationFn: (rows: CustomerImportRow[]) =>
      sendJson(
        'POST',
        '/api/customer-companies/import/check',
        { rows },
        customerImportResultSchema,
      ),
  })
}

export function useApplyCustomerImport() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (rows: CustomerImportRow[]) =>
      sendJson('POST', '/api/customer-companies/import', { rows }, customerImportResultSchema),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['organizations'] })
      await queryClient.invalidateQueries({ queryKey: ['users'] })
    },
  })
}

const invitableSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  companyName: z.string().nullable(),
})

export function useInvitableOrganizations() {
  return useQuery({
    queryKey: ['organizations', 'invitable'],
    queryFn: () => getJson('/api/organizations/invitable', z.array(invitableSchema)),
  })
}

export function useInviteCustomer() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      organizationId,
      email,
      displayName,
    }: {
      organizationId: string
      email: string
      displayName: string
    }) =>
      sendJson(
        'POST',
        '/api/organizations/{id}/invitations',
        { email, displayName },
        z.object({ invited: z.boolean() }),
        { path: { id: organizationId } },
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['organizations'] }),
  })
}
