import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, sendJson } from '@/shared/api/http'

const recordSchema = z.object({
  rootCause: z.string(),
  workaround: z.string(),
  knownError: z.boolean(),
})

export type ProblemRecord = z.infer<typeof recordSchema>

export const PROBLEM_RECORD_LIMIT = 10_000

const recordPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/problem-record`
const recordKey = (key: string) => ['problem-records', key]

export function useProblemRecord(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: recordKey(toValue(key)),
    queryFn: () => getJson(recordPath(toValue(key)), recordSchema),
  }))
}

export function useSaveProblemRecord(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (record: ProblemRecord) =>
      sendJson('PUT', recordPath(toValue(key)), record, recordSchema),
    onSuccess: (saved) => queryClient.setQueryData(recordKey(toValue(key)), saved),
  })
}
