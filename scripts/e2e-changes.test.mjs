import assert from 'node:assert/strict'
import { test } from 'node:test'
import { changedSpecs, e2eChangeProblems } from './e2e-changes.mjs'

const change = (status, path) => ({ status, path })

test('a screen change without an E2E change fails', () => {
  const problems = e2eChangeProblems([change('M', 'frontend/src/features/request/RequestPage.vue')])
  assert.equal(problems.length, 1)
  assert.match(problems[0], /RequestPage\.vue/)
})

test('a screen change with a changed or added E2E spec passes', () => {
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('M', 'frontend/e2e/portal.spec.ts')]), [])
  assert.deepEqual(e2eChangeProblems([change('A', 'frontend/src/New.vue'), change('A', 'frontend/e2e/new.spec.ts')]), [])
})

test('a deleted spec or a changed fixture does not count as an E2E change', () => {
  assert.equal(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('D', 'frontend/e2e/old.spec.ts')]).length, 1)
  assert.equal(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('M', 'frontend/e2e/fixtures.ts')]).length, 1)
})

test('deleted screens and non-screen files need no E2E change', () => {
  assert.deepEqual(e2eChangeProblems([change('D', 'frontend/src/Old.vue')]), [])
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/app/manual-messages.ts'), change('M', 'backend/pom.xml')]), [])
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/App.test.ts')]), [])
})

test('changed specs leave out deleted specs and other files', () => {
  assert.deepEqual(
    changedSpecs([change('M', 'frontend/e2e/a.spec.ts'), change('D', 'frontend/e2e/b.spec.ts'), change('A', 'frontend/e2e/fixtures.ts'), change('A', 'frontend/e2e/c.spec.ts')]),
    ['frontend/e2e/a.spec.ts', 'frontend/e2e/c.spec.ts'],
  )
})
