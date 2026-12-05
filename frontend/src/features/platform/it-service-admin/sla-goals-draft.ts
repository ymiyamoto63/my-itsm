import { priorities, type Priority } from '@/features/service-desk/request'
import type { MetricGoal } from './sla-goals-api'

export const LONGEST_GOAL_HOURS = 1000

export type HoursByPriority = Record<Priority, string>
export type GoalsDraft = Record<string, HoursByPriority>

export function hoursOf(minutes: number | undefined): string {
  return minutes === undefined ? '' : String(minutes / 60)
}

export function emptyHours(): HoursByPriority {
  return Object.fromEntries(priorities.map((priority) => [priority, ''])) as HoursByPriority
}

export function draftFrom(goals: readonly MetricGoal[], metricIds: readonly string[]): GoalsDraft {
  return Object.fromEntries(
    metricIds.map((metricId) => {
      const hours = emptyHours()
      for (const goal of goals) {
        if (goal.metricId === metricId) hours[goal.priority] = hoursOf(goal.targetMinutes)
      }
      return [metricId, hours]
    }),
  )
}

function minutesOf(hours: string): number | null {
  const value = Number(hours)
  if (hours.trim() === '' || !Number.isFinite(value)) return null
  return Math.round(value * 60)
}

export function isValidHours(hours: string): boolean {
  if (hours.trim() === '') return true
  const minutes = minutesOf(hours)
  return minutes !== null && minutes >= 1 && minutes <= LONGEST_GOAL_HOURS * 60
}

export function isValidDraft(draft: GoalsDraft): boolean {
  return Object.values(draft).every((byPriority) =>
    priorities.every((priority) => isValidHours(byPriority[priority])),
  )
}

export function goalsOf(draft: GoalsDraft): MetricGoal[] {
  return Object.entries(draft).flatMap(([metricId, byPriority]) =>
    priorities.flatMap((priority) => {
      const targetMinutes = minutesOf(byPriority[priority])
      return targetMinutes === null ? [] : [{ metricId, priority, targetMinutes }]
    }),
  )
}
