import type { StatusCategory } from '@/features/request'
import type { Workflow } from './workflow-api'

export const MAX_STATUSES = 20
export const MAX_NAME_LENGTH = 40

export interface StatusDraft {
  key: string
  id: string | null
  name: string
  category: StatusCategory
  next: string[]
}

export interface WorkflowDraft {
  statuses: StatusDraft[]
  initial: string
}

export type WorkflowProblem =
  | 'tooManyStatuses'
  | 'blankName'
  | 'duplicateName'
  | 'initialMustWaitForSupport'
  | 'noResolvedStatus'

let created = 0

export function draftFrom(workflow: Workflow): WorkflowDraft {
  const keys = workflow.statuses.map((status) => status.id ?? newKey())
  return {
    statuses: workflow.statuses.map((status, index) => ({
      key: keys[index] ?? newKey(),
      id: status.id,
      name: status.name,
      category: status.category,
      next: workflow.transitions
        .filter((transition) => transition.from === index)
        .flatMap((transition) => keys[transition.to] ?? []),
    })),
    initial: keys[workflow.initial] ?? '',
  }
}

export function toInput(draft: WorkflowDraft): Workflow {
  const indexOf = new Map(draft.statuses.map((status, index) => [status.key, index]))
  return {
    statuses: draft.statuses.map((status) => ({
      id: status.id,
      name: status.name.trim(),
      category: status.category,
    })),
    initial: indexOf.get(draft.initial) ?? -1,
    transitions: draft.statuses.flatMap((status, from) =>
      canMove(status)
        ? status.next.flatMap((key) => {
            const to = indexOf.get(key)
            return to === undefined ? [] : [{ from, to }]
          })
        : [],
    ),
  }
}

export function problemsOf(draft: WorkflowDraft): WorkflowProblem[] {
  const problems: WorkflowProblem[] = []
  const names = draft.statuses.map((status) => status.name.trim().toLowerCase())
  if (draft.statuses.length > MAX_STATUSES) problems.push('tooManyStatuses')
  if (names.some((name) => name === '')) problems.push('blankName')
  if (new Set(names).size !== names.length) problems.push('duplicateName')
  const initial = draft.statuses.find((status) => status.key === draft.initial)
  if (initial?.category !== 'WAITING_FOR_SUPPORT') problems.push('initialMustWaitForSupport')
  if (!draft.statuses.some((status) => status.category === 'RESOLVED'))
    problems.push('noResolvedStatus')
  return problems
}

export function canMove(status: StatusDraft): boolean {
  return status.category !== 'CLOSED'
}

export function addStatus(draft: WorkflowDraft, name: string): void {
  draft.statuses.push({ key: newKey(), id: null, name, category: 'IN_PROGRESS', next: [] })
}

export function removeStatus(draft: WorkflowDraft, key: string): void {
  draft.statuses = draft.statuses.filter((status) => status.key !== key)
  for (const status of draft.statuses) {
    status.next = status.next.filter((next) => next !== key)
  }
  if (draft.initial === key) {
    draft.initial =
      draft.statuses.find((status) => status.category === 'WAITING_FOR_SUPPORT')?.key ?? ''
  }
}

export function toggleTransition(status: StatusDraft, to: string): void {
  status.next = status.next.includes(to)
    ? status.next.filter((next) => next !== to)
    : [...status.next, to]
}

function newKey(): string {
  created += 1
  return `new-${String(created)}`
}
