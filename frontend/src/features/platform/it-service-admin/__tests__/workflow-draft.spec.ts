import { describe, expect, it } from 'vitest'
import {
  addStatus,
  askForApproval,
  draftFrom,
  problemsOf,
  removeStatus,
  toggleTransition,
  toInput,
  unresolvableStatuses,
} from '../workflow-draft'
import type { Workflow } from '../workflow-api'

const ids = {
  waiting: '0193a8c0-0000-7000-8000-000000000001',
  working: '0193a8c0-0000-7000-8000-000000000002',
  resolved: '0193a8c0-0000-7000-8000-000000000003',
  closed: '0193a8c0-0000-7000-8000-000000000004',
}

const stored: Workflow = {
  statuses: [
    { id: ids.waiting, name: 'サポート待ち', category: 'WAITING_FOR_SUPPORT', approval: null },
    { id: ids.working, name: '対応中', category: 'IN_PROGRESS', approval: null },
    { id: ids.resolved, name: '解決済み', category: 'RESOLVED', approval: null },
    { id: ids.closed, name: '完了', category: 'CLOSED', approval: null },
  ],
  initial: 0,
  transitions: [
    { from: 0, to: 1 },
    { from: 1, to: 2 },
    { from: 2, to: 3 },
  ],
}

describe('workflow draft', () => {
  it('round-trips the stored workflow', () => {
    const draft = draftFrom(stored)

    expect(draft.statuses[1]?.next).toEqual([ids.resolved])
    expect(problemsOf(draft)).toEqual([])
    expect(toInput(draft)).toEqual(stored)
  })

  it('sends new statuses without an id and connects them by position', () => {
    const draft = draftFrom(stored)
    addStatus(draft, ' 承認待ち ')
    const approval = draft.statuses[4]
    if (approval === undefined) throw new Error('missing status')
    toggleTransition(approval, ids.resolved)
    toggleTransition(approval, ids.waiting)
    toggleTransition(approval, ids.waiting)

    const input = toInput(draft)

    expect(input.statuses[4]).toEqual({
      id: null,
      name: '承認待ち',
      category: 'IN_PROGRESS',
      approval: null,
    })
    expect(input.transitions).toContainEqual({ from: 4, to: 2 })
    expect(input.transitions).not.toContainEqual({ from: 4, to: 0 })
  })

  it('forgets transitions into a removed status and picks another first status', () => {
    const draft = draftFrom(stored)
    addStatus(draft, '受付')
    const reception = draft.statuses[4]
    if (reception === undefined) throw new Error('missing status')
    reception.category = 'WAITING_FOR_SUPPORT'

    removeStatus(draft, ids.waiting)
    removeStatus(draft, ids.working)

    expect(draft.initial).toBe(reception.key)
    expect(toInput(draft).transitions).toEqual([{ from: 0, to: 1 }])
  })

  it('drops transitions out of a closed status', () => {
    const draft = draftFrom(stored)
    const closed = draft.statuses[3]
    if (closed === undefined) throw new Error('missing status')
    toggleTransition(closed, ids.waiting)

    expect(toInput(draft).transitions).toEqual(stored.transitions)
  })

  it('reports what the server would reject', () => {
    const draft = draftFrom(stored)
    const [waiting, working, resolved] = draft.statuses
    if (waiting === undefined || working === undefined || resolved === undefined)
      throw new Error('missing status')
    working.name = ' '
    resolved.category = 'IN_PROGRESS'
    waiting.category = 'IN_PROGRESS'
    addStatus(draft, '完了')

    expect(problemsOf(draft)).toEqual([
      'blankName',
      'duplicateName',
      'initialMustWaitForSupport',
      'noResolvedStatus',
    ])
  })

  it('limits the number of statuses', () => {
    const draft = draftFrom(stored)
    for (let index = 0; index < 16; index += 1) addStatus(draft, `状態 ${String(index)}`)
    for (const status of draft.statuses.slice(4)) toggleTransition(status, ids.resolved)
    expect(problemsOf(draft)).toEqual([])

    addStatus(draft, '多すぎる')
    for (const status of draft.statuses.slice(-1)) toggleTransition(status, ids.resolved)
    expect(problemsOf(draft)).toEqual(['tooManyStatuses'])
  })

  it('names the statuses from which no path leads to a resolved status', () => {
    const draft = draftFrom(stored)
    const [waiting, working] = draft.statuses
    if (waiting === undefined || working === undefined) throw new Error('missing status')
    toggleTransition(working, ids.resolved)
    toggleTransition(working, ids.waiting)

    expect(problemsOf(draft)).toEqual(['cannotReachResolution'])
    expect(unresolvableStatuses(draft)).toEqual(['サポート待ち', '対応中'])

    askForApproval(working, true)
    if (working.approval === null) throw new Error('missing approval')
    working.approval.approvers = 'boss@example.com'
    working.approval.approved = ids.waiting
    working.approval.declined = ids.resolved
    expect(problemsOf(draft)).toEqual([])
    expect(unresolvableStatuses(draft)).toEqual([])
  })

  it('asks the listed people for approval and remembers where requests go next', () => {
    const draft = draftFrom(stored)
    const waiting = draft.statuses[0]
    if (waiting === undefined) throw new Error('missing status')
    askForApproval(waiting, true)
    expect(problemsOf(draft)).toEqual(['approvalWithoutApprovers', 'approvalWithoutOutcome'])
    if (waiting.approval === null) throw new Error('missing approval')
    waiting.approval.approvers = ' Boss@Example.com\nlead@example.com、boss@example.com '
    waiting.approval.approved = ids.working
    waiting.approval.declined = ids.resolved
    waiting.approval.scope = 'HIGH_RISK_CHANGES'
    waiting.approval.needed = 3
    expect(problemsOf(draft)).toEqual(['neededOutOfRange'])
    waiting.approval.needed = 0
    expect(problemsOf(draft)).toEqual(['neededOutOfRange'])
    waiting.approval.needed = 2

    const input = toInput(draft)

    expect(problemsOf(draft)).toEqual([])
    expect(input.statuses[0]?.approval).toEqual({
      approvers: [
        { email: 'boss@example.com', displayName: null },
        { email: 'lead@example.com', displayName: null },
      ],
      needed: 2,
      approved: 1,
      declined: 2,
      scope: 'HIGH_RISK_CHANGES',
    })
    expect(draftFrom(input).statuses[0]?.approval).toEqual({
      approvers: 'boss@example.com\nlead@example.com',
      needed: 2,
      approved: ids.working,
      declined: ids.resolved,
      scope: 'HIGH_RISK_CHANGES',
    })
  })

  it('forgets a removed outcome and drops approvals of closed statuses', () => {
    const draft = draftFrom(stored)
    const [waiting, , , closed] = draft.statuses
    if (waiting === undefined || closed === undefined) throw new Error('missing status')
    askForApproval(waiting, true)
    askForApproval(closed, true)
    if (waiting.approval === null) throw new Error('missing approval')
    waiting.approval.approvers = 'boss@example.com'
    waiting.approval.approved = ids.working
    waiting.approval.declined = ids.resolved

    removeStatus(draft, ids.working)

    expect(waiting.approval.approved).toBe('')
    expect(problemsOf(draft)).toEqual(['approvalWithoutOutcome'])
    expect(toInput(draft).statuses[2]?.approval).toBeNull()
    askForApproval(waiting, false)
    expect(problemsOf(draft)).toEqual(['cannotReachResolution'])
    toggleTransition(waiting, ids.resolved)
    expect(problemsOf(draft)).toEqual([])
  })

  it('limits the number of approvers', () => {
    const draft = draftFrom(stored)
    const waiting = draft.statuses[0]
    if (waiting === undefined) throw new Error('missing status')
    askForApproval(waiting, true)
    if (waiting.approval === null) throw new Error('missing approval')
    waiting.approval.approved = ids.working
    waiting.approval.declined = ids.resolved
    waiting.approval.approvers = Array.from(
      { length: 11 },
      (_, index) => `u${String(index)}@example.com`,
    ).join(' ')

    expect(problemsOf(draft)).toEqual(['tooManyApprovers'])
  })
})
