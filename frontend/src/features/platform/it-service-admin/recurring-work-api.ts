import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { priorities } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const frequencies = ['DAILY', 'WEEKLY', 'MONTHLY'] as const
export const holidayPolicies = ['KEEP', 'SKIP', 'BEFORE', 'AFTER'] as const
export const weekdays = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
] as const
export const SUMMARY_LIMIT = 255
export const DETAILS_LIMIT = 10000
export const MAX_RECURRING_WORKS = 50
export const MAX_INTERVAL_MONTHS = 12

const recurringWorkSchema = z.object({
  id: z.uuid(),
  requestTypeId: z.uuid(),
  summary: z.string(),
  details: z.string(),
  reporter: z.object({ id: z.uuid(), displayName: z.string() }),
  priority: z.enum(priorities),
  frequency: z.enum(frequencies),
  weekday: z.enum(weekdays).nullable(),
  monthDay: z.number().int().nullable(),
  intervalMonths: z.number().int(),
  time: z.string(),
  startsOn: z.string(),
  endsOn: z.string().nullable(),
  holidayPolicy: z.enum(holidayPolicies),
  enabled: z.boolean(),
  nextRunAt: z.string().nullable(),
})
export type RecurringWork = z.infer<typeof recurringWorkSchema>

export interface RecurringWorkBody {
  requestTypeId: string
  summary: string
  details: string
  reporterId: string
  priority: RecurringWork['priority']
  frequency: RecurringWork['frequency']
  weekday: RecurringWork['weekday']
  monthDay: number | null
  intervalMonths: number
  time: string
  startsOn: string
  endsOn: string | null
  holidayPolicy: RecurringWork['holidayPolicy']
  enabled: boolean
}

function recurringWorksQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'recurringWorks'],
    queryFn: () =>
      getJson('/api/services/{key}/recurring-works', z.array(recurringWorkSchema), {
        path: { key },
      }),
  })
}

export function useRecurringWorks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => recurringWorksQuery(toValue(key)))
}

function useRecurringWorkMutation<T>(
  key: MaybeRefOrGetter<string>,
  mutationFn: (input: T) => Promise<unknown>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries(recurringWorksQuery(toValue(key))),
  })
}

export function useAddRecurringWork(key: MaybeRefOrGetter<string>) {
  return useRecurringWorkMutation(key, (body: RecurringWorkBody) =>
    sendJson('POST', '/api/services/{key}/recurring-works', body, recurringWorkSchema, {
      path: { key: toValue(key) },
    }),
  )
}

export function useChangeRecurringWork(key: MaybeRefOrGetter<string>) {
  return useRecurringWorkMutation(key, ({ id, ...body }: RecurringWorkBody & { id: string }) =>
    sendJson('PUT', '/api/services/{key}/recurring-works/{id}', body, recurringWorkSchema, {
      path: { key: toValue(key), id },
    }),
  )
}

export function useRemoveRecurringWork(key: MaybeRefOrGetter<string>) {
  return useRecurringWorkMutation(key, (id: string) =>
    remove('/api/services/{key}/recurring-works/{id}', { path: { key: toValue(key), id } }),
  )
}
