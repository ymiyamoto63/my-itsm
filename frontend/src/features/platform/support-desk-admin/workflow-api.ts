import { queryOptions, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { statusCategories } from '@/features/service-desk/request'
import { getJson, sendJson } from '@/shared/api/http'

export const approvalScopes = ['EVERY_REQUEST', 'HIGH_RISK_CHANGES'] as const
export type ApprovalScope = (typeof approvalScopes)[number]

const workflowSchema = z.object({
  statuses: z.array(
    z.object({
      id: z.uuid().nullable(),
      name: z.string(),
      category: z.enum(statusCategories),
      approval: z
        .object({
          approvers: z.array(z.object({ email: z.string(), displayName: z.string().nullable() })),
          needed: z.number().int(),
          approved: z.number().int(),
          declined: z.number().int(),
          scope: z.enum(approvalScopes),
        })
        .nullable(),
    }),
  ),
  initial: z.number().int(),
  transitions: z.array(z.object({ from: z.number().int(), to: z.number().int() })),
})
export type Workflow = z.infer<typeof workflowSchema>

function workflowPath(key: string) {
  return `/api/support-desks/${encodeURIComponent(key)}/workflow`
}

function workflowQuery(key: string) {
  return queryOptions({
    queryKey: ['supportDesks', key, 'workflow'],
    queryFn: () => getJson(workflowPath(key), workflowSchema),
  })
}

export function useWorkflow(key: MaybeRefOrGetter<string>) {
  return useQuery(() => workflowQuery(toValue(key)))
}

export function useSaveWorkflow(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: Workflow) =>
      sendJson('PUT', workflowPath(toValue(key)), input, workflowSchema),
    onSuccess: (workflow) => {
      queryClient.setQueryData(workflowQuery(toValue(key)).queryKey, workflow)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: ['requests'] }),
        queryClient.invalidateQueries({ queryKey: ['queue'] }),
      ])
    },
  })
}
