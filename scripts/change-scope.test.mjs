import assert from 'node:assert/strict'
import { test } from 'node:test'
import { changeScope, isDocumentationOnly } from './change-scope.mjs'

test('Markdown documents outside the code are documentation only', () => {
  assert.equal(isDocumentationOnly(['docs/roadmap.md', 'README.md', 'AGENTS.md', '.claude/skills/phase-review/SKILL.md']), true)
})

test('anything else changed means code changed', () => {
  assert.equal(isDocumentationOnly(['docs/roadmap.md', 'docs/openapi.json']), false)
  assert.equal(isDocumentationOnly(['docs/roadmap.md', 'scripts/roadmap.mjs']), false)
  assert.equal(isDocumentationOnly(['docs/roadmap.md', '.github/workflows/ci.yml']), false)
})

test('Markdown inside the backend or frontend counts as code', () => {
  assert.equal(isDocumentationOnly(['backend/src/test/resources/manual.md']), false)
  assert.equal(isDocumentationOnly(['frontend/README.md']), false)
})

test('an empty change runs everything', () => {
  assert.equal(isDocumentationOnly([]), false)
})

test('a run started by hand always runs everything', () => {
  assert.equal(changeScope({ event: 'workflow_dispatch', changedPaths: () => ['docs/roadmap.md'] }).code, true)
})

test('pull requests and pushes skip the code jobs for documentation only', () => {
  for (const event of ['pull_request', 'push']) {
    assert.equal(changeScope({ event, changedPaths: () => ['docs/roadmap.md'] }).code, false)
    assert.equal(changeScope({ event, changedPaths: () => ['docs/roadmap.md', 'compose.yaml'] }).code, true)
  }
})
