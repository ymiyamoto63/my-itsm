import assert from 'node:assert/strict'
import { test } from 'node:test'
import { relationshipsOf } from './db-relationships.mjs'

const column = (name, notNull = true, type = 'uuid') => ({ name, type, notNull, default: null, identity: false, generated: false })
const primaryKey = (table, columns) => ({ name: `${table}_pkey`, kind: 'p', columns, references: null, definition: `PRIMARY KEY (${columns.join(', ')})` })
const index = (name, columns, unique = false) => ({ name, unique, primary: false, columns, partial: false, expression: false, constraint: false, definition: `CREATE INDEX ${name} ON public.t USING btree (${columns.join(', ')})` })
const foreignKey = (name, columns, table, onDelete = 'a') => ({
  name,
  kind: 'f',
  columns,
  references: { table, columns: ['id'], onDelete, onUpdate: 'a' },
  definition: `FOREIGN KEY (${columns.join(', ')}) REFERENCES ${table}(id)`,
})

const users = {
  name: 'users',
  createdBy: 'V2__create_users.sql',
  columns: [column('id'), column('email', true, 'text')],
  constraints: [primaryKey('users', ['id'])],
  indexes: [{ ...index('users_pkey', ['id'], true), primary: true, constraint: true }],
}
const groups = {
  name: 'groups',
  createdBy: 'V3__create_groups.sql',
  columns: [column('id'), column('owner_id', false), column('profile_id')],
  constraints: [
    primaryKey('groups', ['id']),
    foreignKey('groups_owner_id_fkey', ['owner_id'], 'users', 'n'),
    foreignKey('groups_profile_id_fkey', ['profile_id'], 'users', 'c'),
  ],
  indexes: [index('groups_owner', ['owner_id']), index('groups_profile_key', ['profile_id'], true)],
}
const members = {
  name: 'members',
  createdBy: 'V3__create_groups.sql',
  columns: [column('group_id'), column('user_id')],
  constraints: [
    primaryKey('members', ['group_id', 'user_id']),
    foreignKey('members_group_id_fkey', ['group_id'], 'groups', 'c'),
    foreignKey('members_user_id_fkey', ['user_id'], 'users', 'c'),
  ],
  indexes: [index('members_user', ['user_id'])],
}
const tables = [groups, members, users]

test('a nullable foreign key makes the parent optional and a unique one makes the child at most one', () => {
  const byName = Object.fromEntries(relationshipsOf(tables).map((r) => [r.name, r]))

  assert.deepEqual(
    [byName.groups_owner_id_fkey.parentEnd, byName.groups_owner_id_fkey.childEnd, byName.groups_owner_id_fkey.onDelete],
    ['zeroOrOne', 'zeroOrMany', 'SET NULL'],
  )
  assert.deepEqual(
    [byName.groups_profile_id_fkey.parentEnd, byName.groups_profile_id_fkey.childEnd, byName.groups_profile_id_fkey.onDelete],
    ['one', 'zeroOrOne', 'CASCADE'],
  )
})

test('a partial unique index does not make the child at most one', () => {
  const partial = { ...groups, indexes: [{ ...index('groups_profile_key', ['profile_id'], true), partial: true }] }

  assert.equal(relationshipsOf([partial, users]).find((r) => r.name === 'groups_profile_id_fkey').childEnd, 'zeroOrMany')
})
