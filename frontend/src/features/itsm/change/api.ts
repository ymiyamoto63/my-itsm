import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'
import { changeRisks, statusCategories } from '@/features/service-desk/request'

const changeTypes = ['STANDARD', 'NORMAL', 'EMERGENCY'] as const
export type ChangeType = (typeof changeTypes)[number]

export const changeResults = ['SUCCESS', 'PARTIAL', 'FAILED'] as const
export type ChangeResult = (typeof changeResults)[number]

const reviewSchema = z.object({ result: z.enum(changeResults), notes: z.string() })

const planSchema = z.object({
  risk: z.enum(changeRisks),
  start: z.iso.datetime(),
  end: z.iso.datetime(),
})

export type ChangePlan = z.infer<typeof planSchema>

const recordSchema = z.object({
  type: z.enum(changeTypes),
  plan: planSchema.nullable(),
  rollbackPlan: z.string(),
  review: reviewSchema.nullable(),
})

export type ChangeReview = z.infer<typeof reviewSchema>

export const TEXT_LIMIT = 10_000

const recordKey = (key: string) => ['change-records', key]

export function useChangeRecord(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: recordKey(toValue(key)),
    queryFn: () =>
      getJson('/api/requests/{key}/change-record', recordSchema, { path: { key: toValue(key) } }),
  }))
}

export function useSaveChangeRecord(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (record: { type: ChangeType; plan: ChangePlan | null; rollbackPlan: string }) =>
      sendJson('PUT', '/api/requests/{key}/change-record', record, recordSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: scheduleKey }),
        queryClient.invalidateQueries({ queryKey: ['requests', toValue(key), 'activity'] }),
      ])
    },
  })
}

export function useSaveChangeReview(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (review: ChangeReview) =>
      sendJson('PUT', '/api/requests/{key}/change-record/review', review, recordSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(recordKey(toValue(key)), saved)
    },
  })
}

const scheduledChangeSchema = z.object({
  key: z.string(),
  summary: z.string(),
  status: z.object({ name: z.string(), category: z.enum(statusCategories) }),
  plan: planSchema,
  overlaps: z.array(z.string()),
})

export type ScheduledChange = z.infer<typeof scheduledChangeSchema>

const scheduleKey = ['changes']

export function useChangeSchedule(window: MaybeRefOrGetter<{ from: string; to: string } | null>) {
  return useQuery(() => {
    const current = toValue(window)
    return {
      queryKey: [...scheduleKey, current?.from ?? '', current?.to ?? ''],
      queryFn: () =>
        getJson('/api/changes', z.array(scheduledChangeSchema), {
          query: { from: current?.from ?? '', to: current?.to ?? '' },
        }),
      enabled: current !== null,
    }
  })
}

const freezeSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  start: z.string(),
  end: z.string(),
})

export type ChangeFreeze = z.infer<typeof freezeSchema>

export const FREEZE_NAME_LIMIT = 100

const freezesKey = ['change-freezes']

export function useChangeFreezes(window: MaybeRefOrGetter<{ from: string; to: string } | null>) {
  return useQuery(() => {
    const current = toValue(window)
    return {
      queryKey: [...freezesKey, current?.from ?? '', current?.to ?? ''],
      queryFn: () =>
        getJson('/api/change-freezes', z.array(freezeSchema), {
          query: { from: current?.from ?? '', to: current?.to ?? '' },
        }),
      enabled: current !== null,
    }
  })
}

export function freezesOverlapping(
  freezes: readonly ChangeFreeze[],
  from: string,
  to: string,
): ChangeFreeze[] {
  const start = Date.parse(from)
  const end = Date.parse(to)
  return freezes.filter(
    (freeze) => Date.parse(freeze.start) < end && start < Date.parse(freeze.end),
  )
}

export function useAddChangeFreeze() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (freeze: { name: string; start: string; end: string }) =>
      sendJson('POST', '/api/change-freezes', freeze, freezeSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: freezesKey }),
  })
}

export function useRemoveChangeFreeze() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => remove('/api/change-freezes/{id}', { path: { id } }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: freezesKey }),
  })
}
