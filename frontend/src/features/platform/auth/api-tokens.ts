import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const maxApiTokens = 10
export const tokenLifetimes = [30, 90, 180, 365] as const
export const defaultTokenLifetime = 90

const tokenSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  scope: z.enum(['EVERY_API', 'MCP_TOOLS']),
  createdAt: z.string(),
  expiresAt: z.string(),
  lastUsedAt: z.string().nullable(),
})
export type ApiToken = z.infer<typeof tokenSchema>

const issuedSchema = z.object({ token: tokenSchema, secret: z.string() })
const tokensKey = ['api-tokens']

export function useApiTokens() {
  return useQuery({
    queryKey: tokensKey,
    queryFn: () => getJson('/api/account/tokens', z.array(tokenSchema)),
  })
}

export function useIssueApiToken() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (token: { name: string; lifetimeDays: number }) =>
      sendJson('POST', '/api/account/tokens', token, issuedSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tokensKey }),
  })
}

export function useRevokeApiToken() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => remove('/api/account/tokens/{id}', { path: { id } }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: tokensKey }),
  })
}
