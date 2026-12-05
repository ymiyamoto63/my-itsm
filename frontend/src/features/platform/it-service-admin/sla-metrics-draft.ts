import { priorities, statusCategories } from '@/features/service-desk/request'
import type { SlaMetric, SlaMetrics } from './sla-metrics-api'
import { emptyHours, hoursOf, isValidHours, type HoursByPriority } from './sla-goals-draft'

export const MAX_SLA_METRICS = 7
export const pausableStatuses = statusCategories.filter(
  (status) => status !== 'RESOLVED' && status !== 'CLOSED',
)

export interface SlaMetricDraft {
  clientId: string
  id: string | null
  name: string
  startsOn: SlaMetric['startsOn']
  stopsOn: SlaMetric['stopsOn']
  pausedIn: SlaMetric['pausedIn']
  hours: HoursByPriority
}

let nextClientId = 0

function clientId() {
  nextClientId += 1
  return `sla-metric-${String(nextClientId)}`
}

export function newMetricDraft(): SlaMetricDraft {
  return {
    clientId: clientId(),
    id: null,
    name: '',
    startsOn: 'REQUEST_CREATED',
    stopsOn: 'RESOLVED',
    pausedIn: ['WAITING_FOR_CUSTOMER'],
    hours: emptyHours(),
  }
}

export function draftsFrom(metrics: SlaMetrics): SlaMetricDraft[] {
  return metrics.metrics.map((metric) => {
    const hours = emptyHours()
    for (const goal of metric.goals) hours[goal.priority] = hoursOf(goal.targetMinutes)
    return { ...metric, clientId: clientId(), pausedIn: [...metric.pausedIn], hours }
  })
}

export function toMetricsInput(drafts: SlaMetricDraft[]): SlaMetrics {
  return {
    metrics: drafts.map((draft) => ({
      id: draft.id,
      name: draft.name.trim(),
      startsOn: draft.startsOn,
      stopsOn: draft.stopsOn,
      pausedIn: [...draft.pausedIn],
      goals: priorities.flatMap((priority) => {
        const hours = draft.hours[priority].trim()
        return hours === '' ? [] : [{ priority, targetMinutes: Math.round(Number(hours) * 60) }]
      }),
    })),
  }
}

export type MetricProblem = 'nameRequired' | 'namesRepeat' | 'sameStartAndStop' | 'invalidHours'

export function problemsOf(drafts: SlaMetricDraft[]): MetricProblem[] {
  const problems: MetricProblem[] = []
  const names = drafts.map((draft) => draft.name.trim())
  if (names.some((name) => name === '')) problems.push('nameRequired')
  if (new Set(names).size !== names.length) problems.push('namesRepeat')
  if (
    drafts.some((draft) => draft.startsOn === 'WORK_STARTED' && draft.stopsOn === 'WORK_STARTED')
  ) {
    problems.push('sameStartAndStop')
  }
  if (drafts.some((draft) => priorities.some((priority) => !isValidHours(draft.hours[priority])))) {
    problems.push('invalidHours')
  }
  return problems
}
