import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { priorities } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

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

function itServicePath(key: string) {
  return `/api/services/${encodeURIComponent(key)}`
}

function alertsQuery(key: string, status: AlertStatus) {
  return queryOptions({
    queryKey: ['itServices', key, 'alerts', status],
    queryFn: () => getJson(`${itServicePath(key)}/alerts?status=${status}`, z.array(alertSchema)),
    enabled: key !== '',
    refetchInterval: 30 * 1000,
  })
}

function alertQuery(id: string) {
  return queryOptions({
    queryKey: ['alerts', id],
    queryFn: () => getJson(`/api/alerts/${encodeURIComponent(id)}`, alertSchema),
    refetchInterval: 30 * 1000,
  })
}

export function useAlerts(key: MaybeRefOrGetter<string>, status: MaybeRefOrGetter<AlertStatus>) {
  return useQuery(() => alertsQuery(toValue(key), toValue(status)))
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
      sendJson(
        'POST',
        `/api/alerts/${encodeURIComponent(toValue(id))}/${action.kind}`,
        action.kind === 'request' ? { requestTypeId: action.requestTypeId } : {},
        alertSchema,
      ),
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
    queryFn: () => getJson(`${itServicePath(key)}/alert-integrations`, z.array(integrationSchema)),
  })
}

export function useIntegrations(key: MaybeRefOrGetter<string>) {
  return useQuery(() => integrationsQuery(toValue(key)))
}

export function useCreateIntegration(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: { name: string }) =>
      sendJson('POST', `${itServicePath(toValue(key))}/alert-integrations`, body, createdSchema),
    onSuccess: () => queryClient.invalidateQueries(integrationsQuery(toValue(key))),
  })
}

export function useDeleteIntegration(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove(`${itServicePath(toValue(key))}/alert-integrations/${encodeURIComponent(id)}`),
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

function escalationPath(departmentId: string) {
  return `/api/departments/${departmentId}/escalation`
}

function escalationQuery(departmentId: string) {
  return queryOptions({
    queryKey: ['departments', departmentId, 'escalation'],
    queryFn: () => getJson(escalationPath(departmentId), escalationSchema),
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
      sendJson('PUT', escalationPath(toValue(departmentId)), { steps }, escalationSchema),
    onSuccess: (saved) => {
      queryClient.setQueryData(escalationQuery(toValue(departmentId)).queryKey, saved)
    },
  })
}
