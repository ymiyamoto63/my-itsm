import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  domainFileProblems,
  DOMAINS,
  erDiagram,
  logicalDesignOf,
  logicalDesignProblems,
  renderDomain,
  renderIndex,
  renderPhysicalDesign,
  splitComment,
} from './db-docs.mjs'

const column = (name, comment, notNull = true, type = 'uuid', defaultValue = null) => ({ name, type, notNull, default: defaultValue, identity: false, generated: false, comment })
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
      comment: 'グループ: 利用者の集まり。',
      createdBy: 'V3__create_groups.sql',
      columns: [column('id', 'グループ ID', true, 'uuid', 'uuidv7()'), column('owner_id', '持ち主: 消すと空になる', false), column('name', '名前', true, 'text')],
      constraints: [
        primaryKey('groups', ['id']),
        foreignKey('groups_owner_id_fkey', ['owner_id'], 'users', 'n'),
        { name: 'groups_name_shape', kind: 'c', columns: ['name'], references: null, definition: "CHECK ((name ~ '^(a|b)$'::text))" },
      ],
      indexes: [pkeyIndex('groups', ['id'])],
    },
    {
      name: 'users',
      comment: '利用者',
      createdBy: 'V2__create_users.sql',
      columns: [column('id', '利用者 ID'), column('email', 'メールアドレス: 一意', true, 'text')],
      constraints: [primaryKey('users', ['id'])],
      indexes: [pkeyIndex('users', ['id'])],
    },
  ],
}

const domainsData = [
  { name: 'platform', title: '基盤', summary: '利用者とグループ。', areas: [{ name: '利用者', about: '利用者の節。', tables: ['users'] }] },
  { name: 'servicedesk', title: 'サービスデスク', summary: '依頼とグループ。', areas: [{ name: 'グループ', about: 'グループの節。', tables: ['groups'] }] },
]
const allDomains = [
  ...domainsData,
  ...DOMAINS.filter((name) => !['platform', 'servicedesk'].includes(name)).map((name) => ({ name, title: name, summary: '説明。', areas: [] })),
]
const owners = new Map([
  ['users', 'platform.identity'],
  ['groups', 'servicedesk.request'],
])
const withTable = (name, change) => ({ ...schema, tables: schema.tables.map((table) => (table.name === name ? change(table) : table)) })

test('splits a comment into the logical name and the description at the first colon', () => {
  assert.deepEqual(splitComment('持ち主: 消すと空になる: 必ず'), { name: '持ち主', about: '消すと空になる: 必ず' })
  assert.deepEqual(splitComment('利用者 ID'), { name: '利用者 ID', about: '' })
  assert.deepEqual(splitComment(null), { name: null, about: '' })
  assert.deepEqual(splitComment('  '), { name: null, about: '' })
})

test('builds the domains, areas, entities and attributes from the domain data and the comments of the tables', () => {
  const logical = logicalDesignOf(domainsData, schema)
  assert.deepEqual(logical.domains[0], { name: 'platform', title: '基盤', summary: '利用者とグループ。' })
  assert.deepEqual(logical.areas, [
    { name: '利用者', about: '利用者の節。', domain: 'platform', tables: ['users'] },
    { name: 'グループ', about: 'グループの節。', domain: 'servicedesk', tables: ['groups'] },
  ])
  assert.deepEqual(logical.entities[1], {
    name: 'グループ',
    about: '利用者の集まり。',
    table: 'groups',
    domain: 'servicedesk',
    area: 'グループ',
    attributes: [
      { name: 'グループ ID', about: '', column: 'id' },
      { name: '持ち主', about: '消すと空になる', column: 'owner_id' },
      { name: '名前', about: '', column: 'name' },
    ],
  })
})

test('domain data that places every table in its owner domain with named tables and columns has no problems', () => {
  assert.deepEqual(logicalDesignProblems(schema, allDomains, owners), [])
})

test('reports tables and columns without a logical name', () => {
  const unnamed = withTable('groups', (table) => ({ ...table, comment: null, columns: table.columns.map((each) => (each.name === 'name' ? { ...each, comment: '' } : each)) }))
  assert.deepEqual(logicalDesignProblems(unnamed, allDomains, owners), [
    "表 groups に論理名がない。R__comments.sql に COMMENT ON TABLE groups IS '<論理名>: <説明>'; を足す",
    "列 groups.name に論理名がない。R__comments.sql に COMMENT ON COLUMN groups.name IS '<論理名>: <説明>'; を足す",
  ])
})

