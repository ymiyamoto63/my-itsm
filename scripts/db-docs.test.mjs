import assert from 'node:assert/strict'
import { test } from 'node:test'
import { erDiagram, logicalDesignProblems, parseLogicalDesign, renderPhysicalDesign, withErDiagrams } from './db-docs.mjs'

const column = (name, notNull = true, type = 'uuid', defaultValue = null) => ({ name, type, notNull, default: defaultValue, identity: false, generated: false })
const primaryKey = (table, columns) => ({ name: `${table}_pkey`, kind: 'p', columns, references: null, definition: `PRIMARY KEY (${columns.join(', ')})` })
const foreignKey = (name, columns, table, onDelete = 'a') => ({
  name,
  kind: 'f',
  columns,
  references: { table, columns: ['id'], onDelete, onUpdate: 'a' },
  definition: `FOREIGN KEY (${columns.join(', ')}) REFERENCES ${table}(id)`,
})
const pkeyIndex = (table, columns) => ({
  name: `${table}_pkey`,
  unique: true,
  primary: true,
  columns,
  partial: false,
  expression: false,
  constraint: true,
  definition: `CREATE UNIQUE INDEX ${table}_pkey ON public.${table} USING btree (${columns.join(', ')})`,
})

const schema = {
  migration: 'V3__create_groups.sql',
  tables: [
    {
      name: 'groups',
      createdBy: 'V3__create_groups.sql',
      columns: [column('id', true, 'uuid', 'uuidv7()'), column('owner_id', false), column('name', true, 'text')],
      constraints: [
        primaryKey('groups', ['id']),
        foreignKey('groups_owner_id_fkey', ['owner_id'], 'users', 'n'),
        { name: 'groups_name_shape', kind: 'c', columns: ['name'], references: null, definition: "CHECK ((name ~ '^(a|b)$'::text))" },
      ],
      indexes: [pkeyIndex('groups', ['id'])],
    },
    {
      name: 'users',
      createdBy: 'V2__create_users.sql',
      columns: [column('id'), column('email', true, 'text')],
      constraints: [primaryKey('users', ['id'])],
      indexes: [pkeyIndex('users', ['id'])],
    },
  ],
}

const logicalText = `# 論理設計書

## 共通の方針

- 方針

## 利用者

利用者の節。

### 利用者 (\`users\`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 利用者 ID | \`id\` | |
| メールアドレス | \`email\` | 一意 |

## グループ

### グループ (\`groups\`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| グループ ID | \`id\` | |
| 持ち主 | \`owner_id\` | |
| 名前 | \`name\` | |
`

test('parses areas, entities and attributes, ignoring sections without entities', () => {
  const logical = parseLogicalDesign(logicalText)
  assert.deepEqual(logical.areas, [
    { name: '利用者', tables: ['users'] },
    { name: 'グループ', tables: ['groups'] },
  ])
  assert.deepEqual(logical.entities[0], {
    name: '利用者',
    table: 'users',
    area: '利用者',
    attributes: [
      { name: '利用者 ID', column: 'id' },
      { name: 'メールアドレス', column: 'email' },
    ],
  })
})

test('a logical design that covers every table and column has no problems', () => {
  assert.deepEqual(logicalDesignProblems(schema, parseLogicalDesign(logicalText)), [])
})

test('reports tables and columns that the logical design misses or invents', () => {
  const text = logicalText
    .replace('| 名前 | `name` | |\n', '| 色 | `color` | |\n| 色 | `color` | |\n')
    .replace('### 利用者 (`users`)', '### 利用者 (`people`)')
  assert.deepEqual(logicalDesignProblems(schema, parseLogicalDesign(text)), [
    'docs/db/logical-design.md: 実体 グループ (groups) に列 name の属性がない',
    'docs/db/logical-design.md: 実体 グループ (groups) の属性 color は表にない列',
    'docs/db/logical-design.md: 実体 グループ (groups) の属性 color が 2 回以上ある',
    'docs/db/logical-design.md: 表 users の実体がない。### <論理名> (`users`) の節と属性の表を足す',
    'docs/db/logical-design.md: 実体 利用者 の表 people はマイグレーションにない',
  ])
})

