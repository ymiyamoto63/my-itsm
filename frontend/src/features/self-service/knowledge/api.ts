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

function articlesPath(supportDeskKey: string) {
  return `/api/support-desks/${encodeURIComponent(supportDeskKey)}/articles`
}

function thumbnailPath(supportDeskKey: string, id: string) {
  return `${articlesPath(supportDeskKey)}/${encodeURIComponent(id)}/thumbnail`
}

export function thumbnailUrl(supportDeskKey: string, article: Article): string | null {
  return article.thumbnailUpdatedAt === null
    ? null
    : `${thumbnailPath(supportDeskKey, article.id)}?${new URLSearchParams({ v: article.thumbnailUpdatedAt }).toString()}`
}

function articlesKey(supportDeskKey: string) {
  return ['supportDesks', supportDeskKey, 'articles']
}

function articlesQuery(supportDeskKey: string, query: string) {
  return queryOptions({
    queryKey: [...articlesKey(supportDeskKey), { query }],
    queryFn: () =>
      getJson(
        `${articlesPath(supportDeskKey)}?${new URLSearchParams({ q: query }).toString()}`,
        z.array(articleSchema),
      ),
    placeholderData: keepPreviousData,
  })
}

function articleQuery(supportDeskKey: string, id: string) {
  return queryOptions({
    queryKey: [...articlesKey(supportDeskKey), id],
    queryFn: () =>
      getJson(`${articlesPath(supportDeskKey)}/${encodeURIComponent(id)}`, articleSchema),
  })
}

export function useArticles(
  supportDeskKey: MaybeRefOrGetter<string>,
  query: MaybeRefOrGetter<string> = '',
) {
  return useQuery(() => articlesQuery(toValue(supportDeskKey), toValue(query).trim()))
}

export function useArticle(supportDeskKey: MaybeRefOrGetter<string>, id: MaybeRefOrGetter<string>) {
  return useQuery(() => articleQuery(toValue(supportDeskKey), toValue(id)))
}

function suggestionsQuery(supportDeskKey: string, text: string) {
  return queryOptions({
    queryKey: [...articlesKey(supportDeskKey), 'suggestions', { text }],
    queryFn: () =>
      getJson(
        `${articlesPath(supportDeskKey)}/suggestions?${new URLSearchParams({ text }).toString()}`,
        z.array(articleSchema),
      ),
    placeholderData: keepPreviousData,
  })
}

export function useArticleSuggestions(
  supportDeskKey: MaybeRefOrGetter<string>,
  text: MaybeRefOrGetter<string>,
) {
  return useQuery(() => ({
    ...suggestionsQuery(toValue(supportDeskKey), toValue(text).trim()),
    enabled: toValue(text).trim().length >= 2,
  }))
}

export function useRateArticle(supportDeskKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, helpful }: { id: string; helpful: boolean }) =>
      putJson(`${articlesPath(toValue(supportDeskKey))}/${encodeURIComponent(id)}/feedback`, {
        helpful,
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: articlesKey(toValue(supportDeskKey)) }),
  })
}

export function useSaveArticle(supportDeskKey: MaybeRefOrGetter<string>) {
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
      const key = toValue(supportDeskKey)
      const base = articlesPath(key)
      const saved = await (id === null
        ? sendJson('POST', base, input, articleSchema)
        : sendJson('PUT', `${base}/${encodeURIComponent(id)}`, input, articleSchema))
      if (thumbnail.kind === 'replace') await putBlob(thumbnailPath(key, saved.id), thumbnail.file)
      if (thumbnail.kind === 'remove') await remove(thumbnailPath(key, saved.id))
      return saved
    },
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: articlesKey(toValue(supportDeskKey)) }),
  })
}

export function useDeleteArticle(supportDeskKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove(`${articlesPath(toValue(supportDeskKey))}/${encodeURIComponent(id)}`),
    onSuccess: (_, id) => {
      queryClient.removeQueries({ queryKey: articleQuery(toValue(supportDeskKey), id).queryKey })
      return queryClient.invalidateQueries({ queryKey: articlesKey(toValue(supportDeskKey)) })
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
  supportDeskKey: MaybeRefOrGetter<string>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => sendJson('POST', capturedPath(toValue(requestKey)), {}, capturedSchema),
    onSettled: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['requests', toValue(requestKey), 'articles'] }),
        queryClient.invalidateQueries({ queryKey: articlesKey(toValue(supportDeskKey)) }),
      ]),
  })
}
