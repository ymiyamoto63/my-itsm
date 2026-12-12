import assert from 'node:assert/strict'
import { test } from 'node:test'
import { isGitPush, rewrittenProblem, verifySteps } from './verify-steps.mjs'

const names = (options) => verifySteps({ frontendInstalled: true, frontendBuilt: true, ...options }).map((step) => step.name)

test('runs only the checks that the changed paths need, and always the repository checks', () => {
  assert.deepEqual(names({ changedPaths: ['backend/src/main/java/A.java'] }), ['backend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['frontend/src/a.ts'] }), ['frontend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['scripts/a.mjs'] }), ['script tests', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['AGENTS.md'] }), ['repository checks'])
})

test('runs the changed E2E specs against a locally started app', () => {
  const steps = verifySteps({ changedPaths: ['frontend/src/A.vue', 'frontend/e2e/a.spec.ts', 'frontend/e2e/fixtures.ts'], frontendInstalled: true, frontendBuilt: true })
  assert.deepEqual(
    steps.map((step) => step.name),
    ['frontend', 'e2e', 'repository checks'],
  )
  assert.match(steps[1].command, /node scripts\/local-e2e\.mjs frontend\/e2e\/a\.spec\.ts$/)
})

test('runs everything when the changed paths are unknown', () => {
  assert.deepEqual(names({ changedPaths: null }), ['backend', 'frontend', 'script tests', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['frontend/e2e/fixtures.ts'] }), ['frontend', 'repository checks'])
})

test('installs and builds the frontend that the repository checks read', () => {
  assert.deepEqual(names({ changedPaths: [], frontendInstalled: false, frontendBuilt: false }), ['frontend install', 'frontend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: [], frontendBuilt: false }), ['frontend', 'repository checks'])
})

test('recognizes a git push inside a shell command', () => {
  assert.equal(isGitPush('git push -u origin work'), true)
  assert.equal(isGitPush('cd repo && git push origin work'), true)
  assert.equal(isGitPush('git -C repo push'), true)
  assert.equal(isGitPush('git status'), false)
  assert.equal(isGitPush('echo git pushes'), false)
  assert.equal(isGitPush('git fetch origin push-branch'), false)
})

test('fails a run whose steps rewrote the working tree, so that unformatted commits are not recorded as verified', () => {
  assert.equal(rewrittenProblem('tree-a', 'tree-a'), null)
  assert.match(rewrittenProblem('tree-a', 'tree-b'), /^verify rewrote files .* commit them, and run node scripts\/verify\.mjs again$/)
})
