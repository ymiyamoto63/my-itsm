import assert from 'node:assert/strict'
import { test } from 'node:test'
import { CANARY, failFirstOutcome, newRequirementTests, readSurefire, surefireSelector } from './fail-first.mjs'
import { javaTestMethods } from './requirements.mjs'

const declared = (id, test) => ({ id, behavior: null, test, where: `${test.split('#')[0]}.java` })
const tests = [declared('R1-1-1', 'ATest#adds'), declared('R1-1-2', 'ATest#limits'), declared('I1', 'BTest#holds')]

test('picks the requirement tests that the base commit does not have', () => {
  const base = new Set(javaTestMethods('    @Test\n    void holds() {}\n    private void adds() {}', 'BTest.java'))
  assert.deepEqual(base, new Set(['BTest#holds']))
  const picked = newRequirementTests(
    [...tests, declared('R1-1-3', 'frontend/e2e/a.spec.ts > a customer does it')],
    new Set([...base, 'ATest#limits']),
  )
  assert.deepEqual(
    picked.map(({ test }) => test),
    ['ATest#adds'],
  )
})

test('leaves out new tests of behavior that the code had before the change', () => {
  const picked = newRequirementTests(
    [declared('R69-0-1', 'CTest#keeps'), declared('R69-1-1', 'CTest#adds'), declared('R69-0-1x', 'CTest#odd')],
    new Set(),
  )
  assert.deepEqual(
    picked.map(({ test }) => test),
    ['CTest#adds', 'CTest#odd'],
  )
})

test('runs the picked tests and the canary in one surefire selection', () => {
  assert.equal(surefireSelector(tests), `ATest#adds+limits,BTest#holds,${CANARY}`)
})

test('accepts new tests that fail on the code before the change', () => {
  const results = new Map([
    [CANARY, 'passed'],
    ['ATest#adds', 'failed'],
    ['ATest#limits', 'failed'],
    ['BTest#holds', 'failed'],
  ])
  assert.deepEqual(failFirstOutcome(tests, { compiled: true, results }).problems, [])
  assert.deepEqual(failFirstOutcome(tests, { compiled: false, results: new Map() }), {
    problems: [],
    lines: tests.map(({ id, test }) => `${id} ${test}: 落ちた (変更前のコードでは、テストがコンパイルできない)`),
  })
})

test('rejects a new test that passes or does not run before the change', () => {
  const results = new Map([
    [CANARY, 'passed'],
    ['ATest#adds', 'passed'],
    ['ATest#limits', 'skipped'],
    ['BTest#holds', 'failed'],
  ])
  assert.deepEqual(failFirstOutcome(tests, { compiled: true, results }).problems, [
    'ATest.java: ATest#adds (R1-1-1) passes on the code before this change, so it does not show the new behavior; make it check what the change adds',
    'ATest.java: ATest#limits (R1-1-2) did not run on the code before this change (skipped)',
  ])
})

test('proves nothing when the application did not start before the change', () => {
  const results = new Map([
    [CANARY, 'failed'],
    ['ATest#adds', 'failed'],
    ['ATest#limits', 'failed'],
    ['BTest#holds', 'failed'],
  ])
  const { problems } = failFirstOutcome(tests, { compiled: true, results })
  assert.equal(problems.length, 1)
  assert.match(problems[0], /did not pass on the code before this change \(failed\), so the application or its database did not start/)
})

test('reads surefire results by the references that requirements use', () => {
  const results = new Map()
  readSurefire(
    `<testsuite>
  <testcase name="works" classname="com.example.ATest" time="0.1"/>
  <testcase name="breaks()" classname="com.example.ATest"><failure message="x">boom</failure></testcase>
  <testcase name="waits" classname="com.example.ATest"><skipped/></testcase>
  <testcase name="each(String)[1]" classname="com.example.ATest"/>
  <testcase name="each(String)[2]" classname="com.example.ATest"><error message="y"/></testcase>
  <testcase name="holds" classname="com.example.BPropertyTest$Inner"></testcase>
</testsuite>`,
    results,
  )
  assert.deepEqual(Object.fromEntries(results), {
    'ATest#works': 'passed',
    'ATest#breaks': 'failed',
    'ATest#waits': 'skipped',
    'ATest#each': 'failed',
    'BPropertyTest#holds': 'passed',
  })
})
