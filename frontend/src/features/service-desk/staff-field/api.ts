import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { fieldKinds, type FieldKind } from '@/features/platform/support-desk'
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

function supportDeskPath(supportDeskKey: string) {
  return `/api/support-desks/${encodeURIComponent(supportDeskKey)}/staff-fields`
}

function requestPath(requestKey: string) {
  return `/api/requests/${encodeURIComponent(requestKey)}/staff-fields`
}

export function useStaffFields(supportDeskKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['staff-fields', 'supportDesk', toValue(supportDeskKey)],
    queryFn: () => getJson(supportDeskPath(toValue(supportDeskKey)), z.array(fieldSchema)),
  }))
}

export function useReplaceStaffFields(supportDeskKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: StaffFieldBody[]) =>
      sendJson('PUT', supportDeskPath(toValue(supportDeskKey)), { fields }, z.array(fieldSchema)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['staff-fields'] }),
  })
}

export function useStaffAnswers(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['staff-fields', 'request', toValue(requestKey)],
    queryFn: () => getJson(requestPath(toValue(requestKey)), z.array(answerSchema)),
  }))
}

export function useAnswerStaffField(requestKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, value }: { id: string; value: string }) =>
      sendJson('PUT', `${requestPath(toValue(requestKey))}/${id}`, { value }, answerSchema),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: ['staff-fields', 'request', toValue(requestKey)] }),
  })
}
