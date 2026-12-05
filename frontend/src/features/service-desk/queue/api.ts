import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { workCategories } from '@/features/platform/it-service'
import {
  priorities,
  requestSchema,
  statusCategories,
  type Priority,
} from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'
import { queueOrders, slaConditions, toSearchParams, type QueueFilter } from './queue-filter'

export const QUEUE_LIMIT = 200

function queueQuery(search: string) {
  return queryOptions({
    queryKey: ['queue', 'list', search],
    queryFn: () => getJson(`/api/queue?${search}`, z.array(requestSchema)),
  })
}

export function useQueue(filter: MaybeRefOrGetter<QueueFilter | null>) {
  return useQuery(() => {
    const current = toValue(filter)
    return {
      ...queueQuery(current === null ? '' : toSearchParams(current)),
      enabled: current !== null,
    }
  })
}

const savedFilterSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  shared: z.boolean(),
  owner: z.object({ id: z.uuid(), displayName: z.string() }),
  mine: z.boolean(),
  filter: z.object({
    itServices: z.array(z.string()),
    requestTypes: z.array(z.string()),
    workCategories: z.array(z.enum(workCategories)),
    statuses: z.array(z.enum(statusCategories)),
    priorities: z.array(z.enum(priorities)),
    assignees: z.object({ me: z.boolean(), unassigned: z.boolean(), users: z.array(z.string()) }),
    teams: z.array(z.string()),
    organizations: z.array(z.string()),
    plans: z.array(z.string()),
    sla: z.enum(slaConditions),
    labels: z.array(z.string()),
    text: z.string(),
    reporter: z.string(),
    createdWithinDays: z.number().int().nullable(),
    notUpdatedForDays: z.number().int().nullable(),
    order: z.enum(queueOrders),
  }),
})
export type SavedFilter = z.infer<typeof savedFilterSchema>
export type SavedFilterInput = Pick<SavedFilter, 'name' | 'shared' | 'filter'>

const savedFiltersQuery = queryOptions({
  queryKey: ['saved-queue-filters'],
  queryFn: () => getJson('/api/queue/filters', z.array(savedFilterSchema)),
})

export function useSavedFilters() {
  return useQuery(savedFiltersQuery)
}

export function useSaveFilter() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string | null; input: SavedFilterInput }) =>
      id === null
        ? sendJson('POST', '/api/queue/filters', input, savedFilterSchema)
        : sendJson('PUT', `/api/queue/filters/${encodeURIComponent(id)}`, input, savedFilterSchema),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: savedFiltersQuery.queryKey }),
  })
}

export function useDeleteFilter() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) => remove(`/api/queue/filters/${encodeURIComponent(id)}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: savedFiltersQuery.queryKey }),
  })
}

export const slaMetrics = ['FIRST_RESPONSE', 'RESOLUTION'] as const
export type SlaMetric = (typeof slaMetrics)[number]

const clockTimingSchema = z.object({
  phase: z.enum(['RUNNING', 'PAUSED', 'STOPPED']),
  goalMinutes: z.number().int(),
  elapsedMinutes: z.number().int(),
})
export type ClockTiming = z.infer<typeof clockTimingSchema>

const slaClockSchema = clockTimingSchema.extend({ metric: z.enum(slaMetrics) })
export type SlaClock = z.infer<typeof slaClockSchema>

const customClockSchema = clockTimingSchema.extend({ metric: z.string() })

const slaSchema = z.array(z.object({ request: z.string(), clocks: z.array(slaClockSchema) }))

const SLA_REFRESH_MS = 60_000

export function useSla(keys: MaybeRefOrGetter<string[]>) {
  return useQuery(() => {
    const requests = toValue(keys)
    return {
      queryKey: ['queue', 'sla', requests],
      queryFn: async () => {
        const measured = await getJson(
          `/api/sla?requests=${requests.map(encodeURIComponent).join(',')}`,
          slaSchema,
        )
        return new Map(measured.map((entry) => [entry.request, entry.clocks]))
      },
      enabled: requests.length > 0,
      refetchInterval: SLA_REFRESH_MS,
    }
  })
}

export function useCustomSla(requestKey: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['queue', 'custom-sla', toValue(requestKey)],
    queryFn: () =>
      getJson(
        `/api/requests/${encodeURIComponent(toValue(requestKey))}/custom-sla`,
        z.array(customClockSchema),
      ),
    refetchInterval: SLA_REFRESH_MS,
  }))
}

const linkKinds = ['RELATES', 'DUPLICATES', 'BLOCKS', 'CAUSED_BY', 'FIXED_BY'] as const
type LinkKind = (typeof linkKinds)[number]

const requestLinkSchema = z.object({
  id: z.uuid(),
  kind: z.enum(linkKinds),
  direction: z.enum(['OUTWARD', 'INWARD']),
  key: z.string(),
  summary: z.string(),
  status: z.object({ id: z.uuid(), name: z.string(), category: z.enum(statusCategories) }),
})
export type RequestLink = z.infer<typeof requestLinkSchema>

const linksPath = (key: string) => `/api/requests/${encodeURIComponent(key)}/links`

export function useRequestLinks(key: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['requests', toValue(key), 'links'],
    queryFn: () => getJson(linksPath(toValue(key)), z.array(requestLinkSchema)),
  }))
}

export interface NewLink {
  from: string
  kind: LinkKind
  to: string
  closeAsDuplicate: boolean
}

export function useLinkRequests() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (link: NewLink) =>
      sendJson(
        'POST',
        linksPath(link.from),
        { kind: link.kind, target: link.to, closeAsDuplicate: link.closeAsDuplicate },
        z.array(requestLinkSchema),
      ),
    onSuccess: (_, link) =>
      Promise.all(
        [link.from, link.to].map((key) =>
          queryClient.invalidateQueries({ queryKey: ['requests', key] }),
        ),
      ),
  })
}

export function useUnlinkRequests(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (link: RequestLink) =>
      remove(`${linksPath(toValue(key))}/${encodeURIComponent(link.id)}`),
    onSuccess: (_, link) =>
      Promise.all(
        [toValue(key), link.key].map((each) =>
          queryClient.invalidateQueries({ queryKey: ['requests', each, 'links'] }),
        ),
      ),
  })
}

export type BulkChange =
  | { type: 'ASSIGN'; assigneeId: string | null }
  | { type: 'PRIORITY'; priority: Priority }
  | { type: 'STATUS'; status: string }
  | { type: 'LABEL'; label: string }

export function useLabelSuggestions(prefix: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['labels', toValue(prefix)],
    queryFn: () =>
      getJson(
        `/api/labels?${new URLSearchParams({ prefix: toValue(prefix) }).toString()}`,
        z.array(z.string()),
      ),
    staleTime: 30_000,
  }))
}

const bulkOutcomeSchema = z.object({ updated: z.array(z.string()), skipped: z.array(z.string()) })

export function useBulkChange() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: { keys: string[]; change: BulkChange }) =>
      sendJson('POST', '/api/queue/bulk', input, bulkOutcomeSchema),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['queue'] }),
        queryClient.invalidateQueries({ queryKey: ['requests'] }),
        queryClient.invalidateQueries({ queryKey: ['labels'] }),
      ]),
  })
}
