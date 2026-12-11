import { useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import { z } from 'zod'
import { getJson, remove, sendForJson, sendJson } from '@/shared/api/http'

const policySchema = z.object({
  requestYears: z.number().int(),
  attachmentYears: z.number().int(),
  serviceFileDays: z.number().int(),
  endedCompanyDays: z.number().int(),
})

export type RetentionPolicy = z.infer<typeof policySchema>

const countsSchema = z.object({
  requests: z.number().int(),
  attachments: z.number().int(),
  serviceFiles: z.number().int(),
  endedCompanies: z.number().int(),
})

const retentionSchema = z.object({ policy: policySchema.nullable(), due: countsSchema })

const holdSchema = z.object({
  id: z.uuid(),
  company: z.object({ id: z.uuid(), name: z.string() }).nullable(),
  request: z.object({ key: z.string(), summary: z.string() }).nullable(),
  placedBy: z.string(),
  placedAt: z.string(),
})

export type LegalHold = z.infer<typeof holdSchema>

const retentionKey = ['retention']
const holdsKey = ['legal-holds']

export function useRetention() {
  return useQuery({
    queryKey: retentionKey,
    queryFn: () => getJson('/api/settings/retention', retentionSchema),
  })
}

export function previewRetention(policy: RetentionPolicy) {
  return sendJson('POST', '/api/settings/retention/preview', policy, countsSchema)
}

function useRetentionMutation<T>(mutationFn: (input: T) => Promise<unknown>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: retentionKey }),
  })
}

export function useSaveRetention() {
  return useRetentionMutation((policy: RetentionPolicy) =>
    sendJson('PUT', '/api/settings/retention', policy, retentionSchema),
  )
}

export function useStopRetention() {
  return useRetentionMutation(() => remove('/api/settings/retention'))
}

export function useLegalHolds() {
  return useQuery({
    queryKey: holdsKey,
    queryFn: () => getJson('/api/legal-holds', z.array(holdSchema)),
  })
}

function useHoldMutation<T>(mutationFn: (input: T) => Promise<LegalHold[]>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: (holds) => {
      queryClient.setQueryData(holdsKey, holds)
      return queryClient.invalidateQueries({ queryKey: retentionKey })
    },
  })
}

export function usePlaceHold() {
  return useHoldMutation((target: { companyId: string } | { requestKey: string }) =>
    sendJson('POST', '/api/legal-holds', target, z.array(holdSchema)),
  )
}

export function useLiftHold() {
  return useHoldMutation((id: string) =>
    sendForJson('DELETE', '/api/legal-holds/{id}', z.array(holdSchema), { path: { id } }),
  )
}
