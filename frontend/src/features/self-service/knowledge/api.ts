import {
  keepPreviousData,
  queryOptions,
  useMutation,
  useQueries,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, putBlob, putJson, remove, sendForJson, sendJson } from '@/shared/api/http'

export const audiences = ['PUBLIC', 'CONTRACTED', 'CUSTOMERS', 'STAFF'] as const
type ArticleAudience = (typeof audiences)[number]

const articleCustomerSchema = z.object({ kind: z.enum(['COMPANY', 'ORGANIZATION']), id: z.uuid() })
export type ArticleCustomer = z.infer<typeof articleCustomerSchema>

const articleSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  body: z.string(),
  published: z.boolean(),
  audience: z.enum(audiences),
  customers: z.array(articleCustomerSchema),
  updatedAt: z.iso.datetime(),
  helpful: z.number().int(),
  unhelpful: z.number().int(),
  thumbnailUpdatedAt: z.iso.datetime().nullable(),
})

export type Article = z.infer<typeof articleSchema>

export interface ArticleInput {
  title: string
  body: string
  published: boolean
  audience: ArticleAudience
  customers: ArticleCustomer[]
}

export type ThumbnailChange =
  { kind: 'keep' } | { kind: 'replace'; file: File } | { kind: 'remove' }

function articlesPath(itServiceKey: string) {
  return `/api/services/${encodeURIComponent(itServiceKey)}/articles`
}

function thumbnailPath(itServiceKey: string, id: string) {
  return `${articlesPath(itServiceKey)}/${encodeURIComponent(id)}/thumbnail`
}

export function thumbnailUrl(itServiceKey: string, article: Article): string | null {
  return article.thumbnailUpdatedAt === null
    ? null
    : `${thumbnailPath(itServiceKey, article.id)}?${new URLSearchParams({ v: article.thumbnailUpdatedAt }).toString()}`
}

function articlesKey(itServiceKey: string) {
  return ['itServices', itServiceKey, 'articles']
}

function articlesQuery(itServiceKey: string, query: string) {
  return queryOptions({
    queryKey: [...articlesKey(itServiceKey), { query }],
    queryFn: () =>
      getJson('/api/services/{key}/articles', z.array(articleSchema), {
        path: { key: itServiceKey },
        query: { q: query },
      }),
    placeholderData: keepPreviousData,
  })
}

function articleQuery(itServiceKey: string, id: string) {
  return queryOptions({
    queryKey: [...articlesKey(itServiceKey), id],
    queryFn: () =>
      getJson('/api/services/{key}/articles/{id}', articleSchema, {
        path: { key: itServiceKey, id },
      }),
  })
}

export function useArticles(
  itServiceKey: MaybeRefOrGetter<string>,
  query: MaybeRefOrGetter<string> = '',
) {
  return useQuery(() => articlesQuery(toValue(itServiceKey), toValue(query).trim()))
}

export function useArticleCounts(keys: MaybeRefOrGetter<readonly string[]>) {
  return useQueries({
    queries: computed(() => toValue(keys).map((key) => articlesQuery(key, ''))),
    combine: (results) => {
      const counts = new Map(
        toValue(keys).map((key, index) => [key, results[index]?.data?.length ?? 0] as const),
      )
      return (key: string) => counts.get(key) ?? 0
    },
  })
}

export function useArticle(itServiceKey: MaybeRefOrGetter<string>, id: MaybeRefOrGetter<string>) {
  return useQuery(() => articleQuery(toValue(itServiceKey), toValue(id)))
}

function suggestionsQuery(itServiceKey: string, text: string) {
  return queryOptions({
    queryKey: [...articlesKey(itServiceKey), 'suggestions', { text }],
    queryFn: () =>
      getJson('/api/services/{key}/articles/suggestions', z.array(articleSchema), {
        path: { key: itServiceKey },
        query: { text },
      }),
    placeholderData: keepPreviousData,
  })
}

export function useArticleSuggestions(
  itServiceKey: MaybeRefOrGetter<string>,
  text: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    ...suggestionsQuery(toValue(itServiceKey), toValue(text).trim()),
    enabled: toValue(text).trim().length >= 2,
  }))
}

export function useRateArticle(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, helpful }: { id: string; helpful: boolean }) =>
      putJson(
        '/api/services/{key}/articles/{id}/feedback',
        {
          helpful,
        },
        { path: { key: toValue(itServiceKey), id } },
      ),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) }),
  })
}

export function useSaveArticle(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({
      id,
      input,
      thumbnail,
    }: {
      id: string | null
      input: ArticleInput
      thumbnail: ThumbnailChange
    }) => {
      const key = toValue(itServiceKey)
      const saved = await (id === null
        ? sendJson('POST', '/api/services/{key}/articles', input, articleSchema, { path: { key } })
        : sendJson('PUT', '/api/services/{key}/articles/{id}', input, articleSchema, {
            path: { key, id },
          }))
      if (thumbnail.kind === 'replace')
        await putBlob('/api/services/{key}/articles/{id}/thumbnail', thumbnail.file, {
          path: { key, id: saved.id },
        })
      if (thumbnail.kind === 'remove')
        await remove('/api/services/{key}/articles/{id}/thumbnail', { path: { key, id: saved.id } })
      return saved
    },
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) }),
  })
}

export function useDeleteArticle(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/services/{key}/articles/{id}', { path: { key: toValue(itServiceKey), id } }),
    onSuccess: (_, id) => {
      queryClient.removeQueries({ queryKey: articleQuery(toValue(itServiceKey), id).queryKey })
      return queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) })
    },
  })
}

const capturedSchema = z.object({ id: z.uuid(), title: z.string(), published: z.boolean() })

export const MAX_CAPTURED = 10

export function useCapturedArticles(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['requests', toValue(requestKey), 'articles'],
    queryFn: () =>
      getJson('/api/requests/{key}/articles', z.array(capturedSchema), {
        path: { key: toValue(requestKey) },
      }),
  }))
}

export function useCaptureArticle(
  requestKey: MaybeRefOrGetter<string>,
  itServiceKey: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () =>
      sendForJson('POST', '/api/requests/{key}/articles', capturedSchema, {
        path: { key: toValue(requestKey) },
      }),
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['requests', toValue(requestKey), 'articles'] }),
        queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) }),
      ]),
  })
}
