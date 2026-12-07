import {
  keepPreviousData,
  queryOptions,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { signUpPolicyQuery } from '@/features/platform/auth'
import { getJson, sendForJson, sendJson } from '@/shared/api/http'

const roleSchema = z.enum(['CUSTOMER', 'AGENT', 'ADMIN'])
const accountStatuses = ['INVITED', 'ACTIVE', 'DEACTIVATED'] as const

const accountSchema = z.object({
  id: z.uuid(),
  email: z.string(),
  displayName: z.string(),
  role: roleSchema,
  status: z.enum(accountStatuses),
})
export type Account = z.infer<typeof accountSchema>
type Role = Account['role']

const invitationSchema = z.object({ user: accountSchema, link: z.string() })
export type Invitation = z.infer<typeof invitationSchema>

export interface AccountSearch {
  text: string
  role: Role | ''
}

function accountsQuery(search: AccountSearch) {
  return queryOptions({
    queryKey: ['users', search],
    queryFn: () =>
      getJson('/api/users', z.array(accountSchema), {
        query: { q: search.text, role: search.role === '' ? undefined : search.role },
      }),
    placeholderData: keepPreviousData,
  })
}

export function useAccounts(search: MaybeRefOrGetter<AccountSearch>) {
  return useQuery(() => accountsQuery(toValue(search)))
}

function useAccountMutation<T, R>(mutationFn: (input: T) => Promise<R>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['users'] }),
  })
}

export function useSetSignUp() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (open: boolean) =>
      sendJson('PUT', '/api/settings/sign-up', { open }, z.object({ open: z.boolean() })),
    onSuccess: (policy) => {
      queryClient.setQueryData(signUpPolicyQuery.queryKey, policy)
    },
  })
}

export interface NewAccount {
  email: string
  displayName: string
  role: Role
}

export function useInvite() {
  return useAccountMutation((account: NewAccount) =>
    sendJson('POST', '/api/users', account, invitationSchema),
  )
}

export function useResendInvitation() {
  return useAccountMutation((id: string) =>
    sendForJson('POST', '/api/users/{id}/invitation', invitationSchema, { path: { id } }),
  )
}

export interface AccountChange {
  id: string
  displayName: string
  role: Role
  active: boolean
}

export function useUpdateAccount() {
  return useAccountMutation(({ id, ...change }: AccountChange) =>
    sendJson('PUT', '/api/users/{id}', change, accountSchema, { path: { id } }),
  )
}
