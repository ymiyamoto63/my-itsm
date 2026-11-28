import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, HttpError, post, postForm } from '@/shared/api/http'

const currentUserSchema = z.object({
  id: z.uuid(),
  email: z.string(),
  displayName: z.string(),
  role: z.enum(['CUSTOMER', 'AGENT', 'ADMIN']),
})

export type CurrentUser = z.infer<typeof currentUserSchema>
export type Role = CurrentUser['role']

async function fetchCurrentUser(): Promise<CurrentUser | null> {
  try {
    return await getJson('/api/auth/me', currentUserSchema)
  } catch (error) {
    if (error instanceof HttpError && error.status === 401) {
      return null
    }
    throw error
  }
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
