import {
  keepPreviousData,
  queryOptions,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, putBlob, putJson, remove, sendJson } from '@/shared/api/http'

const articleSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  body: z.string(),
  published: z.boolean(),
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
      getJson(
        `${articlesPath(itServiceKey)}?${new URLSearchParams({ q: query }).toString()}`,
        z.array(articleSchema),
      ),
    placeholderData: keepPreviousData,
  })
}

function articleQuery(itServiceKey: string, id: string) {
  return queryOptions({
    queryKey: [...articlesKey(itServiceKey), id],
    queryFn: () =>
      getJson(`${articlesPath(itServiceKey)}/${encodeURIComponent(id)}`, articleSchema),
  })
}

export function useArticles(
  itServiceKey: MaybeRefOrGetter<string>,
  query: MaybeRefOrGetter<string> = '',
) {
  return useQuery(() => articlesQuery(toValue(itServiceKey), toValue(query).trim()))
}

export function useArticle(itServiceKey: MaybeRefOrGetter<string>, id: MaybeRefOrGetter<string>) {
  return useQuery(() => articleQuery(toValue(itServiceKey), toValue(id)))
}

function suggestionsQuery(itServiceKey: string, text: string) {
  return queryOptions({
    queryKey: [...articlesKey(itServiceKey), 'suggestions', { text }],
    queryFn: () =>
      getJson(
        `${articlesPath(itServiceKey)}/suggestions?${new URLSearchParams({ text }).toString()}`,
        z.array(articleSchema),
      ),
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
      putJson(`${articlesPath(toValue(itServiceKey))}/${encodeURIComponent(id)}/feedback`, {
        helpful,
      }),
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
      const base = articlesPath(key)
      const saved = await (id === null
        ? sendJson('POST', base, input, articleSchema)
        : sendJson('PUT', `${base}/${encodeURIComponent(id)}`, input, articleSchema))
      if (thumbnail.kind === 'replace') await putBlob(thumbnailPath(key, saved.id), thumbnail.file)
      if (thumbnail.kind === 'remove') await remove(thumbnailPath(key, saved.id))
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
      remove(`${articlesPath(toValue(itServiceKey))}/${encodeURIComponent(id)}`),
    onSuccess: (_, id) => {
      queryClient.removeQueries({ queryKey: articleQuery(toValue(itServiceKey), id).queryKey })
      return queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) })
    },
  })
}

const capturedSchema = z.object({ id: z.uuid(), title: z.string(), published: z.boolean() })

export const MAX_CAPTURED = 10

function capturedPath(requestKey: string) {
  return `/api/requests/${encodeURIComponent(requestKey)}/articles`
}

export function useCapturedArticles(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['requests', toValue(requestKey), 'articles'],
    queryFn: () => getJson(capturedPath(toValue(requestKey)), z.array(capturedSchema)),
  }))
}

export function useCaptureArticle(
  requestKey: MaybeRefOrGetter<string>,
  itServiceKey: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => sendJson('POST', capturedPath(toValue(requestKey)), {}, capturedSchema),
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['requests', toValue(requestKey), 'articles'] }),
        queryClient.invalidateQueries({ queryKey: articlesKey(toValue(itServiceKey)) }),
      ]),
  })
}
