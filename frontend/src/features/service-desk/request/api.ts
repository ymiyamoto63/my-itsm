import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { computed, toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { fieldKinds, customerScopeKinds, workCategories } from '@/features/platform/it-service'
import {
  getJson,
  getOptionalJson,
  postJson,
  putJson,
  remove,
  sendForJson,
  sendJson,
} from '@/shared/api/http'
import { attachmentSchema } from './attachments'

export const statusCategories = [
  'WAITING_FOR_SUPPORT',
  'IN_PROGRESS',
  'WAITING_FOR_CUSTOMER',
  'WAITING_FOR_VENDOR',
  'RESOLVED',
  'CLOSED',
] as const
export type StatusCategory = (typeof statusCategories)[number]

export function isOpen(category: StatusCategory): boolean {
  return category !== 'RESOLVED' && category !== 'CLOSED'
}

const statusSchema = z.object({
  id: z.uuid(),
  name: z.string(),
  category: z.enum(statusCategories),
})
const statusLabelSchema = z.object({ name: z.string(), category: z.enum(statusCategories) })

const reporterActions = ['REPLY', 'RESOLVE', 'REOPEN'] as const

const approvalDecisions = ['APPROVED', 'DECLINED'] as const
export type ApprovalDecision = (typeof approvalDecisions)[number]

export const priorities = ['HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST'] as const
export type Priority = (typeof priorities)[number]

export const changeRisks = ['LOW', 'MEDIUM', 'HIGH'] as const
export type ChangeRisk = (typeof changeRisks)[number]

const changePlanSchema = z.object({
  risk: z.enum(changeRisks),
  start: z.iso.datetime(),
  end: z.iso.datetime(),
})
type ChangePlan = z.infer<typeof changePlanSchema>

const participantSchema = z.object({ id: z.uuid(), displayName: z.string() })

export const requestSchema = z.object({
  key: z.string(),
  itServiceKey: z.string(),
  requestTypeName: z.string(),
  workCategory: z.enum(workCategories),
  summary: z.string(),
  details: z.string(),
  answers: z.array(
    z.object({ fieldId: z.uuid(), label: z.string(), kind: z.enum(fieldKinds), value: z.string() }),
  ),
  status: statusSchema,
  nextStatuses: z.array(statusSchema),
  reporterActions: z.array(z.enum(reporterActions)),
  priority: z.enum(priorities),
  reporter: participantSchema,
  reporterOrganizations: z.array(z.object({ id: z.uuid(), name: z.string() })),
  assignee: participantSchema.nullable(),
  team: z.object({ id: z.uuid(), name: z.string() }).nullable(),
  sharedWith: z
    .object({ kind: z.enum(customerScopeKinds), id: z.uuid(), name: z.string() })
    .nullable(),
  participants: z.array(participantSchema),
  approval: z
    .object({
      approvers: z.array(participantSchema),
      approvedBy: z.array(participantSchema),
      delegations: z.array(z.object({ approverId: z.uuid(), delegate: participantSchema })),
      needed: z.number().int(),
      awaitsYou: z.boolean(),
    })
    .nullable(),
  changePlan: changePlanSchema.nullable(),
  labels: z.array(z.string()),
  createdAt: z.iso.datetime(),
  updatedAt: z.iso.datetime(),
  origin: z
    .object({
      key: z.string(),
      reporter: z.string().nullable(),
      customer: z.string().nullable(),
      assignee: z.string().nullable(),
    })
    .nullable(),
})
export type ServiceRequest = z.infer<typeof requestSchema>

const changeSchema = z.discriminatedUnion('type', [
  z.object({
    type: z.literal('STATUS_CHANGED'),
    from: statusLabelSchema,
    to: statusLabelSchema,
  }),
  z.object({
    type: z.literal('ASSIGNEE_CHANGED'),
    from: participantSchema.nullable(),
    to: participantSchema.nullable(),
  }),
  z.object({
    type: z.literal('PRIORITY_CHANGED'),
    from: z.enum(priorities),
    to: z.enum(priorities),
  }),
  z.object({
    type: z.literal('LABELS_CHANGED'),
    from: z.array(z.string()),
    to: z.array(z.string()),
  }),
  z.object({
    type: z.literal('COMMENTED'),
    id: z.uuid(),
    body: z.string(),
    internal: z.boolean(),
    attachments: z.array(attachmentSchema),
    mentioned: z.array(participantSchema),
    editedAt: z.iso.datetime().nullable(),
    deleted: z.boolean(),
    review: z
      .object({
        state: z.enum(['PENDING', 'APPROVED', 'DECLINED']),
        reviewer: participantSchema.nullable(),
        declineReason: z.string().nullable(),
      })
      .nullable(),
  }),
  z.object({
    type: z.literal('APPROVAL_DECIDED'),
    decision: z.enum(approvalDecisions),
    onBehalfOf: participantSchema.nullable(),
  }),
  z.object({ type: z.literal('CHANGE_PLANNED'), risk: z.enum(changeRisks) }),
  z.object({
    type: z.literal('TEAM_CHANGED'),
    from: z.string().nullable(),
    to: z.string().nullable(),
  }),
  z.object({
    type: z.literal('MOVED'),
    from: z.string(),
    to: z.string(),
    fromItService: z.string(),
    toItService: z.string(),
  }),
])

const actorSchema = z.discriminatedUnion('type', [
  z.object({ type: z.literal('PERSON'), id: z.string(), displayName: z.string() }),
  z.object({ type: z.literal('RULE'), name: z.string() }),
  z.object({ type: z.literal('MAIL_COPY'), address: z.string() }),
])
export type Actor = z.infer<typeof actorSchema>

const activitySchema = z.object({
  actor: actorSchema,
  at: z.iso.datetime(),
  change: changeSchema,
})
export type Activity = z.infer<typeof activitySchema>

export interface RequestInput {
  requestTypeId: string
  summary: string
  details: string
  answers: Record<string, string>
  sharedWith: string | null
  attachmentIds: string[]
  assetIds: string[]
}

const myRequestsQuery = queryOptions({
  queryKey: ['requests', 'mine'],
  queryFn: () => getJson('/api/requests/mine', z.array(requestSchema)),
})

const approvalsQuery = queryOptions({
  queryKey: ['requests', 'approvals'],
  queryFn: () => getJson('/api/approvals', z.array(requestSchema)),
})

function requestQuery(key: string) {
  return queryOptions({
    queryKey: ['requests', key],
    queryFn: () => getJson('/api/requests/{key}', requestSchema, { path: { key } }),
  })
}

function activityQuery(key: string) {
  return queryOptions({
    queryKey: ['requests', key, 'activity'],
    queryFn: () =>
      getJson('/api/requests/{key}/activity', z.array(activitySchema), { path: { key } }),
  })
}

const scheduledChangeSchema = z.object({
  request: requestSchema,
  overlaps: z.array(z.string()),
})
export type ScheduledChange = z.infer<typeof scheduledChangeSchema>

function changeScheduleQuery(from: string, to: string) {
  return queryOptions({
    queryKey: ['changes', from, to],
    queryFn: () => getJson('/api/changes', z.array(scheduledChangeSchema), { query: { from, to } }),
  })
}

const satisfactionSchema = z.object({
  rating: z.number().int().min(1).max(5),
  comment: z.string(),
  ratedAt: z.iso.datetime(),
})

function satisfactionQuery(key: string) {
  return queryOptions({
    queryKey: ['requests', key, 'satisfaction'],
    queryFn: () =>
      getOptionalJson('/api/requests/{key}/satisfaction', satisfactionSchema, { path: { key } }),
  })
}

const staffQuery = queryOptions({
  queryKey: ['staff'],
  queryFn: () => getJson('/api/staff', z.array(participantSchema)),
  staleTime: 5 * 60 * 1000,
})

export function useMyRequests() {
  return useQuery(myRequestsQuery)
}

export function useApprovals(enabled: MaybeRefOrGetter<boolean> = true) {
  return useQuery({ ...approvalsQuery, enabled })
}

const heldReplySchema = z.object({
  requestKey: z.string(),
  summary: z.string(),
  id: z.uuid(),
  author: z.string().nullable(),
  body: z.string(),
  at: z.iso.datetime(),
})

const replyApprovalsQuery = queryOptions({
  queryKey: ['requests', 'reply-approvals'],
  queryFn: () => getJson('/api/reply-approvals', z.array(heldReplySchema)),
})

export function useReplyApprovals(enabled: MaybeRefOrGetter<boolean> = true) {
  return useQuery({ ...replyApprovalsQuery, enabled })
}

export function useDecideReply(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      id,
      decision,
      reason,
    }: {
      id: string
      decision: ApprovalDecision
      reason: string | null
    }) =>
      postJson(
        '/api/requests/{key}/comments/{id}/approval',
        { decision, reason },
        { path: { key: toValue(key), id } },
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['requests'] }),
  })
}

