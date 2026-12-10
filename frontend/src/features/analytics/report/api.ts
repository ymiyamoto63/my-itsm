import { queryOptions, useQuery } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { customerScopeKinds, workCategories } from '@/features/platform/it-service'
import { getJson, linkTo } from '@/shared/api/http'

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

export function reportExportUrl({ itServiceKey, period }: ReportQuery): string {
  return linkTo('/api/services/{key}/report/export', {
    path: { key: itServiceKey },
    query: periodParams(period),
  })
}

function reportQuery(query: ReportQuery) {
  return queryOptions({
    queryKey: ['report', query.itServiceKey, periodParams(query.period)],
    queryFn: () =>
      getJson('/api/services/{key}/report', reportSchema, {
        path: { key: query.itServiceKey },
        query: periodParams(query.period),
      }),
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
      availability: z
        .object({
          percent: z.number(),
          downtimeMinutes: z.number(),
          target: z.number().nullable(),
          met: z.boolean().nullable(),
        })
        .nullable(),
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
        getJson('/api/customer-companies/{id}/report', customerReportSchema, {
          path: { id: current.companyId },
          query: { from: current.from, to: current.to },
        }),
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
        getJson('/api/customer-reports/mine', customerReportSchema, { query: current }),
    }
  })
}
