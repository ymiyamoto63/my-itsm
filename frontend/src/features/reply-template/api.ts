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

function projectTemplatesQuery(projectKey: string) {
  return queryOptions({
    queryKey: ['reply-templates', projectKey],
    queryFn: () =>
      getJson(`/api/projects/${encodeURIComponent(projectKey)}/reply-templates`, templatesSchema),
    enabled: projectKey !== '',
  })
}

export function useProjectTemplates(projectKey: MaybeRefOrGetter<string>) {
  return useQuery(() => projectTemplatesQuery(toValue(projectKey)))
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

export function useCreateTemplate(projectKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((body: TemplateBody) =>
    sendJson(
      'POST',
      `/api/projects/${encodeURIComponent(toValue(projectKey))}/reply-templates`,
      body,
      templateSchema,
    ),
  )
}

export function useChangeTemplate() {
  return useTemplateMutation(({ id, ...body }: TemplateBody & { id: string }) =>
    sendJson('PUT', `/api/reply-templates/${id}`, body, templateSchema),
  )
}

export function useDeleteTemplate() {
  return useTemplateMutation((id: string) => remove(`/api/reply-templates/${id}`))
}
