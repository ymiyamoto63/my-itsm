import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { workCategories } from '@/features/project'
import { getJson } from '@/shared/api/http'

const reportSchema = z.object({
  days: z.array(z.object({ date: z.iso.date(), created: z.number(), resolved: z.number() })),
  sla: z.array(
    z.object({
      metric: z.enum(['FIRST_RESPONSE', 'RESOLUTION']),
      met: z.number(),
      breached: z.number(),
    }),
  ),
  ratings: z.array(z.number()).length(5),
  byAssignee: z.array(
    z.object({
      assignee: z.object({ id: z.uuid(), displayName: z.string() }).nullable(),
      total: z.number(),
      open: z.number(),
    }),
  ),
  byWorkCategory: z.array(z.object({ category: z.enum(workCategories), total: z.number() })),
  byRequestType: z.array(z.object({ name: z.string(), total: z.number() })),
})
export type ProjectReport = z.infer<typeof reportSchema>

export interface ReportQuery {
  projectKey: string
  from: string
  to: string
}

function reportQuery({ projectKey, from, to }: ReportQuery) {
  return queryOptions({
    queryKey: ['report', projectKey, from, to],
    queryFn: () =>
      getJson(
        `/api/projects/${encodeURIComponent(projectKey)}/report?${new URLSearchParams({ from, to }).toString()}`,
        reportSchema,
      ),
  })
}

export function useReport(query: MaybeRefOrGetter<ReportQuery | null>) {
  return useQuery(() => {
    const current = toValue(query)
    return {
      ...reportQuery(current ?? { projectKey: '', from: '', to: '' }),
      enabled: current !== null,
    }
  })
}
