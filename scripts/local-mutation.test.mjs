import assert from 'node:assert/strict'
import { test } from 'node:test'
import { mutationRuns, quickTargetTests } from './local-mutation.mjs'

const ROTATION = 'com.example.backend.alerting.oncall.domain.OnCallRotation'
const POLICY = 'com.example.backend.alerting.alert.domain.EscalationPolicy'

test('first runs only the tests of the changed features, then every test if a mutant survives', () => {
  const runs = mutationRuns([ROTATION, POLICY])
  assert.deepEqual(
    runs.map((run) => run.name),
    ['tests of the same features', 'all tests'],
  )
  assert.deepEqual(runs[0].properties, [
    `-DtargetClasses=${ROTATION},${ROTATION}$*,${POLICY},${POLICY}$*`,
    '-DtargetTests=com.example.backend.alerting.alert.*,com.example.backend.alerting.oncall.*',
    '-DfailWhenNoMutations=false',
  ])
  assert.match(runs[1].properties[0], /^-DtargetClasses=com\.example\.backend\.shared\.domain\.Text,.*OnCallRotation\$\*/)
  assert.equal(runs[1].properties.length, 1)
})

test('a changed shared class is tested by every test at once, since shared code is tested from the features', () => {
  assert.equal(quickTargetTests(['com.example.backend.shared.domain.Text', ROTATION]), null)
  assert.deepEqual(
    mutationRuns(['com.example.backend.shared.domain.Text']).map((run) => run.name),
    ['all tests'],
  )
})
