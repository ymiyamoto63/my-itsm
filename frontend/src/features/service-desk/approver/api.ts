import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const participantSchema = z.object({ id: z.uuid(), displayName: z.string() })
const approvalSchema = z.object({
  approvers: z.array(participantSchema),
  approvedBy: z.array(participantSchema),
  needed: z.number().int(),
})

export function useAddApprover(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (email: string) =>
      sendJson('POST', '/api/requests/{key}/approval/approvers', { email }, approvalSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['requests'] }),
  })
}

export function useRemoveApprover(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (userId: string) =>
      remove('/api/requests/{key}/approval/approvers/{userId}', {
        path: { key: toValue(key), userId },
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['requests'] }),
  })
}

const delegationSchema = z.object({ delegate: participantSchema.nullable() })

const delegationQuery = queryOptions({
  queryKey: ['account', 'approval-delegate'],
  queryFn: () => getJson('/api/account/approval-delegate', delegationSchema),
})

export function useApprovalDelegation() {
  return useQuery(delegationQuery)
}

export function useDelegateApprovals() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (email: string) =>
      sendJson('PUT', '/api/account/approval-delegate', { email }, delegationSchema),
    onSuccess: (delegation) => queryClient.setQueryData(delegationQuery.queryKey, delegation),
  })
}

export function useClearDelegation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => remove('/api/account/approval-delegate'),
    onSuccess: () => queryClient.setQueryData(delegationQuery.queryKey, { delegate: null }),
  })
}
