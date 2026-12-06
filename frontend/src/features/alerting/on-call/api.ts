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

function onCallQuery(departmentId: string) {
  return queryOptions({
    queryKey: ['departments', departmentId, 'on-call'],
    queryFn: () =>
      getJson('/api/departments/{id}/on-call', scheduleSchema, { path: { id: departmentId } }),
    enabled: departmentId !== '',
    refetchInterval: 60 * 1000,
  })
}

export function useOnCall(departmentId: MaybeRefOrGetter<string>) {
  return useQuery(() => onCallQuery(toValue(departmentId)))
}

export function useSaveOnCall(departmentId: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: RotationBody) =>
      sendJson('PUT', '/api/departments/{id}/on-call', body, scheduleSchema, {
        path: { id: toValue(departmentId) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(onCallQuery(toValue(departmentId)).queryKey, saved)
    },
  })
}

export function useDeleteOnCall(departmentId: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () =>
      remove('/api/departments/{id}/on-call', { path: { id: toValue(departmentId) } }),
    onSuccess: () => queryClient.invalidateQueries(onCallQuery(toValue(departmentId))),
  })
}
