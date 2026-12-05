import type { ItServiceReport } from './api'

export interface ReportSummary {
  created: number
  resolved: number
  busiestDay: number
  ratingCount: number
  averageRating: number | null
}

export function achievement(result: { met: number; breached: number } | undefined) {
  if (result === undefined || result.met + result.breached === 0) {
    return null
  }
  return result.met / (result.met + result.breached)
}

export function firstContactRate(report: ItServiceReport) {
  const { resolved, resolvedAtFirstContact } = report.firstContact
  return achievement({ met: resolvedAtFirstContact, breached: resolved - resolvedAtFirstContact })
}

export function changeSuccessRate(report: ItServiceReport) {
  const { succeeded, partlySucceeded, failed } = report.changes
  return achievement({ met: succeeded, breached: partlySucceeded + failed })
}

export function summarize(report: ItServiceReport): ReportSummary {
  const ratingCount = report.ratings.reduce((sum, count) => sum + count, 0)
  const ratingSum = report.ratings.reduce((sum, count, index) => sum + count * (index + 1), 0)
  return {
    created: report.days.reduce((sum, day) => sum + day.created, 0),
    resolved: report.days.reduce((sum, day) => sum + day.resolved, 0),
    busiestDay: Math.max(0, ...report.days.map((day) => Math.max(day.created, day.resolved))),
    ratingCount,
    averageRating: ratingCount === 0 ? null : ratingSum / ratingCount,
  }
}
