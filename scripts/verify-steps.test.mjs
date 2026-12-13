import assert from 'node:assert/strict'
import { test } from 'node:test'
import { isGitPush, rewrittenProblem, verifySteps } from './verify-steps.mjs'

const names = (options) => verifySteps({ frontendInstalled: true, frontendBuilt: true, exists: () => true, ...options }).map((step) => step.name)

test('runs only the checks that the changed paths need, and always the repository checks', () => {
  assert.deepEqual(names({ changedPaths: ['backend/pom.xml'] }), ['backend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['frontend/src/a.ts'] }), ['frontend', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['scripts/a.mjs'] }), ['script tests', 'repository checks'])
  assert.deepEqual(names({ changedPaths: ['AGENTS.md'] }), ['repository checks'])
})

test('mutates only the changed backend classes and the classes whose tests changed', () => {
  const steps = verifySteps({
    changedPaths: [
      'backend/src/main/java/com/example/backend/request/core/domain/Request.java',
      'backend/src/test/java/com/example/backend/request/core/domain/RequestNumberTest.java',
      'backend/src/main/java/com/example/backend/request/core/domain/Gone.java',
    ],
    frontendInstalled: true,
    frontendBuilt: true,
    exists: (path) => !path.endsWith('Gone.java'),
  })
  assert.deepEqual(
    steps.map((step) => step.name),
    ['backend', 'mutation testing of the changed classes', 'repository checks'],
  )
  assert.equal(
    steps[1].command,
    'node scripts/local-mutation.mjs com.example.backend.request.core.domain.Request com.example.backend.request.core.domain.RequestNumber',
  )
  assert.doesNotMatch(steps[1].command, /Gone/)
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

test('runs only the fast steps before a push, leaving the tests, mutation testing and E2E to verify.mjs and CI', () => {
  const quick = (options) => names({ quick: true, ...options })
  assert.deepEqual(
    quick({ changedPaths: ['backend/src/main/java/com/example/backend/request/core/domain/Request.java', 'frontend/src/A.vue', 'frontend/e2e/a.spec.ts', 'scripts/a.mjs'] }),
    ['backend compile', 'frontend lint and build', 'script tests', 'repository checks'],
  )
  assert.deepEqual(quick({ changedPaths: ['AGENTS.md'] }), ['repository checks'])
  assert.deepEqual(quick({ changedPaths: [], frontendInstalled: false, frontendBuilt: false }), ['frontend install', 'frontend lint and build', 'repository checks'])
  assert.match(verifySteps({ changedPaths: ['backend/pom.xml'], frontendInstalled: true, frontendBuilt: true, quick: true })[0].command, /spotless:apply test-compile$/)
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
