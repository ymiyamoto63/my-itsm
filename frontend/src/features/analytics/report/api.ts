import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { workCategories } from '@/features/platform/support-desk'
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
  customSla: z.array(z.object({ metric: z.string(), met: z.number(), breached: z.number() })),
  speed: z.object({
    responded: z.number(),
    meanMinutesToRespond: z.number().nullable(),
    resolved: z.number(),
    meanMinutesToResolve: z.number().nullable(),
  }),
  firstContact: z.object({ resolved: z.number(), resolvedAtFirstContact: z.number() }),
  changes: z.object({
    changes: z.number(),
    succeeded: z.number(),
    partlySucceeded: z.number(),
    failed: z.number(),
  }),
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
export type SupportDeskReport = z.infer<typeof reportSchema>

type ReportPeriod = { days: number } | { from: string; to: string }

export interface ReportQuery {
  supportDeskKey: string
  period: ReportPeriod
}

function periodParams(period: ReportPeriod): Record<string, string> {
  return 'days' in period ? { days: String(period.days) } : period
}

function reportUrl({ supportDeskKey, period }: ReportQuery, path: string): string {
  return `/api/support-desks/${encodeURIComponent(supportDeskKey)}/${path}?${new URLSearchParams(periodParams(period)).toString()}`
}

export function reportExportUrl(query: ReportQuery): string {
  return reportUrl(query, 'report/export')
}

function reportQuery(query: ReportQuery) {
  return queryOptions({
    queryKey: ['report', query.supportDeskKey, periodParams(query.period)],
    queryFn: () => getJson(reportUrl(query, 'report'), reportSchema),
  })
}

export function useReport(query: MaybeRefOrGetter<ReportQuery | null>) {
  return useQuery(() => {
    const current = toValue(query)
    return {
      ...reportQuery(current ?? { supportDeskKey: '', period: { days: 1 } }),
      enabled: current !== null,
    }
  })
}
