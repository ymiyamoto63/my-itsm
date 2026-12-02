import assert from 'node:assert/strict'
import { test } from 'node:test'
import { migrationProblems, versionOf } from './migrations.mjs'

const dir = 'backend/src/main/resources/db/migration/'
const applied = [`${dir}V1__init.sql`, `${dir}V2__add_users.sql`]

test('reads the version from a migration name', () => {
  assert.equal(versionOf(`${dir}V12__add_plans.sql`), 12)
  assert.equal(versionOf(`${dir}R__seed.sql`), null)
  assert.equal(versionOf(`${dir}V3_missing_underscore.sql`), null)
})

test('accepts a new migration after the applied ones', () => {
  assert.deepEqual(migrationProblems(applied, [{ status: 'A', path: `${dir}V3__add_plans.sql` }]), [])
  assert.deepEqual(
    migrationProblems(applied, [
      { status: 'A', path: `${dir}V3__add_plans.sql` },
      { status: 'A', path: `${dir}V4__add_risks.sql` },
    ]),
    [],
  )
})

test('rejects editing or deleting an applied migration', () => {
  assert.equal(migrationProblems(applied, [{ status: 'M', path: `${dir}V2__add_users.sql` }]).length, 1)
  assert.equal(migrationProblems(applied, [{ status: 'D', path: `${dir}V1__init.sql` }]).length, 1)
})

test('rejects a new migration that is badly named, reuses a version or goes back in time', () => {
  assert.match(migrationProblems(applied, [{ status: 'A', path: `${dir}add_plans.sql` }])[0], /name a migration/)
  assert.match(migrationProblems(applied, [{ status: 'A', path: `${dir}V2__again.sql` }])[0], /is taken by/)
  assert.match(
    migrationProblems([`${dir}V1__init.sql`, `${dir}V3__later.sql`], [{ status: 'A', path: `${dir}V2__between.sql` }])[0],
    /must be higher than the applied V3/,
  )
  assert.match(
    migrationProblems(applied, [
      { status: 'A', path: `${dir}V3__one.sql` },
      { status: 'A', path: `${dir}V3__two.sql` },
    ])[0],
    /is taken by/,
  )
})

test('lets a repeatable migration be added and changed, since it reruns whenever it changes', () => {
  const withRepeatable = [...applied, `${dir}R__roles.sql`]
  assert.deepEqual(migrationProblems(applied, [{ status: 'A', path: `${dir}R__roles.sql` }]), [])
  assert.deepEqual(migrationProblems(withRepeatable, [{ status: 'M', path: `${dir}R__roles.sql` }]), [])
})
