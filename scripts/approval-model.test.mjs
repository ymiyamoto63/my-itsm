import assert from 'node:assert/strict'
import { test } from 'node:test'
import { explore, exploreRoster } from './approval-model.mjs'

test('when each decision and removal locks the approval, no interleaving leaves a request stuck', () => {
  const { states, problems } = explore({ locked: true })
  assert.deepEqual(problems, [])
  assert.ok(states > 20)
})

test('without the lock, the model finds both races', () => {
  const { problems } = explore({ locked: false })
  const traces = Object.fromEntries(problems.map(({ reason, trace }) => [reason, trace]))
  const bothReadFirst = (trace) => trace.length === 4 && trace.slice(0, 2).every((step) => step.endsWith('(reads)'))
  assert.ok(bothReadFirst(traces['2 approvals of 2 needed, still waiting']))
  assert.ok(bothReadFirst(traces['1 approvers left for 2 approvals']))
})

test('decisions, delegations, added and removed approvers in any order always leave a way to a decision', () => {
  const { states, problems, undecidable } = exploreRoster()
  assert.ok(states > 100000)
  assert.equal(undecidable, 0)
  assert.deepEqual(
    problems.map(({ reason }) => reason),
    ['approved by 1 person for 2 approvals'],
  )
})

test('until the DB review item C is fixed, an approver who is also the deputy of another fills both slots', () => {
  const { problems } = exploreRoster()
  assert.deepEqual(problems.find(({ reason }) => reason === 'approved by 1 person for 2 approvals').trace, [
    'a1 approves for a1',
    'a2 delegates to a1',
    'a1 approves for a2',
  ])
})
