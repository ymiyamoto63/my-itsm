import { useMutation, useQuery } from '@tanstack/vue-query'
import { computed, type Ref } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const parameterNames = [
  'client_id',
  'redirect_uri',
  'response_type',
  'code_challenge',
  'code_challenge_method',
  'state',
] as const

type ParameterName = (typeof parameterNames)[number]
export type AuthorizationQuery = Partial<Record<ParameterName, string>>

export function authorizationQueryOf(query: Record<string, unknown>): AuthorizationQuery {
  return Object.fromEntries(
    parameterNames.flatMap((name) => {
      const value = query[name]
      return typeof value === 'string' ? [[name, value]] : []
    }),
  )
}

export function isComplete(query: AuthorizationQuery): boolean {
  return parameterNames.every((name) => name === 'state' || query[name] !== undefined)
}

const clientSchema = z.object({ name: z.string(), redirectsTo: z.string() })
const decisionSchema = z.object({ redirectUri: z.string() })

export function useAuthorizingClient(query: Ref<AuthorizationQuery>) {
  return useQuery({
    queryKey: computed(() => ['oauth-client', query.value]),
    queryFn: () => getJson('/api/oauth/authorizations', clientSchema, { query: query.value }),
    enabled: computed(() => isComplete(query.value)),
    retry: false,
  })
}

export function useDecideAuthorization(query: Ref<AuthorizationQuery>) {
  return useMutation({
    mutationFn: (approved: boolean) =>
      sendJson('POST', '/api/oauth/authorizations', { approved }, decisionSchema, {
        query: query.value,
      }),
  })
}
