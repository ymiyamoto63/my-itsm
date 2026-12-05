import { priorities, type Priority } from '@/features/service-desk/request'
import type { PlanSla, PlanSlaInput } from './plan-sla-api'
import { draftFrom, minutesOf, toInput, type SlaGoalsDraft } from './sla-goals-draft'

export interface PlanSlaDraft {
  aroundTheClock: boolean
  goals: SlaGoalsDraft
  metricGoals: Record<string, Record<Priority, string>>
}

function hoursOf(minutes: number | undefined): string {
  return minutes === undefined ? '' : String(minutes / 60)
}

export function planDraftFrom(plan: PlanSla, metricNames: readonly string[]): PlanSlaDraft {
  return {
    aroundTheClock: plan.aroundTheClock,
    goals: draftFrom({ goals: plan.goals }),
    metricGoals: Object.fromEntries(
      metricNames.map((metric) => [
        metric,
        Object.fromEntries(
          priorities.map((priority) => [
            priority,
            hoursOf(
              plan.metricGoals.find((goal) => goal.metric === metric && goal.priority === priority)
                ?.targetMinutes,
            ),
          ]),
        ) as Record<Priority, string>,
      ]),
    ),
  }
}

export function planInputFrom(draft: PlanSlaDraft): PlanSlaInput {
  return {
    aroundTheClock: draft.aroundTheClock,
    goals: toInput(draft.goals).goals,
    metricGoals: Object.entries(draft.metricGoals).flatMap(([metric, byPriority]) =>
      priorities.flatMap((priority) => {
        const targetMinutes = minutesOf(byPriority[priority])
        return targetMinutes === null ? [] : [{ metric, priority, targetMinutes }]
      }),
    ),
  }
}
