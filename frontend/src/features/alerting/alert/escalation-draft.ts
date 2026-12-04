import {
  maxEscalationMinutes,
  maxEscalationSteps,
  type Escalation,
  type EscalationStepBody,
} from './api'

export type EscalationProblem = 'minutes' | 'order' | 'person' | 'tooMany'

export function draftOf(escalation: Escalation): EscalationStepBody[] {
  return escalation.steps.map((step) => ({
    afterMinutes: step.afterMinutes,
    target: step.target,
    userId: step.user?.id ?? null,
  }))
}

export function nextStep(steps: EscalationStepBody[]): EscalationStepBody {
  const last = steps.at(-1)?.afterMinutes ?? 0
  return {
    afterMinutes: Math.min(last + 15, maxEscalationMinutes),
    target: steps.length === 0 ? 'NEXT_ON_CALL' : 'ADMINS',
    userId: null,
  }
}

export function problemsOf(steps: EscalationStepBody[]): EscalationProblem[] {
  const problems: EscalationProblem[] = []
  if (steps.length > maxEscalationSteps) problems.push('tooMany')
  if (
    steps.some(
      (step) =>
        !Number.isInteger(step.afterMinutes) ||
        step.afterMinutes < 1 ||
        step.afterMinutes > maxEscalationMinutes,
    )
  ) {
    problems.push('minutes')
  }
  if (
    steps.some(
      (step, index) => index > 0 && step.afterMinutes <= (steps[index - 1]?.afterMinutes ?? 0),
    )
  ) {
    problems.push('order')
  }
  if (steps.some((step) => step.target === 'USER' && step.userId === null)) problems.push('person')
  return problems
}
