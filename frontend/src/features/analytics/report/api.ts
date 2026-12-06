import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { customerScopeKinds, workCategories } from '@/features/platform/it-service'
import { getJson } from '@/shared/api/http'

const reportSchema = z.object({
  days: z.array(z.object({ date: z.iso.date(), created: z.number(), resolved: z.number() })),
  sla: z.array(z.object({ metric: z.string(), met: z.number(), breached: z.number() })),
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
export type ItServiceReport = z.infer<typeof reportSchema>

type ReportPeriod = { days: number } | { from: string; to: string }

export interface ReportQuery {
  itServiceKey: string
  period: ReportPeriod
}

function periodParams(period: ReportPeriod): Record<string, string> {
  return 'days' in period ? { days: String(period.days) } : period
}

function reportUrl({ itServiceKey, period }: ReportQuery, path: string): string {
  return `/api/services/${encodeURIComponent(itServiceKey)}/${path}?${new URLSearchParams(periodParams(period)).toString()}`
}

export function reportExportUrl(query: ReportQuery): string {
  return reportUrl(query, 'report/export')
}

function reportQuery(query: ReportQuery) {
  return queryOptions({
    queryKey: ['report', query.itServiceKey, periodParams(query.period)],
    queryFn: () => getJson(reportUrl(query, 'report'), reportSchema),
  })
}

export function useReport(query: MaybeRefOrGetter<ReportQuery | null>) {
  return useQuery(() => {
    const current = toValue(query)
    return {
      ...reportQuery(current ?? { itServiceKey: '', period: { days: 1 } }),
      enabled: current !== null,
    }
  })
}

const customerReportSchema = z.object({
  from: z.iso.date(),
  to: z.iso.date(),
  contracts: z.array(
    z.object({
      id: z.uuid(),
      serviceName: z.string(),
      party: z.object({ kind: z.enum(customerScopeKinds), id: z.uuid(), name: z.string() }),
      planName: z.string(),
      created: z.number(),
      resolved: z.number(),
      sla: z.array(z.object({ metric: z.string(), met: z.number(), breached: z.number() })),
      ratings: z.array(z.number()).length(5),
    }),
  ),
})
export type CustomerReport = z.infer<typeof customerReportSchema>

export interface CustomerReportQuery {
  companyId: string
  from: string
  to: string
}

export function useCustomerReport(query: MaybeRefOrGetter<CustomerReportQuery | null>) {
  return useQuery(() => {
    const current = toValue(query) ?? { companyId: '', from: '', to: '' }
    return {
      queryKey: ['report', 'customer', current],
      queryFn: () =>
        getJson(
          `/api/customer-companies/${encodeURIComponent(current.companyId)}/report?${new URLSearchParams({ from: current.from, to: current.to }).toString()}`,
          customerReportSchema,
        ),
      enabled: toValue(query) !== null,
    }
  })
}

export function useMyCustomerReport(period: MaybeRefOrGetter<{ from: string; to: string }>) {
  return useQuery(() => {
    const current = toValue(period)
    return {
      queryKey: ['report', 'mine', current],
      queryFn: () =>
        getJson(
          `/api/customer-reports/mine?${new URLSearchParams(current).toString()}`,
          customerReportSchema,
        ),
    }
  })
}
