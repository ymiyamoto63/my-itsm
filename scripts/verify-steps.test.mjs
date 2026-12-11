import assert from 'node:assert/strict'
import { test } from 'node:test'
import { isGitPush, verifySteps } from './verify-steps.mjs'

const names = (options) => verifySteps({ frontendInstalled: true, frontendBuilt: true, ...options }).map((step) => step.name)

test('runs only the checks that the changed paths need, and always the repository checks', () => {
  assert.deepEqual(names({ changedPaths: ['backend/src/main/java/A.java'] }), ['backend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['frontend/src/a.ts'] }), ['frontend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['scripts/a.mjs'] }), ['script tests', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['AGENTS.md'] }), ['repository checks'])
})

test('runs everything when the changed paths are unknown', () => {
  assert.deepEqual(names({ changedPaths: null }), ['backend', 'frontend', 'script tests', 'repository checks'])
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
