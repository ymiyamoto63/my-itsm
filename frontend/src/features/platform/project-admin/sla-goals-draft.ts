import { slaMetrics, type SlaMetric } from '@/features/service-desk/queue'
import { priorities, type Priority } from '@/features/service-desk/request'
import type { SlaGoals } from './sla-goals-api'

export const LONGEST_GOAL_HOURS = 1000

export type SlaGoalsDraft = Record<SlaMetric, Record<Priority, string>>

export function draftFrom(goals: SlaGoals): SlaGoalsDraft {
  const hoursOf = (metric: SlaMetric, priority: Priority) => {
    const goal = goals.goals.find((goal) => goal.metric === metric && goal.priority === priority)
    return goal === undefined ? '' : String(goal.targetMinutes / 60)
  }
  const rowOf = (metric: SlaMetric) =>
    Object.fromEntries(
      priorities.map((priority) => [priority, hoursOf(metric, priority)]),
    ) as Record<Priority, string>
  return { FIRST_RESPONSE: rowOf('FIRST_RESPONSE'), RESOLUTION: rowOf('RESOLUTION') }
}

export function minutesOf(hours: string): number | null {
  const value = Number(hours)
  if (hours.trim() === '' || !Number.isFinite(value)) return null
  return Math.round(value * 60)
}

export function isValidHours(hours: string): boolean {
  if (hours.trim() === '') return true
  const minutes = minutesOf(hours)
  return minutes !== null && minutes >= 1 && minutes <= LONGEST_GOAL_HOURS * 60
}

export function toInput(draft: SlaGoalsDraft): SlaGoals {
  return {
    goals: slaMetrics.flatMap((metric) =>
      priorities.flatMap((priority) => {
        const targetMinutes = minutesOf(draft[metric][priority])
        return targetMinutes === null ? [] : [{ metric, priority, targetMinutes }]
      }),
    ),
  }
}
