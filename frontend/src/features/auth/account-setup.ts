import { queryOptions, useMutation, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, postJson } from '@/shared/api/http'

export const passwordMinLength = 10

const setupSchema = z.object({ email: z.string(), displayName: z.string() })

function setupQuery(token: string) {
  return queryOptions({
    queryKey: ['account-setup', token],
    queryFn: () => getJson(`/api/account-setup/${encodeURIComponent(token)}`, setupSchema),
    retry: false,
  })
}

export function useAccountSetup(token: MaybeRefOrGetter<string>) {
  return useQuery(() => setupQuery(toValue(token)))
}

export function useSetPassword() {
  return useMutation({
    mutationFn: ({ token, password }: { token: string; password: string }) =>
      postJson(`/api/account-setup/${encodeURIComponent(token)}`, { password }),
  })
}

export function passwordProblem(password: string, confirmation: string) {
  if (Array.from(password).length < passwordMinLength) return 'tooShort'
  if (new TextEncoder().encode(password).length > 72) return 'tooLong'
  return password === confirmation ? null : 'mismatch'
}
