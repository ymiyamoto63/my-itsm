import type { StatusCategory } from '@/features/service-desk/request'
import type { ApprovalScope, Workflow } from './workflow-api'

export const MAX_STATUSES = 20
export const MAX_NAME_LENGTH = 40
export const MAX_APPROVERS = 10

interface ApprovalDraft {
  approvers: string
  needed: number
  approved: string
  declined: string
  scope: ApprovalScope
}

export interface StatusDraft {
  key: string
  id: string | null
  name: string
  category: StatusCategory
  next: string[]
  approval: ApprovalDraft | null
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
  | 'cannotReachResolution'
  | 'approvalWithoutApprovers'
  | 'tooManyApprovers'
  | 'neededOutOfRange'
  | 'approvalWithoutOutcome'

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
      approval:
        status.approval === null
          ? null
          : {
              approvers: status.approval.approvers.map((approver) => approver.email).join('\n'),
              needed: status.approval.needed,
              approved: keys[status.approval.approved] ?? '',
              declined: keys[status.approval.declined] ?? '',
              scope: status.approval.scope,
            },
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
      approval:
        status.approval === null || !canMove(status)
          ? null
          : {
              approvers: approverEmails(status.approval).map((email) => ({
                email,
                displayName: null,
              })),
              needed: status.approval.needed,
              approved: indexOf.get(status.approval.approved) ?? -1,
              declined: indexOf.get(status.approval.declined) ?? -1,
              scope: status.approval.scope,
            },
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
  else if (unresolvableStatuses(draft).length > 0) problems.push('cannotReachResolution')
  const keys = new Set(draft.statuses.map((status) => status.key))
  const approvals = draft.statuses.flatMap((status) =>
    status.approval !== null && canMove(status) ? [status.approval] : [],
  )
  if (approvals.some((approval) => approverEmails(approval).length === 0))
    problems.push('approvalWithoutApprovers')
  if (approvals.some((approval) => approverEmails(approval).length > MAX_APPROVERS))
    problems.push('tooManyApprovers')
  if (
    approvals.some(
      (approval) =>
        approverEmails(approval).length > 0 &&
        (!Number.isInteger(approval.needed) ||
          approval.needed < 1 ||
          approval.needed > approverEmails(approval).length),
    )
  )
    problems.push('neededOutOfRange')
  if (approvals.some((approval) => !keys.has(approval.approved) || !keys.has(approval.declined)))
    problems.push('approvalWithoutOutcome')
  return problems
}

function approverEmails(approval: ApprovalDraft): string[] {
  return [
    ...new Set(
      approval.approvers
        .split(/[\s,、]+/)
        .map((email) => email.trim().toLowerCase())
        .filter((email) => email !== ''),
    ),
  ]
}

export function askForApproval(status: StatusDraft, ask: boolean): void {
  status.approval = ask
    ? { approvers: '', needed: 1, approved: '', declined: '', scope: 'EVERY_REQUEST' }
    : null
}

export function unresolvableStatuses(draft: WorkflowDraft): string[] {
  const moves = draft.statuses.flatMap((status) =>
    canMove(status)
      ? [
          ...status.next,
          ...(status.approval === null ? [] : [status.approval.approved, status.approval.declined]),
        ].map((to) => ({ from: status.key, to }))
      : [],
  )
  const resolvable = new Set(
    draft.statuses.filter((status) => !isOpen(status)).map((status) => status.key),
  )
  let grew = true
  while (grew) {
    grew = false
    for (const move of moves) {
      if (resolvable.has(move.to) && !resolvable.has(move.from)) {
        resolvable.add(move.from)
        grew = true
      }
    }
  }
  return draft.statuses
    .filter((status) => !resolvable.has(status.key))
    .map((status) => status.name.trim())
}

function isOpen(status: StatusDraft): boolean {
  return status.category !== 'RESOLVED' && status.category !== 'CLOSED'
}

export function canMove(status: StatusDraft): boolean {
  return status.category !== 'CLOSED'
}

export function addStatus(draft: WorkflowDraft, name: string): void {
  draft.statuses.push({
    key: newKey(),
    id: null,
    name,
    category: 'IN_PROGRESS',
    next: [],
    approval: null,
  })
}

export function removeStatus(draft: WorkflowDraft, key: string): void {
  draft.statuses = draft.statuses.filter((status) => status.key !== key)
  for (const status of draft.statuses) {
    status.next = status.next.filter((next) => next !== key)
    if (status.approval?.approved === key) status.approval.approved = ''
    if (status.approval?.declined === key) status.approval.declined = ''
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
