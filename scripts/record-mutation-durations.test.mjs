import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { SHARD_OVERHEAD_SECONDS } from './mutation-scope.mjs'
import { DURATIONS_PATH, durationsOfRun, mergedDurations } from './record-mutation-durations.mjs'

const MAIN = 'backend/src/main/java/com/example/backend/'

function job(name, seconds, conclusion = 'success') {
  const started = Date.parse('2026-12-06T00:00:00Z')
  return {
    name,
    conclusion,
    steps: [
      { name: 'Run actions/checkout', started_at: new Date(started).toISOString(), completed_at: new Date(started + 1000).toISOString() },
      {
        name: 'Run ../scripts/fail-on-warnings.sh ./mvnw -B test-compile org.pitest:pitest-maven:mutationCoverage',
        started_at: new Date(started).toISOString(),
        completed_at: new Date(started + seconds * 1000).toISOString(),
      },
    ],
  }
}

test('records the mutation time of every successful shard of a run, under the old and the new job names', () => {
  const sources = [`${MAIN}platform/a/A.java`, `${MAIN}platform/b/B.java`, `${MAIN}platform/c/C.java`]
  const jobs = [
    job('Backend mutation testing (platform.a + platform.b, at least 95% of the mutants killed)', SHARD_OVERHEAD_SECONDS + 100),
    job('Backend mutation testing (platform.c, every mutant must be killed)', SHARD_OVERHEAD_SECONDS + 100, 'failure'),
    job('Backend (format, Error Prone, NullAway, ArchUnit, tests)', 1000),
  ]
  assert.deepEqual(durationsOfRun(jobs, sources), { 'platform.a': 50, 'platform.b': 50 })
})

test('keeps the recorded units a run did not measure and sorts the units', () => {
  assert.deepEqual(JSON.stringify(mergedDurations({ 'platform.z': 1, 'platform.b': 2 }, { 'platform.b': 3, 'platform.a': 4 })), JSON.stringify({ 'platform.a': 4, 'platform.b': 3, 'platform.z': 1 }))
})

test('the recorded durations are whole seconds, sorted by unit', () => {
  const durations = JSON.parse(readFileSync(DURATIONS_PATH, 'utf8'))
  assert.deepEqual(Object.keys(durations), Object.keys(durations).sort())
  for (const seconds of Object.values(durations)) assert.ok(Number.isInteger(seconds) && seconds >= 0)
})
