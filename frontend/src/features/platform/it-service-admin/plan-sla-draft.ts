import type { PlanSla, PlanSlaInput } from './plan-sla-api'
import { draftFrom, goalsOf, type GoalsDraft } from './sla-goals-draft'

export interface PlanSlaDraft {
  aroundTheClock: boolean
  goals: GoalsDraft
}

export function planDraftFrom(plan: PlanSla, metricIds: readonly string[]): PlanSlaDraft {
  return { aroundTheClock: plan.aroundTheClock, goals: draftFrom(plan.goals, metricIds) }
}

export function planInputFrom(draft: PlanSlaDraft): PlanSlaInput {
  return { aroundTheClock: draft.aroundTheClock, goals: goalsOf(draft.goals) }
}
