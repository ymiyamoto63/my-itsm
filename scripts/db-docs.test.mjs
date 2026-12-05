import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  combineLogicalDesigns,
  domainFileProblems,
  DOMAINS,
  erDiagram,
  logicalDesignProblems,
  parseLogicalDesign,
  renderIndex,
  renderPhysicalDesign,
  withErDiagrams,
  withPhysicalDesign,
} from './db-docs.mjs'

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

const platformText = `# 基盤 (\`platform\`)

利用者とグループ。

## 利用者

利用者の節。

### 利用者 (\`users\`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 利用者 ID | \`id\` | |
| メールアドレス | \`email\` | 一意 |
`

const servicedeskText = `# サービスデスク (\`servicedesk\`)

依頼とグループ。

## グループ

### グループ (\`groups\`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| グループ ID | \`id\` | |
| 持ち主 | \`owner_id\` | |
| 名前 | \`name\` | |
`

const logicalOf = (texts = { platform: platformText, servicedesk: servicedeskText }) =>
  combineLogicalDesigns(Object.entries(texts).map(([domain, text]) => parseLogicalDesign(text, domain)))

test('parses the domain, its areas, entities and attributes, ignoring sections without entities', () => {
  const logical = logicalOf()
  assert.deepEqual(logical.domains[0], { name: 'platform', title: '基盤', summary: '利用者とグループ。', hasTitle: true })
  assert.deepEqual(logical.areas, [
    { name: '利用者', domain: 'platform', tables: ['users'] },
    { name: 'グループ', domain: 'servicedesk', tables: ['groups'] },
  ])
  assert.deepEqual(logical.entities[0], {
    name: '利用者',
    table: 'users',
    domain: 'platform',
    area: '利用者',
    attributes: [
      { name: '利用者 ID', column: 'id' },
      { name: 'メールアドレス', column: 'email' },
    ],
  })
})

test('logical designs that cover every table and column in the owner domains have no problems', () => {
  const owners = new Map([
    ['users', 'platform.identity'],
    ['groups', 'servicedesk.request'],
  ])
  assert.deepEqual(logicalDesignProblems(schema, logicalOf(), owners), [])
})

test('reports tables and columns that the logical designs miss or invent', () => {
  const text = servicedeskText.replace('| 名前 | `name` | |\n', '| 色 | `color` | |\n| 色 | `color` | |\n')
  const logical = logicalOf({ platform: platformText.replace('### 利用者 (`users`)', '### 利用者 (`people`)'), servicedesk: text })
  assert.deepEqual(logicalDesignProblems(schema, logical, new Map([['users', 'platform.identity']])), [
    'docs/db/servicedesk.md: 実体 グループ (groups) に列 name の属性がない',
    'docs/db/servicedesk.md: 実体 グループ (groups) の属性 color は表にない列',
    'docs/db/servicedesk.md: 実体 グループ (groups) の属性 color が 2 回以上ある',
    '表 users がどのドメインにもない。docs/db/platform.md に ### <論理名> (`users`) の節と属性の表を足す',
    'docs/db/platform.md: 実体 利用者 の表 people はマイグレーションにない',
  ])
})

test('reports a table that is in no domain without an owner', () => {
  const problems = logicalDesignProblems(schema, logicalOf({ servicedesk: servicedeskText }))
  assert.deepEqual(problems, [
    '表 users がどのドメインにもない。どれかのドメインの設計書 (docs/db/<ドメイン>.md) に ### <論理名> (`users`) の節と属性の表を足す',
  ])
})

test('reports a table written in a domain other than the group of the feature that inserts its rows', () => {
  const problems = logicalDesignProblems(schema, logicalOf(), new Map([['groups', 'platform.team']]))
  assert.deepEqual(problems, [
    'docs/db/servicedesk.md: 表 groups に行を足す機能 platform.team はグループ platform にある。実体を docs/db/platform.md に移す',
  ])
})

test('reports entities written twice, outside an area, or in a file without a title', () => {
  const stray = `### 利用者 (\`users\`)\n\n| 利用者 ID | \`id\` | |\n| メールアドレス | \`email\` | |\n`
  const problems = logicalDesignProblems(schema, logicalOf({ platform: platformText, servicedesk: servicedeskText, itsm: stray }))
  assert.ok(problems.includes('表 users の実体が 2 回以上ある (docs/db/platform.md, docs/db/itsm.md)'))
  assert.ok(problems.includes('docs/db/itsm.md: 実体 利用者 (users) が主題領域 (## の節) の中にない'))
  assert.ok(problems.includes('docs/db/itsm.md: 見出し「# <ドメインの名前> (`itsm`)」がない'))
})

