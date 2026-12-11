import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { workCategories } from '@/features/platform/it-service'
import { priorities } from '@/features/service-desk/request'
import { getJson, remove, sendJson } from '@/shared/api/http'

export const triggers = [
  'REQUEST_CREATED',
  'STATUS_CHANGED',
  'CUSTOMER_REPLIED',
  'COMMENT_ADDED',
  'PRIORITY_CHANGED',
  'ASSIGNEE_CHANGED',
  'REQUEST_IDLE',
  'STATUS_UNCHANGED',
  'SLA_NEARLY_BREACHED',
] as const
export type Trigger = (typeof triggers)[number]

export const delayUnits = ['MINUTES', 'WORKING_MINUTES', 'BUSINESS_DAYS'] as const
export type DelayUnit = (typeof delayUnits)[number]

export const assigneePresences = ['ANY', 'ASSIGNED', 'UNASSIGNED'] as const

export const recipients = ['REPORTER', 'ASSIGNEE', 'ADDRESS'] as const
export const chatServices = ['SLACK', 'TEAMS'] as const

const actionSchema = z.discriminatedUnion('type', [
  z.object({ type: z.literal('ASSIGN'), assignee: z.string().nullable() }),
  z.object({ type: z.literal('SET_PRIORITY'), priority: z.enum(priorities) }),
  z.object({ type: z.literal('MOVE_TO'), status: z.string() }),
  z.object({ type: z.literal('ADD_LABEL'), label: z.string() }),
  z.object({ type: z.literal('REMOVE_LABEL'), label: z.string() }),
  z.object({ type: z.literal('HAND_OVER'), team: z.string() }),
  z.object({ type: z.literal('COMMENT'), body: z.string(), internal: z.boolean() }),
  z.object({
    type: z.literal('NOTIFY'),
    recipient: z.enum(recipients),
    address: z.string().nullable(),
    subject: z.string(),
    body: z.string(),
  }),
  z.object({ type: z.literal('WEBHOOK'), url: z.string() }),
  z.object({
    type: z.literal('CHAT'),
    service: z.enum(chatServices),
    url: z.string(),
    message: z.string(),
  }),
])
export type RuleAction = z.infer<typeof actionSchema>

const ruleInputSchema = z.object({
  name: z.string(),
  enabled: z.boolean(),
  trigger: z.enum(triggers),
  delayAmount: z.number().int().nullable(),
  delayUnit: z.enum(delayUnits).nullable(),
  conditions: z.object({
    requestTypes: z.array(z.string()),
    priorities: z.array(z.enum(priorities)),
    statuses: z.array(z.string()),
    workCategories: z.array(z.enum(workCategories)),
    labels: z.array(z.string()),
    assignee: z.enum(assigneePresences),
  }),
  actions: z.array(actionSchema),
})
export type RuleInput = z.infer<typeof ruleInputSchema>

const ruleSchema = ruleInputSchema.extend({ id: z.string() })
export type AutomationRule = z.infer<typeof ruleSchema>

const runSchema = z.object({
  requestKey: z.string(),
  outcome: z.enum(['SUCCEEDED', 'FAILED']),
  detail: z.string(),
  at: z.iso.datetime(),
})

function rulesQuery(key: string) {
  return queryOptions({
    queryKey: ['itServices', key, 'automation'],
    queryFn: () =>
      getJson('/api/services/{key}/automation/rules', z.array(ruleSchema), { path: { key } }),
  })
}

export function useAutomationRules(key: MaybeRefOrGetter<string>) {
  return useQuery(() => rulesQuery(toValue(key)))
}

export function useRuleRuns(key: MaybeRefOrGetter<string>, ruleId: MaybeRefOrGetter<string>) {
  return useQuery(() => ({
    queryKey: ['itServices', toValue(key), 'automation', toValue(ruleId), 'runs'],
    queryFn: () =>
      getJson('/api/services/{key}/automation/rules/{id}/runs', z.array(runSchema), {
        path: { key: toValue(key), id: toValue(ruleId) },
      }),
  }))
}

export function useSaveAutomationRule(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: string | null; input: RuleInput }) =>
      id === null
        ? sendJson('POST', '/api/services/{key}/automation/rules', input, ruleSchema, {
            path: { key: toValue(key) },
          })
        : sendJson('PUT', '/api/services/{key}/automation/rules/{id}', input, ruleSchema, {
            path: { key: toValue(key), id },
          }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: rulesQuery(toValue(key)).queryKey }),
  })
}

export function useDeleteAutomationRule(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      remove('/api/services/{key}/automation/rules/{id}', { path: { key: toValue(key), id } }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: rulesQuery(toValue(key)).queryKey }),
  })
}
