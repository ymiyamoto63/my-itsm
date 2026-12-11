import { queryOptions, useMutation, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, postJson, putJson } from '@/shared/api/http'

export const passwordMinLength = 10

const setupSchema = z.object({ email: z.string(), displayName: z.string() })

function setupQuery(token: string) {
  return queryOptions({
    queryKey: ['account-setup', token],
    queryFn: () => getJson('/api/account-setup/{token}', setupSchema, { path: { token } }),
    retry: false,
  })
}

export function useAccountSetup(token: MaybeRefOrGetter<string>) {
  return useQuery(() => setupQuery(toValue(token)))
}

export function useSetPassword() {
  return useMutation({
    mutationFn: ({ token, password }: { token: string; password: string }) =>
      postJson('/api/account-setup/{token}', { password }, { path: { token } }),
  })
}

export function useChangePassword() {
  return useMutation({
    mutationFn: (change: { currentPassword: string; password: string; revokeApiTokens: boolean }) =>
      putJson('/api/account/password', change),
  })
}

const signUpPolicySchema = z.object({ open: z.boolean() })

export const signUpPolicyQuery = queryOptions({
  queryKey: ['sign-up'],
  queryFn: () => getJson('/api/sign-up', signUpPolicySchema),
})

export function useSignUpPolicy() {
  return useQuery(signUpPolicyQuery)
}

export function useSignUp() {
  return useMutation({
    mutationFn: (account: { email: string; displayName: string }) =>
      postJson('/api/sign-up', account),
  })
}

export function useRequestReset() {
  return useMutation({
    mutationFn: (email: string) => postJson('/api/password-reset', { email }),
  })
}

export function passwordProblem(password: string, confirmation: string) {
  if (Array.from(password).length < passwordMinLength) return 'tooShort'
  if (new TextEncoder().encode(password).length > 72) return 'tooLong'
  return password === confirmation ? null : 'mismatch'
}
