import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { codeProblems, explore, exploreRoster } from './approval-model.mjs'
import { requirement } from './requirement.mjs'

test('when each decision and removal locks the approval, no interleaving leaves a request stuck', requirement('I3', '承認の決定、代理、承認者の足し外しがどの順に重なっても、依頼は決定できないまま残らない'), () => {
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

test('decisions, delegations, added and removed approvers in any order always leave a way to a decision', requirement('I3'), () => {
  const { states, problems, undecidable } = exploreRoster()
  assert.ok(states > 100000)
  assert.equal(undecidable, 0)
  assert.deepEqual(problems, [])
})

test('the approval code still makes the steps the model treats as atomic', requirement('I3'), () => {
  assert.deepEqual(codeProblems((file) => readFileSync(file, 'utf8')), [])
})

test('the code check fails when a step stops locking first', () => {
  const unlocked = (file) => readFileSync(file, 'utf8').replace('approvals.lock(changes.editable(key).id());\n        ServiceRequest request = changes.get(key);\n        PendingApproval approval = pending(request);\n        if (approval.approvers().stream().noneMatch', 'ServiceRequest request = changes.get(key);\n        PendingApproval approval = pending(request);\n        if (approval.approvers().stream().noneMatch')
  assert.equal(codeProblems(unlocked).length, 1)
})
