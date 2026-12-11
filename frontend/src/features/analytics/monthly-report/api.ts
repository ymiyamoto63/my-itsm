import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const recipientSchema = z.object({ id: z.uuid(), displayName: z.string() })

const scheduleSchema = z.object({
  sendDay: z.number().int(),
  recipients: z.array(recipientSchema),
})

const settingSchema = z.object({
  schedule: scheduleSchema.nullable(),
  candidates: z.array(recipientSchema),
})

export interface ScheduleInput {
  sendDay: number
  recipientIds: string[]
}

function key(companyId: string) {
  return ['monthly-report', companyId]
}

export function useMonthlyReport(companyId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: key(toValue(companyId)),
    queryFn: () =>
      getJson('/api/customer-companies/{id}/monthly-report', settingSchema, {
        path: { id: toValue(companyId) },
      }),
  }))
}

function useMonthlyReportMutation<T>(
  companyId: MaybeRefOrGetter<string>,
  mutationFn: (input: T) => Promise<unknown>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: key(toValue(companyId)) }),
  })
}

export function useSaveMonthlyReport(companyId: MaybeRefOrGetter<string>) {
  return useMonthlyReportMutation(companyId, (schedule: ScheduleInput) =>
    sendJson('PUT', '/api/customer-companies/{id}/monthly-report', schedule, scheduleSchema, {
      path: { id: toValue(companyId) },
    }),
  )
}

export function useStopMonthlyReport(companyId: MaybeRefOrGetter<string>) {
  return useMonthlyReportMutation(companyId, () =>
    remove('/api/customer-companies/{id}/monthly-report', { path: { id: toValue(companyId) } }),
  )
}
