import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const changeTypes = ['STANDARD', 'NORMAL', 'EMERGENCY'] as const
export type ChangeType = (typeof changeTypes)[number]

const recordSchema = z.object({
  type: z.enum(changeTypes),
  rollbackPlan: z.string(),
})

export type ChangeRecord = z.infer<typeof recordSchema>

export const ROLLBACK_PLAN_LIMIT = 10_000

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
    mutationFn: (record: ChangeRecord) =>
      sendJson('PUT', recordPath(toValue(key)), record, recordSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
    },
  })
}