export function useDecideApproval(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (decision: ApprovalDecision) =>
      sendJson('POST', '/api/requests/{key}/approval', { decision }, requestSchema, {
        path: { key: toValue(key) },
      }),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['requests'] }),
  })
}

export function useRequest(key: MaybeRefOrGetter<string>) {
  return useQuery(() => requestQuery(toValue(key)))
}

function requestAttachmentsQuery(key: string) {
  return queryOptions({
    queryKey: ['requests', key, 'attachments'],
    queryFn: () =>
      getJson('/api/requests/{key}/attachments', z.array(attachmentSchema), { path: { key } }),
  })
}

export function useRequestAttachments(key: MaybeRefOrGetter<string>) {
  return useQuery(() => requestAttachmentsQuery(toValue(key)))
}

export function useActivity(key: MaybeRefOrGetter<string>) {
  return useQuery(() => activityQuery(toValue(key)))
}

interface ScheduleWindow {
  from: string
  to: string
}

export function useChangeSchedule(window: MaybeRefOrGetter<ScheduleWindow | null>) {
  return useQuery(() => {
    const current = toValue(window)
    return {
      ...changeScheduleQuery(current?.from ?? '', current?.to ?? ''),
      enabled: current !== null,
    }
  })
}

export function useSatisfaction(key: MaybeRefOrGetter<string>) {
  return useQuery(() => satisfactionQuery(toValue(key)))
}

