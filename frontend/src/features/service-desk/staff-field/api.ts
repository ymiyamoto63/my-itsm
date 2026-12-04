import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { fieldKinds, type FieldKind } from '@/features/platform/project'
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

function projectPath(projectKey: string) {
  return `/api/projects/${encodeURIComponent(projectKey)}/staff-fields`
}

function requestPath(requestKey: string) {
  return `/api/requests/${encodeURIComponent(requestKey)}/staff-fields`
}

export function useStaffFields(projectKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['staff-fields', 'project', toValue(projectKey)],
    queryFn: () => getJson(projectPath(toValue(projectKey)), z.array(fieldSchema)),
  }))
}

export function useReplaceStaffFields(projectKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (fields: StaffFieldBody[]) =>
      sendJson('PUT', projectPath(toValue(projectKey)), { fields }, z.array(fieldSchema)),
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
