import assert from 'node:assert/strict'
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { test } from 'node:test'
import { EXPECTED, MODEL, alloyJar, codeProblems, commandProblems, runModel } from './approval-scope.mjs'

test('Alloy finds that approvers alone can leave an approval stuck, and that the staff always see it', async () => {
  const { results, expectsMet } = runModel(await alloyJar())
  assert.deepEqual(commandProblems(results), [])
  assert.ok(expectsMet, 'the expect of each command in the model matches EXPECTED')
})

test('the command check fails when a stuck case is no longer found or a new one appears', () => {
  const asExpected = Object.fromEntries(Object.entries(EXPECTED).map(([name, { found }]) => [name, found]))
  assert.deepEqual(commandProblems(asExpected), [])
  assert.equal(commandProblems({ ...asExpected, reporterLeaves: true }).length, 1)
  assert.equal(commandProblems({ ...asExpected, waitingApprovalCanMoveOn: false }).length, 1)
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

async function runWeakened(replace) {
  const dir = mkdtempSync(join(tmpdir(), 'approval-scope-test-'))
  try {
    const weakened = join(dir, 'weakened.als')
    const source = readFileSync(MODEL, 'utf8')
    const changed = replace(source)
    assert.notEqual(changed, source)
    writeFileSync(weakened, changed)
    return runModel(await alloyJar(), weakened).results
  } finally {
    rmSync(dir, { recursive: true, force: true })
  }
}

test('the check finds an approval nobody moves on when the staff marker ignores approvals that already have enough', async () => {
  const results = await runWeakened((source) => source.replace('#countedApprovals[a] >= needed[a] or no (', 'no ('))
  assert.equal(results.everyWaitingApprovalCanMoveOnOrIsShownAsStuck, true)
})

test('the check finds the staff approver who lost the right again when the staff marker ignores approvals nobody can decide', async () => {
  const results = await runWeakened((source) =>
    source.replace('#countedApprovals[a] >= needed[a] or no ((deciding[a] - a.approvedBy) & { u: User | mayApprove[u] })', '#countedApprovals[a] >= needed[a]'),
  )
  assert.equal(results.everyWaitingApprovalCanMoveOnOrIsShownAsStuck, true)
  assert.equal(results.onlyStaffApproverLosesApproval, true)
})
