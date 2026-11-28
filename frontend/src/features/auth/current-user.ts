import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getOptionalJson, post, postForm } from '@/shared/api/http'

const currentUserSchema = z.object({
  id: z.uuid(),
  email: z.string(),
  displayName: z.string(),
  role: z.enum(['CUSTOMER', 'AGENT', 'ADMIN']),
})

export type CurrentUser = z.infer<typeof currentUserSchema>
export type Role = CurrentUser['role']

export const staffRoles: Role[] = ['AGENT', 'ADMIN']

export function isStaff(role: Role): boolean {
  return staffRoles.includes(role)
}

function fetchCurrentUser(): Promise<CurrentUser | null> {
  return getOptionalJson('/api/auth/me', currentUserSchema)
}

export const currentUserQuery = queryOptions({
  queryKey: ['current-user'],
  queryFn: fetchCurrentUser,
  staleTime: Infinity,
})

export function useCurrentUser() {
  return useQuery(currentUserQuery)
}

export interface Credentials {
  email: string
  password: string
}

export function useSignIn() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (credentials: Credentials) => {
      await postForm('/api/auth/login', { ...credentials })
      return fetchCurrentUser()
    },
    onSuccess: (user) => {
      queryClient.setQueryData(currentUserQuery.queryKey, user)
    },
  })
}

export function useSignOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => post('/api/auth/logout'),
    onSuccess: () => {
      queryClient.clear()
      queryClient.setQueryData(currentUserQuery.queryKey, null)
    },
  })
}
