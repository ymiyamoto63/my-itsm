import {
  queryOptions,
  useMutation,
  useQueries,
  useQuery,
  useQueryClient,
} from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { useItServices } from '@/features/platform/it-service'
import { priorities } from '@/features/service-desk/request'
import { getJson, remove, sendForJson, sendJson } from '@/shared/api/http'

export const alertStatuses = ['OPEN', 'ACKNOWLEDGED', 'CLOSED'] as const
export type AlertStatus = (typeof alertStatuses)[number]

export const maxIntegrations = 10

export const escalationTargets = ['NEXT_ON_CALL', 'ADMINS', 'USER'] as const
type EscalationTarget = (typeof escalationTargets)[number]
export const maxEscalationSteps = 5
export const maxEscalationMinutes = 1440

const personSchema = z.object({ id: z.uuid(), displayName: z.string() })

const alertSchema = z.object({
  id: z.uuid(),
  itService: z.string(),
  key: z.string().nullable(),
  summary: z.string(),
  details: z.string(),
  priority: z.enum(priorities),
  status: z.enum(alertStatuses),
  occurrences: z.number(),
  createdAt: z.string(),
  lastOccurredAt: z.string(),
  responder: personSchema.nullable(),
  acknowledgedBy: personSchema.nullable(),
  acknowledgedAt: z.string().nullable(),
  closedBy: personSchema.nullable(),
  closedAt: z.string().nullable(),
  request: z.string().nullable(),
  escalations: z.number(),
})

const integrationSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  createdAt: z.string(),
  lastReceivedAt: z.string().nullable(),
})
export type Integration = z.infer<typeof integrationSchema>

const createdSchema = z.object({ integration: integrationSchema, url: z.string() })

function alertsQuery(key: string, status: AlertStatus) {
  return queryOptions({
    queryKey: ['itServices', key, 'alerts', status],
    queryFn: () =>
      getJson('/api/services/{key}/alerts', z.array(alertSchema), {
        path: { key },
        query: { status },
      }),
    enabled: key !== '',
    refetchInterval: 30 * 1000,
  })
}

function alertQuery(id: string) {
  return queryOptions({
    queryKey: ['alerts', id],
    queryFn: () => getJson('/api/alerts/{id}', alertSchema, { path: { id } }),
    refetchInterval: 30 * 1000,
  })
}

export function useAlerts(key: MaybeRefOrGetter<string>, status: MaybeRefOrGetter<AlertStatus>) {
  return useQuery(() => alertsQuery(toValue(key), toValue(status)))
}

export function useOpenAlertCounts(keys: MaybeRefOrGetter<readonly string[]>) {
  return useQueries({
    queries: computed(() => toValue(keys).map((key) => alertsQuery(key, 'OPEN'))),
    combine: (results) => {
      const counts = new Map(
        toValue(keys).map((key, index) => [key, results[index]?.data?.length ?? 0] as const),
      )
      return (key: string) => counts.get(key) ?? 0
    },
  })
}

export function useOpenAlertTotal(enabled: MaybeRefOrGetter<boolean> = true) {
  const itServices = useItServices(enabled)
  const keys = computed(() =>
    toValue(enabled) ? (itServices.data.value ?? []).map((itService) => itService.key) : [],
  )
  const counts = useOpenAlertCounts(keys)
  return computed(() => keys.value.reduce((total, key) => total + counts.value(key), 0))
}

export function useAlert(id: MaybeRefOrGetter<string>) {
  return useQuery(() => alertQuery(toValue(id)))
}

export type AlertAction =
  { kind: 'acknowledge' } | { kind: 'close' } | { kind: 'request'; requestTypeId: string }

export function useAlertAction(id: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (action: AlertAction) =>
      action.kind === 'request'
        ? sendJson(
            'POST',
            '/api/alerts/{id}/request',
            { requestTypeId: action.requestTypeId },
            alertSchema,
            { path: { id: toValue(id) } },
          )
        : sendForJson('POST', `/api/alerts/{id}/${action.kind}`, alertSchema, {
            path: { id: toValue(id) },
          }),
    onSuccess: async (changed) => {
      queryClient.setQueryData(alertQuery(changed.id).queryKey, changed)
      await queryClient.invalidateQueries({
        queryKey: ['itServices', changed.itService, 'alerts'],
      })
    },
  })
}

function integrationsQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'alert-integrations'],
    queryFn: () =>
      getJson('/api/services/{key}/alert-integrations', z.array(integrationSchema), {
        path: { key },
      }),
  })
}

export function useIntegrations(key: MaybeRefOrGetter<string>) {
  return useQuery(() => integrationsQuery(toValue(key)))
}

export function useCreateIntegration(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { name: string }) =>
      sendJson('POST', '/api/services/{key}/alert-integrations', body, createdSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: () => queryClient.invalidateQueries(integrationsQuery(toValue(key))),
  })
}

export function useDeleteIntegration(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/services/{key}/alert-integrations/{id}', { path: { key: toValue(key), id } }),
    onSuccess: () => queryClient.invalidateQueries(integrationsQuery(toValue(key))),
  })
}

const escalationSchema = z.object({
  steps: z.array(
    z.object({
      afterMinutes: z.number(),
      target: z.enum(escalationTargets),
      user: personSchema.nullable(),
    }),
  ),
})
export type Escalation = z.infer<typeof escalationSchema>

export interface EscalationStepBody {
  afterMinutes: number
  target: EscalationTarget
  userId: string | null
}

function escalationQuery(departmentId: string) {
  return queryOptions({
    queryKey: ['departments', departmentId, 'escalation'],
    queryFn: () =>
      getJson('/api/departments/{id}/escalation', escalationSchema, { path: { id: departmentId } }),
    enabled: departmentId !== '',
  })
}

export function useEscalation(departmentId: MaybeRefOrGetter<string>) {
  return useQuery(() => escalationQuery(toValue(departmentId)))
}

export function useSaveEscalation(departmentId: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (steps: EscalationStepBody[]) =>
      sendJson('PUT', '/api/departments/{id}/escalation', { steps }, escalationSchema, {
        path: { id: toValue(departmentId) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(escalationQuery(toValue(departmentId)).queryKey, saved)
    },
  })
}
