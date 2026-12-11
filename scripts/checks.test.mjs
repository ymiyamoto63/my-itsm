import assert from 'node:assert/strict'
import { test } from 'node:test'
import { checkScripts, report } from './checks.mjs'

test('runs every check script and nothing else', () => {
  assert.deepEqual(checkScripts(['roadmap.mjs', 'check-roadmap.mjs', 'check-a.test.mjs', 'check-no-comments.mjs', 'fail-on-warnings.sh']), ['check-no-comments.mjs', 'check-roadmap.mjs'])
})

test('shows only the output of the checks that failed, so that a passing run costs one line', () => {
  assert.equal(
    report([
      { script: 'check-a.mjs', status: 0, output: 'noise\n' },
      { script: 'check-b.mjs', status: 1, output: 'first problem\n\nsecond problem\n' },
      { script: 'check-c.mjs', status: null, output: '' },
    ]),
    ['✗ check-b.mjs', '  first problem', '  second problem', '✗ check-c.mjs', '1/3 のチェックが通った'].join('\n'),
  )
  assert.equal(report([{ script: 'check-a.mjs', status: 0, output: 'noise' }]), '1/1 のチェックが通った')
})
