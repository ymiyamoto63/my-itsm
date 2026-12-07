import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { remove, sendJson } from '@/shared/api/http'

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