test('requires one logical design per backend group and nothing else', () => {
  assert.deepEqual(domainFileProblems(DOMAINS, DOMAINS), [])
  assert.deepEqual(domainFileProblems([...DOMAINS.filter((domain) => domain !== 'itsm'), 'billing'], [...DOMAINS.filter((domain) => domain !== 'alerting'), 'misc']), [
    'バックエンドのグループ billing がドメインにない。scripts/db-docs.mjs の DOMAINS と docs/db/billing.md を足す',
    'ドメイン itsm はバックエンドのグループにない。scripts/db-docs.mjs の DOMAINS から消す',
    'docs/db/alerting.md がない。ドメイン alerting の設計書を足す',
    'docs/db/misc.md はドメインではない。表をドメインの設計書に移す',
  ])
})

test('draws the relationships of an area and marks tables of other domains', () => {
  const logical = logicalOf()
  assert.equal(
    erDiagram(logical.areas[1], schema, logical),
    ['erDiagram', '    groups["グループ"]', '    users["利用者 [platform]"]', '    users |o--o{ groups : "持ち主"'].join('\n'),
  )
})

test('inserts the ER diagrams of the domain before the first entity and replaces them on later runs', () => {
  const logical = logicalOf()
  const once = withErDiagrams(servicedeskText, schema, logical, 'servicedesk')
  assert.match(once, /## グループ\n\n```mermaid\nerDiagram\n[\s\S]*?```\n\n### グループ/)
  assert.equal(withErDiagrams(once, schema, logical, 'servicedesk'), once)
  const stale = once.replace('users |o--o{ groups : "持ち主"', 'users ||--o{ groups : "古い"')
  assert.equal(withErDiagrams(stale, schema, logical, 'servicedesk'), once)
  assert.match(withErDiagrams(platformText, schema, logical, 'platform'), /利用者の節。\n\n```mermaid\nerDiagram\n {4}users\["利用者"\]\n```\n\n### 利用者/)
})

test('renders the tables of one domain with logical names, keys, constraints, references and indexes', () => {
  const physical = renderPhysicalDesign(schema, logicalOf(), 'servicedesk')
  assert.match(physical, /^## 物理設計\n/)
  assert.match(physical, /\| \[`groups`\]\(#groups\) \| グループ \| グループ \| `V3__create_groups.sql` \|/)
  assert.match(physical, /\| 1 \| `id` \| グループ ID \| `uuid` \| NOT NULL \| `uuidv7\(\)` \| PK \|/)
  assert.match(physical, /\| 2 \| `owner_id` \| 持ち主 \| `uuid` \| NULL \| {2}\| FK \|/)
  assert.match(physical, /\| `groups_owner_id_fkey` \| 外部キー \| \[`users`\]\(platform\.md#users\) \[platform\] \| `FOREIGN KEY/)
  assert.match(physical, /\| `groups_name_shape` \| 検査 \| {2}\| `CHECK \(\(name ~ '\^\(a\\\|b\)\$'::text\)\)` \|/)
  assert.match(physical, /\| `groups_pkey` \| 一意 \| 制約 \| `btree \(id\)` \|/)
  assert.match(physical, /### グループ の表\n\n#### groups\n/)
  assert.doesNotMatch(physical, /#### users/)
})

test('keeps the handwritten part of the index and regenerates the domains, references and tables', () => {
  const handwritten = '# DB の設計書\n\n方針。\n'
  const once = renderIndex(handwritten, schema, logicalOf(), 'postgres:18.7-alpine')
  assert.ok(once.startsWith('# DB の設計書\n\n方針。\n\n## ドメインの一覧\n'))
  assert.match(once, /\| 基盤 \(`platform`\) \| 利用者とグループ。 \| 1 \| \[platform\.md\]\(platform\.md\) \|/)
  assert.match(once, / {4}servicedesk -->\|1\| platform\n/)
  assert.match(once, /\| 最新のマイグレーション \| `V3__create_groups.sql` \|/)
  assert.match(once, /\| \[`groups`\]\(servicedesk\.md#groups\) \| グループ \| `servicedesk` \| グループ \| `V3__create_groups.sql` \|/)
  assert.equal(renderIndex(once, schema, logicalOf(), 'postgres:18.7-alpine'), once)
})

test('appends the generated physical design to the handwritten logical design and replaces it on later runs', () => {
  const logical = logicalOf()
  const once = withPhysicalDesign(servicedeskText, schema, logical, 'servicedesk')
  assert.match(once, /```\n\n### グループ \(`groups`\)[\s\S]*\| 名前 \| `name` \| \|\n\n## 物理設計\n/)
  assert.equal(withPhysicalDesign(once, schema, logical, 'servicedesk'), once)
  assert.deepEqual(parseLogicalDesign(once, 'servicedesk'), parseLogicalDesign(servicedeskText, 'servicedesk'))
  const stale = once.replace('#### groups', '#### old_groups')
  assert.equal(withPhysicalDesign(stale, schema, logical, 'servicedesk'), once)
})
