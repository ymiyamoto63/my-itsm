import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const templateSchema = z.object({ id: z.uuid(), name: z.string(), body: z.string() })
const templatesSchema = z.array(templateSchema)

export type ReplyTemplate = z.infer<typeof templateSchema>
export interface TemplateBody {
  name: string
  body: string
}

export const TEMPLATE_NAME_LIMIT = 100
export const TEMPLATE_BODY_LIMIT = 10_000

function supportDeskTemplatesQuery(supportDeskKey: string) {
  return queryOptions({
    queryKey: ['reply-templates', supportDeskKey],
    queryFn: () =>
      getJson(
        `/api/support-desks/${encodeURIComponent(supportDeskKey)}/reply-templates`,
        templatesSchema,
      ),
    enabled: supportDeskKey !== '',
  })
}

export function useSupportDeskTemplates(supportDeskKey: MaybeRefOrGetter<string>) {
  return useQuery(() => supportDeskTemplatesQuery(toValue(supportDeskKey)))
}

export function useRequestTemplates(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['reply-templates', 'for', toValue(requestKey)],
    queryFn: () =>
      getJson(
        `/api/requests/${encodeURIComponent(toValue(requestKey))}/reply-templates`,
        templatesSchema,
      ),
  }))
}

function useTemplateMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['reply-templates'] }),
  })
}

export function useCreateTemplate(supportDeskKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((body: TemplateBody) =>
    sendJson(
      'POST',
      `/api/support-desks/${encodeURIComponent(toValue(supportDeskKey))}/reply-templates`,
      body,
      templateSchema,
    ),
  )
}

function templatePath(supportDeskKey: MaybeRefOrGetter<string>, id: string) {
  return `/api/support-desks/${encodeURIComponent(toValue(supportDeskKey))}/reply-templates/${id}`
}

export function useChangeTemplate(supportDeskKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation(({ id, ...body }: TemplateBody & { id: string }) =>
    sendJson('PUT', templatePath(supportDeskKey, id), body, templateSchema),
  )
}

export function useDeleteTemplate(supportDeskKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((id: string) => remove(templatePath(supportDeskKey, id)))
}
