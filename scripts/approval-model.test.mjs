import assert from 'node:assert/strict'
import { test } from 'node:test'
import { explore } from './approval-model.mjs'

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
