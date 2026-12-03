import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { ref, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { addRequestHeaders, getJson, remove, sendJson } from '@/shared/api/http'

const placeSchema = z.object({ id: z.uuid(), name: z.string() })
export type Place = z.infer<typeof placeSchema>
export type PlaceKind = 'sites' | 'departments'

const serviceAccountSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  site: placeSchema.nullable(),
  department: placeSchema.nullable(),
  isDefault: z.boolean(),
})
export type ServiceAccount = z.infer<typeof serviceAccountSchema>

const selectionSchema = z.object({
  choices: z.array(serviceAccountSchema),
  selected: z.uuid().nullable(),
})

const memberSchema = z.object({ id: z.uuid(), email: z.string(), displayName: z.string() })

export const newRecordTarget = ref<string | null>(null)

addRequestHeaders((): Record<string, string> =>
  newRecordTarget.value === null ? {} : { 'X-Service-Account': newRecordTarget.value },
)

const selectionQuery = queryOptions({
  queryKey: ['service-accounts', 'mine'],
  queryFn: () => getJson('api/service-accounts/mine', selectionSchema),
})

const serviceAccountsQuery = queryOptions({
  queryKey: ['service-accounts', 'all'],
  queryFn: () => getJson('api/service-accounts', z.array(serviceAccountSchema)),
})

function placesQuery(kind: PlaceKind) {
  return queryOptions({
    queryKey: ['service-accounts', kind],
    queryFn: () => getJson(`api/${kind}`, z.array(placeSchema)),
  })
}

function membersQuery(id: string) {
  return queryOptions({
    queryKey: ['service-accounts', id, 'members'],
    queryFn: () =>
      getJson(`api/service-accounts/${encodeURIComponent(id)}/members`, z.array(memberSchema)),
  })
}

export function useServiceAccountSelection() {
  return useQuery(selectionQuery)
}

export function useChooseServiceAccount() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (serviceAccountId: string | null) =>
      sendJson('PUT', 'api/service-accounts/selection', { serviceAccountId }, selectionSchema),
    onSuccess: () => {
      newRecordTarget.value = null
      return queryClient.invalidateQueries()
    },
  })
}

export function useServiceAccounts() {
  return useQuery(serviceAccountsQuery)
}

export function usePlaces(kind: PlaceKind) {
  return useQuery(placesQuery(kind))
}

export function useMembers(id: MaybeRefOrGetter<string>) {
  return useQuery(() => membersQuery(toValue(id)))
}

function useServiceAccountMutation<T, R>(mutationFn: (input: T) => Promise<R>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['service-accounts'] }),
  })
}

export interface ServiceAccountInput {
  name: string
  siteId: string | null
  departmentId: string | null
}

const accountPath = (id: string) => `api/service-accounts/${encodeURIComponent(id)}`

export function useSaveServiceAccount() {
  return useServiceAccountMutation(
    ({ id, input }: { id: string | null; input: ServiceAccountInput }) =>
      id === null
        ? sendJson('POST', 'api/service-accounts', input, serviceAccountSchema)
        : sendJson('PUT', accountPath(id), input, serviceAccountSchema),
  )
}

export function useDeleteServiceAccount() {
  return useServiceAccountMutation((id: string) => remove(accountPath(id)))
}

export function useAddMember(id: MaybeRefOrGetter<string>) {
  return useServiceAccountMutation((email: string) =>
    sendJson('POST', `${accountPath(toValue(id))}/members`, { email }, memberSchema),
  )
}

export function useRemoveMember(id: MaybeRefOrGetter<string>) {
  return useServiceAccountMutation((userId: string) =>
    remove(`${accountPath(toValue(id))}/members/${encodeURIComponent(userId)}`),
  )
}

export function useSavePlace(kind: PlaceKind) {
  return useServiceAccountMutation(({ id, name }: { id: string | null; name: string }) =>
    id === null
      ? sendJson('POST', `api/${kind}`, { name }, placeSchema)
      : sendJson('PUT', `api/${kind}/${encodeURIComponent(id)}`, { name }, placeSchema),
  )
}

export function useDeletePlace(kind: PlaceKind) {
  return useServiceAccountMutation((id: string) => remove(`api/${kind}/${encodeURIComponent(id)}`))
}
