import { keepPreviousData, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { getJson } from '@/shared/api/http'

const supportDeskSchema = z.object({ key: z.string(), name: z.string() })
const resultsSchema = z.object({
  requestTypes: z.array(
    z.object({
      supportDesk: supportDeskSchema,
      id: z.uuid(),
      name: z.string(),
      description: z.string(),
      group: z.string(),
    }),
  ),
  articles: z.array(
    z.object({ supportDesk: supportDeskSchema, id: z.uuid(), title: z.string(), body: z.string() }),
  ),
})

export const SEARCH_LIMIT = 200

export function useHelpCenterSearch(query: MaybeRefOrGetter<string>) {
  return useQuery(() => {
    const q = toValue(query).trim()
    return {
      queryKey: ['help-center', 'search', q],
      queryFn: () =>
        getJson(`/api/help-center/search?${new URLSearchParams({ q }).toString()}`, resultsSchema),
      enabled: q !== '',
      placeholderData: keepPreviousData,
    }
  })
}
