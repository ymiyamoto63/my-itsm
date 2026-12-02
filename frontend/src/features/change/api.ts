import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const changeTypes = ['STANDARD', 'NORMAL', 'EMERGENCY'] as const
export type ChangeType = (typeof changeTypes)[number]

export const changeResults = ['SUCCESS', 'PARTIAL', 'FAILED'] as const
export type ChangeResult = (typeof changeResults)[number]

const reviewSchema = z.object({ result: z.enum(changeResults), notes: z.string() })

const recordSchema = z.object({
  type: z.enum(changeTypes),
  rollbackPlan: z.string(),
  review: reviewSchema.nullable(),
})

export type ChangeReview = z.infer<typeof reviewSchema>

export const TEXT_LIMIT = 10_000

const recordPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/change-record`
const recordKey = (key: string) => ['change-records', key]

export function useChangeRecord(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: recordKey(toValue(key)),
    queryFn: () => getJson(recordPath(toValue(key)), recordSchema),
  }))
}

export function useSaveChangeRecord(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (record: { type: ChangeType; rollbackPlan: string }) =>
      sendJson('PUT', recordPath(toValue(key)), record, recordSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
    },
  })
}

export function useSaveChangeReview(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (review: ChangeReview) =>
      sendJson('PUT', `${recordPath(toValue(key))}/review`, review, recordSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
    },
  })
}
