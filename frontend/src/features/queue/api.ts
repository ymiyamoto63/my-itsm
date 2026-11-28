import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { requestSchema } from '@/features/request'
import { getJson } from '@/shared/api/http'

export const queueViews = ['MINE', 'UNASSIGNED', 'OPEN', 'DONE'] as const
export type QueueView = (typeof queueViews)[number]

function queueQuery(view: QueueView) {
  return queryOptions({
    queryKey: ['queue', view],
    queryFn: () => getJson(`/api/queue?view=${view}`, z.array(requestSchema)),
  })
}

export function useQueue(view: MaybeRefOrGetter<QueueView>) {
  return useQuery(() => queueQuery(toValue(view)))
}
