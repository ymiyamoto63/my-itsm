import assert from 'node:assert/strict'
import { test } from 'node:test'
import { redMainOf } from './main-runs.mjs'

const run = (conclusion, sha = 'abcdef0123') => ({ conclusion, head_sha: sha, html_url: `https://github.com/o/r/actions/runs/${sha}` })

test('a failed latest run of main stops the pull request with the commit and the run', () => {
  assert.deepEqual(redMainOf({ workflow_runs: [run('failure', '2ec6201aaa'), run('success')] }), [
    'main の CI が 2ec6201 で落ちている (https://github.com/o/r/actions/runs/2ec6201aaa)。直す PR にラベル full-ci を付け、E2E まで流して直す',
  ])
})

test('a green latest run of main lets the pull request through', () => {
  assert.deepEqual(redMainOf({ workflow_runs: [run('success'), run('failure')] }), [])
  assert.deepEqual(redMainOf({ workflow_runs: [] }), [])
})

test('skips cancelled runs and looks at the latest one that finished', () => {
  assert.deepEqual(redMainOf({ workflow_runs: [run('cancelled'), run('failure', '1234567xyz')] }).length, 1)
  assert.deepEqual(redMainOf({ workflow_runs: [run('cancelled'), run('success')] }), [])
})
