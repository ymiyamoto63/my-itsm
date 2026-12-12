import assert from 'node:assert/strict'
import { test } from 'node:test'
import { evidenceKind, evidenceOf, readPlaywright, readSurefire, readTestEvents, renderEvidence } from './evidence.mjs'

const surefire = `<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.example.ATest">
  <testcase name="works" classname="com.example.ATest" time="0.1"/>
  <testcase name="breaks()" classname="com.example.ATest" time="0.1"><failure message="x">boom</failure></testcase>
  <testcase name="waits" classname="com.example.ATest" time="0"><skipped/></testcase>
  <testcase name="each(String)[1]" classname="com.example.ATest" time="0.1"/>
  <testcase name="each(String)[2]" classname="com.example.ATest" time="0.1"><error message="y"/></testcase>
  <testcase name="holds" classname="com.example.BPropertyTest$Inner" time="0.1"></testcase>
</testsuite>`

const playwright = {
  suites: [
    {
      title: 'a.spec.ts',
      file: 'a.spec.ts',
      specs: [{ title: 'a customer does it', file: 'a.spec.ts', tests: [{ status: 'expected' }] }],
      suites: [
        {
          title: 'group',
          file: 'a.spec.ts',
          specs: [
            { title: 'nested fails', file: 'a.spec.ts', tests: [{ status: 'unexpected' }] },
            { title: 'nested skips', file: 'a.spec.ts', tests: [{ status: 'skipped' }] },
          ],
        },
      ],
    },
  ],
}

const events = [
  { file: 'scripts/a-model.test.mjs', name: 'no state is stuck', status: 'passed' },
  { file: 'scripts/a-model.test.mjs', name: 'finds the race', status: 'failed' },
]
  .map((event) => JSON.stringify(event))
  .join('\n')

function allResults() {
  const results = new Map()
  readSurefire(surefire, results)
  readPlaywright(playwright, results)
  readTestEvents(events, results)
  return results
}

test('reads JUnit, Playwright and node test results by the references the requirements use', () => {
  assert.deepEqual(
    Object.fromEntries(allResults()),
    {
      'ATest#works': 'passed',
      'ATest#breaks': 'failed',
      'ATest#waits': 'skipped',
      'ATest#each': 'failed',
      'BPropertyTest#holds': 'passed',
      'frontend/e2e/a.spec.ts > a customer does it': 'passed',
      'frontend/e2e/a.spec.ts > nested fails': 'failed',
      'frontend/e2e/a.spec.ts > nested skips': 'skipped',
      'scripts/a-model.test.mjs > no state is stuck': 'passed',
      'scripts/a-model.test.mjs > finds the race': 'failed',
    },
  )
})

test('names the kind of evidence a test gives', () => {
  assert.equal(evidenceKind('ATest#works'), 'example')
  assert.equal(evidenceKind('BPropertyTest#holds'), 'property')
  assert.equal(evidenceKind('CustomerLeakTest#nothingLeaks'), 'sweep')
  assert.equal(evidenceKind('AnonymousSweepTest#asksToSignIn'), 'sweep')
  assert.equal(evidenceKind('frontend/e2e/a.spec.ts > a customer does it'), 'e2e')
  assert.equal(evidenceKind('scripts/a-model.test.mjs > no state is stuck'), 'model')
  assert.equal(evidenceKind('scripts/a.test.mjs > parses'), 'example')
})

test('fails a requirement whose test failed, was skipped or did not run', () => {
  const groups = [
    { id: 'R1-1-1', behavior: '動く', tests: ['ATest#works', 'frontend/e2e/a.spec.ts > a customer does it'] },
    { id: 'R1-1-2', behavior: '動く', tests: ['ATest#breaks', 'ATest#waits', 'ATest#gone'] },
    { id: 'I1', behavior: '崩れない', tests: ['BPropertyTest#holds', 'scripts/a-model.test.mjs > no state is stuck'] },
  ]
  const { problems, requirements } = evidenceOf(groups, allResults())
  assert.deepEqual(problems, [
    'R1-1-2: the test "ATest#breaks" 落ちた (failed) in this CI run; every test of a requirement must run and pass',
    'R1-1-2: the test "ATest#waits" 飛ばされた (skipped) in this CI run; every test of a requirement must run and pass',
    'R1-1-2: the test "ATest#gone" 走らなかった (missing) in this CI run; every test of a requirement must run and pass',
  ])
  assert.deepEqual(
    requirements.map(({ id, strongest }) => [id, strongest]),
    [
      ['R1-1-1', 'e2e'],
      ['R1-1-2', 'example'],
      ['I1', 'model'],
    ],
  )
})

test('reports each requirement with its evidence, the counts by strength and what it does not show', () => {
  const groups = [
    { id: 'I1', behavior: '崩れない', tests: ['BPropertyTest#holds'] },
    { id: 'R1-1-1', behavior: 'A | B\\C を選べる', tests: ['ATest#works'] },
  ]
  const report = renderEvidence({ ...evidenceOf(groups, allResults()), commit: 'abc123', run: 'https://example.com/runs/1' })
  assert.match(report, /確かめたコミット: abc123/)
  assert.match(report, /振る舞い 1 件、不変条件 1 件/)
  assert.match(report, /すべての要件のテストが、このコミットで走って通った/)
  assert.match(report, /\| プロパティテスト \| [^|]+ \| 1 \|/)
  assert.match(report, /\| R1-1-1 \| A \\\| B\\\\C を選べる \| API・単体の例: `ATest#works` \(通った\) \|/)
  assert.match(report, /## 不変条件\n\n\| ID \| 要件 \| 証拠 \|\n\|---\|---\|---\|\n\| I1 \|/)
  assert.match(report, /## この報告が示さないこと/)
})
