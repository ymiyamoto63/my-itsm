import assert from 'node:assert/strict'
import { test } from 'node:test'
import { failureExcerpt, failuresToShow, jobIdOf, repositoryOf } from './ci-logs.mjs'

test('reads the repository from the remote URL of a clone or a proxy', () => {
  assert.equal(repositoryOf('https://github.com/owner/repo.git\n'), 'owner/repo')
  assert.equal(repositoryOf('git@github.com:owner/my-repo'), 'owner/my-repo')
  assert.equal(repositoryOf('http://proxy@127.0.0.1:1234/git/owner/repo'), 'owner/repo')
  assert.equal(repositoryOf(''), null)
})

test('reads the job from the details URL of a GitHub Actions check', () => {
  assert.equal(jobIdOf('https://github.com/owner/repo/actions/runs/12/job/345'), '345')
  assert.equal(jobIdOf('https://example.test/check/1'), null)
  assert.equal(jobIdOf(undefined), null)
})

test('keeps the failing step up to its first error, and every error with its details, without timestamps', () => {
  const log = [
    `${String.fromCharCode(0xfeff)}2026-12-11T10:00:00.0000000Z ##[group]Run npm ci`,
    '2026-12-11T10:00:00.1000000Z install output',
    '2026-12-11T10:00:00.2000000Z ##[group]Run npm test',
    ...Array.from({ length: 10 }, (_, index) => `2026-12-11T10:00:00.1234567Z line ${index}`),
    '2026-12-11T10:00:00.5000000Z   ✓  12 [chromium] › a passing test',
    '2026-12-11T10:00:00.5000000Z |■■■■   |  10% of 2.2 MiB',
    '2026-12-11T10:00:00.5000000Z Tests run: 4, Failures: 0, Errors: 0, Skipped: 0',
    '2026-12-11T10:00:01.0000000Z ##[error]  1) first',
    '    Error: expected 1',
    '2026-12-11T10:00:02.0000000Z after',
    '2026-12-11T10:00:03.0000000Z ##[error]second',
    '2026-12-11T10:00:04.0000000Z ##[error]second',
  ].join('\n')
  assert.equal(failureExcerpt(log, { before: 2 }), ['line 8', 'line 9', '##[error]  1) first\n    Error: expected 1', '##[error]second'].join('\n'))
  assert.equal(failureExcerpt(log).split('\n')[0], 'line 0')
})

test('falls back to the end of the log when no step reported an error', () => {
  assert.equal(failureExcerpt(['a', 'b', 'c'].map((line) => `2026-12-11T10:00:00.0000000Z ${line}`).join('\n'), { before: 2 }), 'b\nc')
})

test('leaves out the gate job, which only says that another job failed', () => {
  const runs = [
    { name: 'CI passed', conclusion: 'failure' },
    { name: 'Backend', conclusion: 'failure' },
    { name: 'E2E', conclusion: 'timed_out' },
    { name: 'Frontend', conclusion: 'success' },
    { name: 'Old', conclusion: 'cancelled' },
  ]
  assert.deepEqual(failuresToShow(runs, 'CI passed').map((run) => run.name), ['Backend', 'E2E'])
  assert.deepEqual(failuresToShow([runs[0]], 'CI passed').map((run) => run.name), ['CI passed'])
})