test('reports entities written twice or outside an area', () => {
  const text = `### 利用者 (\`users\`)\n\n| 利用者 ID | \`id\` | |\n| メールアドレス | \`email\` | |\n\n${logicalText}`
  const problems = logicalDesignProblems(schema, parseLogicalDesign(text))
  assert.ok(problems.includes('docs/db/logical-design.md: 表 users の実体が 2 回以上ある'))
  assert.ok(problems.includes('docs/db/logical-design.md: 実体 利用者 (users) が主題領域 (## の節) の中にない'))
})

test('draws the relationships of an area with logical names and cardinality', () => {
  const logical = parseLogicalDesign(logicalText)
  assert.equal(
    erDiagram(logical.areas[1], schema, logical),
    ['erDiagram', '    groups["グループ"]', '    users["利用者"]', '    users |o--o{ groups : "持ち主"'].join('\n'),
  )
})

test('inserts the ER diagrams before the first entity and replaces them on later runs', () => {
  const logical = parseLogicalDesign(logicalText)
  const once = withErDiagrams(logicalText, schema, logical)
  assert.match(once, /利用者の節。\n\n```mermaid\nerDiagram\n {4}users\["利用者"\]\n```\n\n### 利用者/)
  assert.match(once, /## グループ\n\n```mermaid\nerDiagram\n[\s\S]*?```\n\n### グループ/)
  assert.equal(withErDiagrams(once, schema, logical), once)
  const stale = once.replace('users |o--o{ groups : "持ち主"', 'users ||--o{ groups : "古い"')
  assert.equal(withErDiagrams(stale, schema, parseLogicalDesign(stale)), once)
})

test('renders every table with logical names, keys, constraints and indexes', () => {
  const physical = renderPhysicalDesign(schema, parseLogicalDesign(logicalText), 'postgres:18.7-alpine')
  assert.match(physical, /\| 最新のマイグレーション \| `V3__create_groups.sql` \|/)
  assert.match(physical, /\| \[`groups`\]\(#groups\) \| グループ \| グループ \| `V3__create_groups.sql` \|/)
  assert.match(physical, /\| 1 \| `id` \| グループ ID \| `uuid` \| NOT NULL \| `uuidv7\(\)` \| PK \|/)
  assert.match(physical, /\| 2 \| `owner_id` \| 持ち主 \| `uuid` \| NULL \| {2}\| FK \|/)
  assert.match(physical, /\| `groups_name_shape` \| 検査 \| `CHECK \(\(name ~ '\^\(a\\\|b\)\$'::text\)\)` \|/)
  assert.match(physical, /\| `groups_pkey` \| 一意 \| 制約 \| `btree \(id\)` \|/)
  assert.ok(physical.indexOf('## 利用者') < physical.indexOf('## グループ'))
})

test('lists tables missing from the logical design in their own section', () => {
  const physical = renderPhysicalDesign(schema, parseLogicalDesign(''), 'postgres:18.7-alpine')
  assert.match(physical, /## 論理設計書にない表\n\n### groups\n\n論理名: \(論理設計書にない\)/)
})

test('treats the tenant column as a common attribute and leaves the tenant edges out of the ER diagrams', () => {
  const withTenant = {
    ...schema,
    tables: schema.tables.map((table) => ({
      ...table,
      columns: [...table.columns, column('tenant_id')],
      constraints: [...table.constraints, foreignKey(`${table.name}_tenant_id_fkey`, ['tenant_id'], 'tenants', 'c')],
    })),
  }
  const logical = parseLogicalDesign(logicalText)
  assert.deepEqual(logicalDesignProblems(withTenant, logical), [])
  assert.doesNotMatch(erDiagram(logical.areas[1], withTenant, logical), /tenants/)
  assert.match(renderPhysicalDesign(withTenant, logical, 'postgres:18'), /\| `tenant_id` \| テナント \|/)
})
