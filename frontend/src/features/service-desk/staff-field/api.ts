import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { fieldKinds, type FieldKind } from '@/features/platform/it-service'
import { getJson, sendJson } from '@/shared/api/http'

const fieldSchema = z.object({
  id: z.uuid(),
  label: z.string(),
  kind: z.enum(fieldKinds),
  options: z.array(z.string()),
})
const answerSchema = fieldSchema.extend({ value: z.string() })

export type StaffField = z.infer<typeof fieldSchema>
export type StaffAnswer = z.infer<typeof answerSchema>
export interface StaffFieldBody {
  id?: string
  label: string
  kind: FieldKind
  options: string[]
}

export const MAX_FIELDS = 20
export const SHORT_TEXT_LIMIT = 255
export const LONG_TEXT_LIMIT = 10_000

export function useStaffFields(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['staff-fields', 'itService', toValue(itServiceKey)],
    queryFn: () =>
      getJson('/api/services/{key}/staff-fields', z.array(fieldSchema), {
        path: { key: toValue(itServiceKey) },
      }),
  }))
}

export function useReplaceStaffFields(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: StaffFieldBody[]) =>
      sendJson('PUT', '/api/services/{key}/staff-fields', { fields }, z.array(fieldSchema), {
        path: { key: toValue(itServiceKey) },
      }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['staff-fields'] }),
  })
}

export function useStaffAnswers(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['staff-fields', 'request', toValue(requestKey)],
    queryFn: () =>
      getJson('/api/requests/{key}/staff-fields', z.array(answerSchema), {
        path: { key: toValue(requestKey) },
      }),
  }))
}

export function useAnswerStaffField(requestKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, value }: { id: string; value: string }) =>
      sendJson('PUT', '/api/requests/{key}/staff-fields/{id}', { value }, answerSchema, {
        path: { key: toValue(requestKey), id },
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ['staff-fields', 'request', toValue(requestKey)] }),
  })
}