interface Rating {
  rating: number
  comment: string
}

export function useRate(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (rating: Rating) =>
      sendJson('PUT', '/api/requests/{key}/satisfaction', rating, satisfactionSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(satisfactionQuery(toValue(key)).queryKey, saved)
    },
  })
}

export function useAddParticipant(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (email: string) =>
      sendJson('POST', '/api/requests/{key}/participants', { email }, z.array(participantSchema), {
        path: { key: toValue(key) },
      }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: requestQuery(toValue(key)).queryKey }),
  })
}

export function useRemoveParticipant(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (userId: string) =>
      remove('/api/requests/{key}/participants/{userId}', { path: { key: toValue(key), userId } }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['requests'] })
    },
  })
}

const mailCopiesQuery = (key: string) =>
  queryOptions({
    queryKey: ['requests', key, 'mail-copies'],
    queryFn: () =>
      getJson('/api/requests/{key}/mail-copies', z.array(z.string()), { path: { key } }),
  })

export function useMailCopies(key: MaybeRefOrGetter<string>) {
  return useQuery(computed(() => mailCopiesQuery(toValue(key))))
}

export function useAddMailCopy(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (email: string) =>
      sendJson('POST', '/api/requests/{key}/mail-copies', { email }, z.array(z.string()), {
        path: { key: toValue(key) },
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(mailCopiesQuery(toValue(key)).queryKey, saved)
    },
  })
}

export function useRemoveMailCopy(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (email: string) =>
      remove('/api/requests/{key}/mail-copies/{email}', { path: { key: toValue(key), email } }),
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: mailCopiesQuery(toValue(key)).queryKey }),
  })
}

export function useStaff() {
  return useQuery(staffQuery)
}

export function useSubmitRequest(itServiceKey: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: RequestInput) =>
      sendJson('POST', '/api/services/{itServiceKey}/requests', input, requestSchema, {
        path: { itServiceKey: toValue(itServiceKey) },
      }),
    onSuccess: (request) => {
      queryClient.setQueryData(requestQuery(request.key).queryKey, request)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: myRequestsQuery.queryKey }),
        queryClient.invalidateQueries({ queryKey: ['queue'] }),
      ])
    },
  })
}

export function useShareRequest(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (sharedWith: string | null) =>
      sendJson('PUT', '/api/requests/{key}/sharing', { sharedWith }, requestSchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: (request) => {
      queryClient.setQueryData(requestQuery(request.key).queryKey, request)
      return queryClient.invalidateQueries({ queryKey: myRequestsQuery.queryKey })
    },
  })
}

export type RequestChange =
  | { kind: 'status'; statusId: string }
  | { kind: 'assignee'; assigneeId: string | null }
  | { kind: 'team'; teamId: string | null }
  | { kind: 'priority'; priority: Priority }
  | { kind: 'changePlan'; plan: ChangePlan }
  | { kind: 'labels'; labels: string[] }

function sendChange(request: ServiceRequest, change: RequestChange) {
  const key = request.key
  switch (change.kind) {
    case 'status':
      return sendJson(
        'POST',
        '/api/requests/{key}/transitions',
        { statusId: change.statusId },
        requestSchema,
        { path: { key } },
      )
    case 'assignee':
      return sendJson(
        'PUT',
        '/api/requests/{key}/assignee',
        { assigneeId: change.assigneeId, seen: { assigneeId: request.assignee?.id ?? null } },
        requestSchema,
        { path: { key } },
      )
    case 'team':
      return sendJson(
        'PUT',
        '/api/requests/{key}/team',
        { teamId: change.teamId, seen: { teamId: request.team?.id ?? null } },
        requestSchema,
        { path: { key } },
      )
    case 'priority':
      return sendJson(
        'PUT',
        '/api/requests/{key}/priority',
        { priority: change.priority, seen: { priority: request.priority } },
        requestSchema,
        { path: { key } },
      )
    case 'changePlan':
      return sendJson('PUT', '/api/requests/{key}/change-plan', change.plan, requestSchema, {
        path: { key },
      })
    case 'labels':
      return sendJson(
        'PUT',
        '/api/requests/{key}/labels',
        { labels: change.labels, seen: { labels: request.labels } },
        requestSchema,
        { path: { key } },
      )
  }
}

