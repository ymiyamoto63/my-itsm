import assert from 'node:assert/strict'
import { test } from 'node:test'
import { recordCreations } from './db-schema.mjs'

test('a table keeps the migration that first created it', () => {
  const createdBy = {}
  recordCreations(createdBy, ['users'], 'V1__a.sql')
  recordCreations(createdBy, ['users', 'teams'], 'V2__b.sql')
  assert.deepEqual(createdBy, { users: 'V1__a.sql', teams: 'V2__b.sql' })
})

test('a table dropped and created again names the migration that created it again', () => {
  const createdBy = {}
  recordCreations(createdBy, ['users', 'departments'], 'V1__a.sql')
  recordCreations(createdBy, ['users'], 'V2__drop.sql')
  recordCreations(createdBy, ['users', 'departments'], 'V3__again.sql')
  assert.equal(createdBy.departments, 'V3__again.sql')
})
