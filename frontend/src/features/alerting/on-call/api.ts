import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const personSchema = z.object({ id: z.uuid(), displayName: z.string() })

const scheduleSchema = z.object({
  zone: z.string(),
  rotation: z
    .object({
      firstHandoff: z.string(),
      shiftDays: z.number(),
      members: z.array(personSchema),
      overrides: z.array(
        z.object({ user: personSchema, startsAt: z.string(), endsAt: z.string() }),
      ),
    })
    .nullable(),
  timeline: z.array(
    z.object({
      user: personSchema.nullable(),
      startsAt: z.string(),
      endsAt: z.string(),
      override: z.boolean(),
    }),
  ),
})

type OnCallSchedule = z.infer<typeof scheduleSchema>
export type Rotation = NonNullable<OnCallSchedule['rotation']>

export interface RotationBody {
  firstHandoff: string
  shiftDays: number
  memberIds: string[]
  overrides: { userId: string; startsAt: string; endsAt: string }[]
}

function onCallPath(key: string) {
  return `/api/support-desks/${encodeURIComponent(key)}/on-call`
}

function onCallQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'on-call'],
    queryFn: () => getJson(onCallPath(key), scheduleSchema),
    enabled: key !== '',
    refetchInterval: 60 * 1000,
  })
}

export function useOnCall(key: MaybeRefOrGetter<string>) {
  return useQuery(() => onCallQuery(toValue(key)))
}

export function useSaveOnCall(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: RotationBody) =>
      sendJson('PUT', onCallPath(toValue(key)), body, scheduleSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(onCallQuery(toValue(key)).queryKey, saved)
    },
  })
}

export function useDeleteOnCall(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => remove(onCallPath(toValue(key))),
    onSuccess: () => queryClient.invalidateQueries(onCallQuery(toValue(key))),
  })
}