function useRefreshAfterChange(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: requestQuery(toValue(key)).queryKey }),
      queryClient.invalidateQueries({ queryKey: myRequestsQuery.queryKey }),
      queryClient.invalidateQueries({ queryKey: ['queue'] }),
    ])
}

export function useChangeRequest(request: MaybeRefOrGetter<ServiceRequest>) {
  const queryClient = useQueryClient()
  const refresh = useRefreshAfterChange(() => toValue(request).key)
  return useMutation({
    mutationFn: (change: RequestChange) => sendChange(toValue(request), change),
    onSettled: (_request, _error, change) => {
      switch (change.kind) {
        case 'changePlan':
          return Promise.all([refresh(), queryClient.invalidateQueries({ queryKey: ['changes'] })])
        case 'labels':
          return Promise.all([refresh(), queryClient.invalidateQueries({ queryKey: ['labels'] })])
        case 'status':
        case 'assignee':
        case 'team':
        case 'priority':
          return refresh()
      }
    },
  })
}

export interface CommentInput {
  body: string
  internal: boolean
  attachmentIds: string[]
  mentionIds: string[]
}

export type CommentAuthor = 'staff' | 'reporter'

function sendComment(key: string, author: CommentAuthor, comment: CommentInput) {
  return author === 'staff'
    ? sendJson('POST', '/api/requests/{key}/comments', comment, activitySchema, { path: { key } })
    : sendJson(
        'POST',
        '/api/requests/{key}/replies',
        { body: comment.body, attachmentIds: comment.attachmentIds },
        activitySchema,
        { path: { key } },
      )
}

export function useComment(key: MaybeRefOrGetter<string>, author: CommentAuthor) {
  const refresh = useRefreshAfterChange(key)
  return useMutation({
    mutationFn: (comment: CommentInput) => sendComment(toValue(key), author, comment),
    onSettled: refresh,
  })
}

export function useEditComment(key: MaybeRefOrGetter<string>) {
  const refresh = useRefreshAfterChange(key)
  return useMutation({
    mutationFn: ({ id, body }: { id: string; body: string }) =>
      putJson('/api/requests/{key}/comments/{id}', { body }, { path: { key: toValue(key), id } }),
    onSettled: refresh,
  })
}

export function useDeleteComment(key: MaybeRefOrGetter<string>) {
  const refresh = useRefreshAfterChange(key)
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/requests/{key}/comments/{id}', { path: { key: toValue(key), id } }),
    onSettled: refresh,
  })
}

export function useReporterAction(key: MaybeRefOrGetter<string>) {
  const refresh = useRefreshAfterChange(key)
  return useMutation({
    mutationFn: (action: 'resolve' | 'reopen') =>
      sendForJson('POST', `/api/requests/{key}/${action}`, requestSchema, {
        path: { key: toValue(key) },
      }),
    onSettled: refresh,
  })
}

const destinationSchema = z.object({
  key: z.string(),
  name: z.string(),
  requestTypes: z.array(z.object({ id: z.uuid(), name: z.string() })),
})

const keySchema = z.object({ key: z.string() })

export function useMoveDestinations(
  key: MaybeRefOrGetter<string>,
  enabled: MaybeRefOrGetter<boolean>,
) {
  return useQuery({
    queryKey: computed(() => ['requests', toValue(key), 'destinations']),
    queryFn: () =>
      getJson('/api/requests/{key}/destinations', z.array(destinationSchema), {
        path: { key: toValue(key) },
      }),
    enabled,
  })
}

export function useMoveRequest(
  key: MaybeRefOrGetter<string>,
  openMoved: (movedKey: string) => Promise<unknown>,
) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (destination: { itServiceKey: string; requestTypeId: string }) =>
      sendJson('POST', '/api/requests/{key}/move', destination, keySchema, {
        path: { key: toValue(key) },
      }),
    onSuccess: async (moved) => {
      await openMoved(moved.key)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: myRequestsQuery.queryKey }),
        queryClient.invalidateQueries({ queryKey: ['queue'] }),
      ])
    },
  })
}

export async function currentKeyOf(key: string): Promise<string> {
  return (await getJson('/api/request-keys/{givenKey}', keySchema, { path: { givenKey: key } })).key
}
