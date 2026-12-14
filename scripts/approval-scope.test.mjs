import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { EXPECTED, alloyJar, codeProblems, commandProblems, runModel } from './approval-scope.mjs'

test('Alloy finds the ways an approval gets stuck that are not fixed yet, and none when nobody moves', async () => {
  const { results, expectsMet } = runModel(await alloyJar())
  assert.deepEqual(commandProblems(results), [])
  assert.ok(expectsMet, 'the expect of each command in the model matches EXPECTED')
})

test('the command check fails when a stuck case is no longer found or a new one appears', () => {
  const asExpected = Object.fromEntries(Object.entries(EXPECTED).map(([name, { found }]) => [name, found]))
  assert.deepEqual(commandProblems(asExpected), [])
  assert.equal(commandProblems({ ...asExpected, reporterLeaves: false }).length, 1)
  assert.equal(commandProblems({ ...asExpected, waitingApprovalCanMoveOnWhenNobodyMoves: true }).length, 1)
  assert.equal(commandProblems({ ...asExpected, somethingNew: true }).length, 1)
})

test('the approval code still makes the assumptions the Alloy model is built on', () => {
  assert.deepEqual(codeProblems((file) => readFileSync(file, 'utf8')), [])
})

test('the code check fails when the needed count stops being capped by the approvers who may decide', () => {
  const uncapped = (file) => readFileSync(file, 'utf8').replace("'needed', LEAST(a.approvals_needed, (", "'needed', (a.approvals_needed + 0 * (")
  assert.equal(codeProblems(uncapped).length, 1)
})
