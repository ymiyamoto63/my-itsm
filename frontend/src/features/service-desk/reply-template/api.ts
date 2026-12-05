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

function itServiceTemplatesQuery(itServiceKey: string) {
  return queryOptions({
    queryKey: ['reply-templates', itServiceKey],
    queryFn: () =>
      getJson(`/api/services/${encodeURIComponent(itServiceKey)}/reply-templates`, templatesSchema),
    enabled: itServiceKey !== '',
  })
}

export function useItServiceTemplates(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => itServiceTemplatesQuery(toValue(itServiceKey)))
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

export function useCreateTemplate(itServiceKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((body: TemplateBody) =>
    sendJson(
      'POST',
      `/api/services/${encodeURIComponent(toValue(itServiceKey))}/reply-templates`,
      body,
      templateSchema,
    ),
  )
}

function templatePath(itServiceKey: MaybeRefOrGetter<string>, id: string) {
  return `/api/services/${encodeURIComponent(toValue(itServiceKey))}/reply-templates/${id}`
}

export function useChangeTemplate(itServiceKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation(({ id, ...body }: TemplateBody & { id: string }) =>
    sendJson('PUT', templatePath(itServiceKey, id), body, templateSchema),
  )
}

export function useDeleteTemplate(itServiceKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((id: string) => remove(templatePath(itServiceKey, id)))
}
