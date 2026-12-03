import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import {
  getJson,
  getOptionalJson,
  post,
  postForm,
  postJson,
  sendJson,
  putJson,
} from '@/shared/api/http'

const operatorSchema = z.object({ id: z.uuid(), email: z.string(), displayName: z.string() })

const tenantStatuses = ['ACTIVE', 'SUSPENDED'] as const
export type TenantStatus = (typeof tenantStatuses)[number]

const tenantSchema = z.object({
  id: z.guid(),
  slug: z.string(),
  name: z.string(),
  status: z.enum(tenantStatuses),
  createdAt: z.string(),
  usage: z.object({
    administrators: z.number(),
    agents: z.number(),
    customers: z.number(),
    requests: z.number(),
    recentRequests: z.number(),
  }),
})
export type Tenant = z.infer<typeof tenantSchema>

export const operatorQuery = queryOptions({
  queryKey: ['operator'],
  queryFn: () => getOptionalJson('api/operator/auth/me', operatorSchema),
  staleTime: Infinity,
})

const tenantsQuery = queryOptions({
  queryKey: ['operator', 'tenants'],
  queryFn: () => getJson('api/operator/tenants', z.array(tenantSchema)),
})

export function useOperator() {
  return useQuery(operatorQuery)
}

export function useOperatorSignIn() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (credentials: { email: string; password: string }) => {
      await postForm('api/operator/auth/login', credentials)
      return queryClient.query({ ...operatorQuery, staleTime: 0 })
    },
  })
}

export function useOperatorSignOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => post('api/operator/auth/logout'),
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: tenantsQuery.queryKey })
      queryClient.setQueryData(operatorQuery.queryKey, null)
    },
  })
}

export function useChangeOperatorPassword() {
  return useMutation({
    mutationFn: (body: { currentPassword: string; password: string }) =>
      putJson('api/operator/password', body),
  })
}

export function useTenants() {
  return useQuery(tenantsQuery)
}

export interface Administrator {
  email: string
  displayName: string
}

export function useCreateTenant() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { name: string; slug: string; administrator: Administrator }) =>
      sendJson('POST', 'api/operator/tenants', body, tenantSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tenantsQuery.queryKey }),
  })
}

export function useInviteAdministrator() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tenant, administrator }: { tenant: string; administrator: Administrator }) =>
      sendJson(
        'POST',
        `api/operator/tenants/${encodeURIComponent(tenant)}/administrators`,
        administrator,
        tenantSchema,
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tenantsQuery.queryKey }),
  })
}

export function useChangeTenantStatus() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tenant, status }: { tenant: string; status: TenantStatus }) =>
      sendJson(
        'PUT',
        `api/operator/tenants/${encodeURIComponent(tenant)}/status`,
        { status },
        tenantSchema,
      ),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tenantsQuery.queryKey }),
  })
}

export function useDeleteTenant() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tenant, slug }: { tenant: string; slug: string }) =>
      postJson(`api/operator/tenants/${encodeURIComponent(tenant)}/deletion`, { slug }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tenantsQuery.queryKey }),
  })
}
