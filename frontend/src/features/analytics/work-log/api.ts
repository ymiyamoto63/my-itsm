import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const personSchema = z.object({ id: z.uuid(), displayName: z.string() })
const logSchema = z.object({
  id: z.uuid(),
  author: personSchema,
  minutes: z.number(),
  workedOn: z.iso.date(),
  note: z.string(),
  changeable: z.boolean(),
})
const requestLogsSchema = z.object({ totalMinutes: z.number(), entries: z.array(logSchema) })
const reportSchema = z.object({
  totalMinutes: z.number(),
  people: z.array(z.object({ person: personSchema, minutes: z.number(), entries: z.number() })),
  requests: z.array(z.object({ key: z.string(), summary: z.string(), minutes: z.number() })),
})

export interface WorkLogBody {
  minutes: number
  workedOn: string
  note: string
}

export const NOTE_LIMIT = 1_000
export const REPORTED_REQUESTS = 100

export function useRequestWorkLogs(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['work-logs', toValue(requestKey)],
    queryFn: () =>
      getJson(
        `/api/requests/${encodeURIComponent(toValue(requestKey))}/work-logs`,
        requestLogsSchema,
      ),
  }))
}

export interface WorkReportQuery {
  supportDeskKey: string
  from: string
  to: string
}

export function useWorkReport(query: MaybeRefOrGetter<WorkReportQuery | null>) {
  return useQuery(() => {
    const current = toValue(query)
    return {
      queryKey: ['work-logs', 'report', current],
      queryFn: () =>
        getJson(
          `/api/support-desks/${encodeURIComponent(current?.supportDeskKey ?? '')}/work-report?${new URLSearchParams({ from: current?.from ?? '', to: current?.to ?? '' }).toString()}`,
          reportSchema,
        ),
      enabled: current !== null,
    }
  })
}

function useWorkLogMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['work-logs'] }),
  })
}

export function useLogWork(requestKey: MaybeRefOrGetter<string>) {
  return useWorkLogMutation((body: WorkLogBody) =>
    sendJson(
      'POST',
      `/api/requests/${encodeURIComponent(toValue(requestKey))}/work-logs`,
      body,
      logSchema,
    ),
  )
}

export function useChangeWorkLog() {
  return useWorkLogMutation(({ id, ...body }: WorkLogBody & { id: string }) =>
    sendJson('PUT', `/api/work-logs/${id}`, body, logSchema),
  )
}

export function useDeleteWorkLog() {
  return useWorkLogMutation((id: string) => remove(`/api/work-logs/${id}`))
}
