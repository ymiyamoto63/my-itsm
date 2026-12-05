import type { SupportDeskReport } from './api'

export interface ReportSummary {
  created: number
  resolved: number
  busiestDay: number
  firstResponseRate: number | null
  resolutionRate: number | null
  ratingCount: number
  averageRating: number | null
}

export function achievement(result: { met: number; breached: number } | undefined) {
  if (result === undefined || result.met + result.breached === 0) {
    return null
  }
  return result.met / (result.met + result.breached)
}

export function firstContactRate(report: SupportDeskReport) {
  const { resolved, resolvedAtFirstContact } = report.firstContact
  return achievement({ met: resolvedAtFirstContact, breached: resolved - resolvedAtFirstContact })
}

export function changeSuccessRate(report: SupportDeskReport) {
  const { succeeded, partlySucceeded, failed } = report.changes
  return achievement({ met: succeeded, breached: partlySucceeded + failed })
}

function rate(report: SupportDeskReport, metric: SupportDeskReport['sla'][number]['metric']) {
  return achievement(report.sla.find((entry) => entry.metric === metric))
}

export function summarize(report: SupportDeskReport): ReportSummary {
  const ratingCount = report.ratings.reduce((sum, count) => sum + count, 0)
  const ratingSum = report.ratings.reduce((sum, count, index) => sum + count * (index + 1), 0)
  return {
    created: report.days.reduce((sum, day) => sum + day.created, 0),
    resolved: report.days.reduce((sum, day) => sum + day.resolved, 0),
    busiestDay: Math.max(0, ...report.days.map((day) => Math.max(day.created, day.resolved))),
    firstResponseRate: rate(report, 'FIRST_RESPONSE'),
    resolutionRate: rate(report, 'RESOLUTION'),
    ratingCount,
    averageRating: ratingCount === 0 ? null : ratingSum / ratingCount,
  }
}
