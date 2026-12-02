import assert from 'node:assert/strict'
import { test } from 'node:test'
import { erGraph, h, isAssociation, keysOf, relationshipsOf, renderDbDesign } from './db-design.mjs'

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

test('a foreign key that also holds the tenant is at most one child when its own column is unique', () => {
  const scoped = {
    ...groups,
    columns: [...groups.columns, column('tenant_id')],
    constraints: [foreignKey('groups_profile_id_fkey', ['profile_id', 'tenant_id'], 'users', 'c')],
  }

  assert.equal(relationshipsOf([scoped, users]).find((r) => r.name === 'groups_profile_id_fkey').childEnd, 'zeroOrOne')
})

test('the layout input leaves out the edge from each table to its tenant', () => {
  const owned = { ...members, columns: [...members.columns, column('tenant_id')], constraints: [foreignKey('members_tenant_id_fkey', ['tenant_id'], 'tenants', 'c')] }
  const tenants = { name: 'tenants', createdBy: 'V71__add_tenants.sql', columns: [column('id')], constraints: [primaryKey('tenants', ['id'])], indexes: [] }

  assert.deepEqual(erGraph([owned, tenants]).edges, [])
})

test('a table whose primary key is made of its foreign keys is an association', () => {
  assert.deepEqual(tables.map(isAssociation), [false, true, false])
})

test('columns are marked as primary, foreign or both', () => {
  assert.deepEqual(keysOf(members), { group_id: 'PF', user_id: 'PF' })
  assert.deepEqual(keysOf(groups), { id: 'PK', owner_id: 'FK', profile_id: 'FK' })
})

test('the layout input links every parent to its children', () => {
  const graph = erGraph(tables)

  assert.deepEqual(
    graph.children.map((node) => node.id),
    ['groups', 'members', 'users'],
  )
  assert.deepEqual(
    graph.edges.map((edge) => [edge.sources[0], edge.targets[0]]),
    [
      ['users', 'groups'],
      ['users', 'groups'],
      ['groups', 'members'],
      ['users', 'members'],
    ],
  )
})

test('markup in names is escaped', () => {
  assert.equal(h(`<a href="x">'&'</a>`), '&lt;a href=&quot;x&quot;&gt;&#39;&amp;&#39;&lt;/a&gt;')
})

test('the page shows each table, its relationships and the latest migration', () => {
  const graph = erGraph(tables)
  const layout = {
    width: 600,
    height: 400,
    children: graph.children.map((node, i) => ({ ...node, x: i * 200, y: 0 })),
    edges: graph.edges.map((edge) => ({
      ...edge,
      sections: [{ startPoint: { x: 0, y: 0 }, bendPoints: [{ x: 5, y: 0 }], endPoint: { x: 10, y: 0 } }],
    })),
  }

  const page = renderDbDesign({ migration: 'V3__create_groups.sql', tables }, layout)

  assert.match(page, /<code>V3__create_groups\.sql<\/code> まで/)
  assert.match(page, /テーブル 3、リレーション 4/)
  for (const table of tables) assert.match(page, new RegExp(`<section class="table" id="table-${table.name}">`))
  assert.match(page, /marker-start="url\(#end-zeroOrOne\)" marker-end="url\(#end-zeroOrMany\)"/)
  assert.match(page, /<path d="M0 0 L5 0 L10 0"/)
  assert.match(page, /<td><code>owner_id<\/code> → <code>id<\/code><\/td><td><code>SET NULL<\/code><\/td>/)
  assert.match(page, /<span class="tag">中間テーブル<\/span>/)
  assert.match(page, /CREATE INDEX groups_owner ON t USING btree/)
})
