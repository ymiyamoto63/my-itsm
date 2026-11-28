import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson, remove, sendJson } from '@/shared/api/http'

const articleSchema = z.object({
  id: z.uuid(),
  title: z.string(),
  body: z.string(),
  published: z.boolean(),
  updatedAt: z.iso.datetime(),
})

export type Article = z.infer<typeof articleSchema>

export interface ArticleInput {
  title: string
  body: string
  published: boolean
}

function articlesPath(projectKey: string) {
  return `/api/projects/${encodeURIComponent(projectKey)}/articles`
}

function articlesQuery(projectKey: string) {
  return queryOptions({
    queryKey: ['projects', projectKey, 'articles'],
    queryFn: () => getJson(articlesPath(projectKey), z.array(articleSchema)),
  })
}

function articleQuery(projectKey: string, id: string) {
  return queryOptions({
    queryKey: ['projects', projectKey, 'articles', id],
    queryFn: () => getJson(`${articlesPath(projectKey)}/${encodeURIComponent(id)}`, articleSchema),
  })
}

export function useArticles(projectKey: MaybeRefOrGetter<string>) {
  return useQuery(() => articlesQuery(toValue(projectKey)))
}

export function useArticle(projectKey: MaybeRefOrGetter<string>, id: MaybeRefOrGetter<string>) {
  return useQuery(() => articleQuery(toValue(projectKey), toValue(id)))
}

export function useSaveArticle(projectKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string | null; input: ArticleInput }) => {
      const base = articlesPath(toValue(projectKey))
      return id === null
        ? sendJson('POST', base, input, articleSchema)
        : sendJson('PUT', `${base}/${encodeURIComponent(id)}`, input, articleSchema)
    },
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: articlesQuery(toValue(projectKey)).queryKey }),
  })
}

export function useDeleteArticle(projectKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove(`${articlesPath(toValue(projectKey))}/${encodeURIComponent(id)}`),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: articlesQuery(toValue(projectKey)).queryKey }),
  })
}
