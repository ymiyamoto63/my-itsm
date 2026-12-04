import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { statusCategories } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

const recordSchema = z.object({
  rootCause: z.string(),
  workaround: z.string(),
  knownError: z.boolean(),
  fixChange: z.string().nullable(),
})

const statusSchema = z.object({ name: z.string(), category: z.enum(statusCategories) })

const knownErrorSchema = z.object({
  key: z.string(),
  summary: z.string(),
  status: statusSchema,
  rootCause: z.string(),
  workaround: z.string(),
  fixChange: z.object({ key: z.string(), summary: z.string(), status: statusSchema }).nullable(),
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
    onSuccess: async (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
      await queryClient.invalidateQueries({ queryKey: ['known-errors'] })
    },
  })
}

export function useKnownErrors(search: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['known-errors', toValue(search)],
    queryFn: () =>
      getJson(
        `/api/known-errors?${new URLSearchParams({ q: toValue(search) }).toString()}`,
        z.array(knownErrorSchema),
      ),
  }))
}