test('reports tables in no area, in two areas, in the wrong domain or missing from the migrations', () => {
  const data = structuredClone(allDomains)
  data[0].areas[0].tables = ['people', 'groups']
  assert.deepEqual(logicalDesignProblems(schema, data, owners), [
    'scripts/db-domains.json: 表 groups が 2 つ以上の主題領域にある',
    'scripts/db-domains.json: 表 groups に行を足す機能 servicedesk.request はグループ servicedesk にある。表をドメイン servicedesk の主題領域に移す',
    '表 users がどの主題領域にもない。scripts/db-domains.json のドメイン platform の主題領域 (areas[].tables) に足す',
    'scripts/db-domains.json: ドメイン platform の表 people はマイグレーションにない',
  ])
  assert.deepEqual(logicalDesignProblems(schema, data.slice(1)).slice(0, 1), ['scripts/db-domains.json にドメイン platform がない。名前 (title)・説明 (summary)・主題領域 (areas) を足す'])
})

test('reports domains and areas without a name, description or tables', () => {
  const data = structuredClone(allDomains)
  data[0].summary = ''
  data[1].areas.push({ name: '空', about: '', tables: [] })
  assert.deepEqual(logicalDesignProblems(schema, data, owners), [
    'scripts/db-domains.json: ドメイン platform に名前 (title) か説明 (summary) がない',
    'scripts/db-domains.json: 主題領域 空 に説明 (about) か表 (tables) がない',
  ])
})

test('requires one design file per backend group and nothing else', () => {
  assert.deepEqual(domainFileProblems(DOMAINS, DOMAINS), [])
  assert.deepEqual(domainFileProblems([...DOMAINS.filter((domain) => domain !== 'itsm'), 'billing'], [...DOMAINS, 'misc']), [
    'バックエンドのグループ billing がドメインにない。scripts/db-docs.mjs の DOMAINS と scripts/db-domains.json に足す',
    'ドメイン itsm はバックエンドのグループにない。scripts/db-docs.mjs の DOMAINS と scripts/db-domains.json から消す',
    'docs/db/misc.md はドメインの設計書ではない。消す',
  ])
})

test('draws the relationships of an area and marks tables of other domains', () => {
  const logical = logicalDesignOf(domainsData, schema)
  assert.equal(
    erDiagram(logical.areas[1], schema, logical),
    ['erDiagram', '    groups["グループ"]', '    users["利用者 [platform]"]', '    users |o--o{ groups : "持ち主"'].join('\n'),
  )
})

test('renders the logical design of a domain with its areas, ER diagrams, entities and attributes before the physical design', () => {
  const page = renderDomain(schema, logicalDesignOf(domainsData, schema), 'servicedesk')
  assert.ok(page.startsWith('# サービスデスク (`servicedesk`)\n\n依頼とグループ。\n\n'))
  assert.match(page, /## グループ\n\nグループの節。\n\n```mermaid\nerDiagram\n[\s\S]*?```\n\n### グループ \(`groups`\)\n\n利用者の集まり。\n\n/)
  assert.match(page, /\| 属性 \| 列 \| 説明 \|\n\| --- \| --- \| --- \|\n\| グループ ID \| `id` \| \|\n\| 持ち主 \| `owner_id` \| 消すと空になる \|\n\| 名前 \| `name` \| \|\n\n## 物理設計\n/)
  assert.match(renderDomain(schema, logicalDesignOf(domainsData, schema), 'platform'), /### 利用者 \(`users`\)\n\n\| 属性 \|/)
})

test('renders the tables of one domain with logical names, keys, constraints, references and indexes', () => {
  const physical = renderPhysicalDesign(schema, logicalDesignOf(domainsData, schema), 'servicedesk')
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
  const logical = logicalDesignOf(domainsData, schema)
  const once = renderIndex(handwritten, schema, logical, 'postgres:18.7-alpine')
  assert.ok(once.startsWith('# DB の設計書\n\n方針。\n\n## ドメインの一覧\n'))
  assert.match(once, /\| 基盤 \(`platform`\) \| 利用者とグループ。 \| 1 \| \[platform\.md\]\(platform\.md\) \|/)
  assert.match(once, / {4}servicedesk -->\|1\| platform\n/)
  assert.match(once, /\| 最新のマイグレーション \| `V3__create_groups.sql` \|/)
  assert.match(once, /\| \[`groups`\]\(servicedesk\.md#groups\) \| グループ \| `servicedesk` \| グループ \| `V3__create_groups.sql` \|/)
  assert.equal(renderIndex(once, schema, logical, 'postgres:18.7-alpine'), once)
})
