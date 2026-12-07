import {
  queryOptions,
  useMutation,
  useQueries,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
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
      getJson('/api/services/{key}/reply-templates', templatesSchema, {
        path: { key: itServiceKey },
      }),
    enabled: itServiceKey !== '',
  })
}

export function useTemplateCounts(keys: MaybeRefOrGetter<readonly string[]>) {
  return useQueries({
    queries: computed(() => toValue(keys).map((key) => itServiceTemplatesQuery(key))),
    combine: (results) => {
      const counts = new Map(
        toValue(keys).map((key, index) => [key, results[index]?.data?.length ?? 0] as const),
      )
      return (key: string) => counts.get(key) ?? 0
    },
  })
}

export function useItServiceTemplates(itServiceKey: MaybeRefOrGetter<string>) {
  return useQuery(() => itServiceTemplatesQuery(toValue(itServiceKey)))
}

export function useRequestTemplates(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['reply-templates', 'for', toValue(requestKey)],
    queryFn: () =>
      getJson('/api/requests/{key}/reply-templates', templatesSchema, {
        path: { key: toValue(requestKey) },
      }),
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
    sendJson('POST', '/api/services/{key}/reply-templates', body, templateSchema, {
      path: { key: toValue(itServiceKey) },
    }),
  )
}

export function useChangeTemplate(itServiceKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation(({ id, ...body }: TemplateBody & { id: string }) =>
    sendJson('PUT', '/api/services/{key}/reply-templates/{id}', body, templateSchema, {
      path: { key: toValue(itServiceKey), id },
    }),
  )
}

export function useDeleteTemplate(itServiceKey: MaybeRefOrGetter<string>) {
  return useTemplateMutation((id: string) =>
    remove('/api/services/{key}/reply-templates/{id}', {
      path: { key: toValue(itServiceKey), id },
    }),
  )
}
