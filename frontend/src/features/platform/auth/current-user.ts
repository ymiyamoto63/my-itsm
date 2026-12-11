import {
  queryOptions,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from '@tanstack/vue-query'
import { z } from 'zod'
import { getOptionalJson, sendJson, signIn, signOut } from '@/shared/api/http'
import { forgetDrafts } from '@/shared/ui/stored-draft'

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

export function homeRouteOf(role: Role): 'my-work' | 'home' {
  return isStaff(role) ? 'my-work' : 'home'
}

function fetchCurrentUser(): Promise<CurrentUser | null> {
  return getOptionalJson('/api/auth/me', currentUserSchema)
}

export const currentUserQuery = queryOptions({
  queryKey: ['current-user'],
  queryFn: fetchCurrentUser,
  staleTime: Infinity,
})

function switchUser(queryClient: QueryClient, user: CurrentUser | null) {
  forgetDrafts()
  queryClient.removeQueries({
    predicate: (query) => query.queryKey[0] !== currentUserQuery.queryKey[0],
  })
  queryClient.setQueryData(currentUserQuery.queryKey, user)
}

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
      await signIn({ ...credentials })
      return fetchCurrentUser()
    },
    onSuccess: (user) => {
      switchUser(queryClient, user)
    },
  })
}

export function useRename() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (displayName: string) =>
      sendJson('PUT', '/api/account', { displayName }, currentUserSchema),
    onSuccess: (user) => {
      queryClient.setQueryData(currentUserQuery.queryKey, user)
    },
  })
}

export function useSignOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: signOut,
    onSuccess: () => {
      switchUser(queryClient, null)
    },
  })
}
