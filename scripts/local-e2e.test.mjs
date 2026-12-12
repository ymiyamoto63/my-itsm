import assert from 'node:assert/strict'
import { test } from 'node:test'
import { localE2e, specArguments } from './local-e2e.mjs'

test('passes existing specs relative to the frontend and drops deleted ones', () => {
  assert.deepEqual(specArguments(['frontend/e2e/portal.spec.ts', 'frontend/e2e/deleted-long-ago.spec.ts']), ['e2e/portal.spec.ts'])
})

test('starts nothing when no changed spec exists', () => {
  assert.equal(localE2e(['frontend/e2e/deleted-long-ago.spec.ts']), true)
})
