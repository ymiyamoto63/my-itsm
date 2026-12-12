import assert from 'node:assert/strict'
import { test } from 'node:test'
import { localE2e, notYetPassed, passKey, reusableInstance, specArguments } from './local-e2e.mjs'

test('passes existing specs relative to the frontend and drops deleted ones', () => {
  assert.deepEqual(specArguments(['frontend/e2e/portal.spec.ts', 'frontend/e2e/deleted-long-ago.spec.ts']), ['e2e/portal.spec.ts'])
})

test('starts nothing when no changed spec exists', () => {
  assert.equal(localE2e(['frontend/e2e/deleted-long-ago.spec.ts']), true)
})

test('runs again only the specs that have not passed on the same frontend and backend', () => {
  const tree = { frontend: 'f1', backend: 'b1' }
  const passed = new Set([passKey('e2e/a.spec.ts', tree), passKey('e2e/b.spec.ts', { frontend: 'f0', backend: 'b1' })])
  assert.deepEqual(notYetPassed(['e2e/a.spec.ts', 'e2e/b.spec.ts', 'e2e/c.spec.ts'], tree, passed), ['e2e/b.spec.ts', 'e2e/c.spec.ts'])
})

test('reuses a running dev instance only when the backend has not changed since it started', () => {
  const env = 'MODE=dev\nBASE_URL=http://localhost:5173/\nCOMMIT=abc\n'
  assert.equal(reusableInstance(env, () => false), true)
  assert.equal(reusableInstance(env, () => true), false)
  assert.equal(reusableInstance(env.replace('MODE=dev', 'MODE=compose'), () => false), false)
  assert.equal(reusableInstance(null, () => false), false)
})
