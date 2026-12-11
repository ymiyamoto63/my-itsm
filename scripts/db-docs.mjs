import { relationshipsOf } from './db-relationships.mjs'

export const DB_DOCS = 'docs/db'
export const INDEX = `${DB_DOCS}/README.md`
export const WRITE_COMMAND = 'node scripts/check-db-docs.mjs --write'
export const DOMAINS = ['platform', 'configuration', 'selfservice', 'servicedesk', 'itsm', 'alerting', 'integration', 'analytics']
export const GENERATED_INDEX_HEADING = '## ドメインの一覧'
export const PHYSICAL_HEADING = '## 物理設計'

export const domainPath = (domain) => `${DB_DOCS}/${domain}.md`

const TITLE_HEADING = /^# (.+) \(`[a-z]+`\)$/
const AREA_HEADING = /^## (.+)$/
const ENTITY_HEADING = /^### (.+) \(`([a-z0-9_]+)`\)$/
const ATTRIBUTE_ROW = /^\| ([^|`]+?) \| `([a-z0-9_]+)` \|(.*)\|$/
const MERMAID_FENCE = '```mermaid'
const FENCE = '```'

const CONSTRAINT_KIND = { p: '主キー', u: '一意', f: '外部キー', c: '検査', x: '排他' }
const PARENT_END = { one: '||', zeroOrOne: '|o' }
const CHILD_END = { zeroOrMany: 'o{', zeroOrOne: 'o|' }

function summaryOf(lines) {
  const start = lines.findIndex((line) => TITLE_HEADING.test(line))
  if (start === -1) return ''
  return lines.slice(start + 1).find((line) => line.trim() !== '' && !line.startsWith('#'))?.trim() ?? ''
}

export function handwrittenPartOf(markdown) {
  const start = markdown.indexOf(`\n${PHYSICAL_HEADING}\n`)
  return start === -1 ? markdown : markdown.slice(0, start + 1)
}

export function parseLogicalDesign(markdown, domain) {
  const lines = handwrittenPartOf(markdown).split('\n')
  const areas = []
  const entities = []
  let title = null
  let area = null
  let entity = null
  for (const line of lines) {
    const titleMatch = TITLE_HEADING.exec(line)
    if (titleMatch) {
      title = titleMatch[1]
      continue
    }
    const areaMatch = AREA_HEADING.exec(line)
    if (areaMatch) {
      area = { name: areaMatch[1], domain, tables: [] }
      areas.push(area)
      entity = null
      continue
    }
    const entityMatch = ENTITY_HEADING.exec(line)
    if (entityMatch) {
      entity = { name: entityMatch[1], table: entityMatch[2], domain, area: area?.name ?? null, attributes: [] }
      entities.push(entity)
      area?.tables.push(entity.table)
      continue
    }
    if (line.startsWith('#')) {
      entity = null
      continue
    }
    const attribute = ATTRIBUTE_ROW.exec(line)
    if (attribute && entity !== null) entity.attributes.push({ name: attribute[1].trim(), column: attribute[2] })
  }
  return {
    domains: [{ name: domain, title: title ?? domain, summary: summaryOf(lines), hasTitle: title !== null }],
    areas: areas.filter((candidate) => candidate.tables.length > 0),
    entities,
  }
}

export function combineLogicalDesigns(designs) {
  return {
    domains: designs.flatMap((design) => design.domains),
    areas: designs.flatMap((design) => design.areas),
    entities: designs.flatMap((design) => design.entities),
  }
}

function duplicatesOf(names) {
  return [...new Set(names.filter((name, index) => names.indexOf(name) !== index))]
}

const groupOf = (feature) => feature.split('.')[0]

export function domainFileProblems(groups, logicalFiles) {
  const problems = []
  for (const group of groups.filter((name) => !DOMAINS.includes(name))) {
    problems.push(`バックエンドのグループ ${group} がドメインにない。scripts/db-docs.mjs の DOMAINS と ${domainPath(group)} を足す`)
  }
  for (const domain of DOMAINS.filter((name) => !groups.includes(name))) {
    problems.push(`ドメイン ${domain} はバックエンドのグループにない。scripts/db-docs.mjs の DOMAINS から消す`)
  }
  for (const domain of DOMAINS.filter((name) => !logicalFiles.includes(name))) {
    problems.push(`${domainPath(domain)} がない。ドメイン ${domain} の設計書を足す`)
  }
  for (const name of logicalFiles.filter((file) => !DOMAINS.includes(file))) {
    problems.push(`${domainPath(name)} はドメインではない。表をドメインの設計書に移す`)
  }
  return problems
}

export function logicalDesignProblems(schema, logical, owners = new Map()) {
  const problems = []
  const tables = new Map(schema.tables.map((table) => [table.name, table]))
  const entities = new Map(logical.entities.map((entity) => [entity.table, entity]))
  for (const domain of logical.domains.filter((candidate) => !candidate.hasTitle)) {
    problems.push(`${domainPath(domain.name)}: 見出し「# <ドメインの名前> (\`${domain.name}\`)」がない`)
  }
  for (const table of duplicatesOf(logical.entities.map((entity) => entity.table))) {
    const places = logical.entities.filter((entity) => entity.table === table).map((entity) => domainPath(entity.domain))
    problems.push(`表 ${table} の実体が 2 回以上ある (${[...new Set(places)].join(', ')})`)
  }
  for (const entity of logical.entities) {
    if (entity.area === null) problems.push(`${domainPath(entity.domain)}: 実体 ${entity.name} (${entity.table}) が主題領域 (## の節) の中にない`)
  }
  for (const table of schema.tables) {
    const entity = entities.get(table.name)
    const owner = owners.get(table.name)
    if (entity === undefined) {
      const where = owner === undefined ? `どれかのドメインの設計書 (${DB_DOCS}/<ドメイン>.md)` : domainPath(groupOf(owner))
      problems.push(`表 ${table.name} がどのドメインにもない。${where} に ### <論理名> (\`${table.name}\`) の節と属性の表を足す`)
      continue
    }
    const path = domainPath(entity.domain)
    if (owner !== undefined && groupOf(owner) !== entity.domain) {
      problems.push(
        `${path}: 表 ${table.name} に行を足す機能 ${owner} はグループ ${groupOf(owner)} にある。実体を ${domainPath(groupOf(owner))} に移す`,
      )
    }
    const columns = table.columns.map((column) => column.name)
    const described = entity.attributes.map((attribute) => attribute.column)
    for (const column of columns.filter((name) => !described.includes(name))) {
      problems.push(`${path}: 実体 ${entity.name} (${table.name}) に列 ${column} の属性がない`)
    }
    for (const column of new Set(described.filter((name) => !columns.includes(name)))) {
      problems.push(`${path}: 実体 ${entity.name} (${table.name}) の属性 ${column} は表にない列`)
    }
    for (const column of duplicatesOf(described)) {
      problems.push(`${path}: 実体 ${entity.name} (${table.name}) の属性 ${column} が 2 回以上ある`)
    }
  }
  for (const entity of logical.entities) {
    if (!tables.has(entity.table)) problems.push(`${domainPath(entity.domain)}: 実体 ${entity.name} の表 ${entity.table} はマイグレーションにない`)
  }
  return problems
}

function namesOf(logical) {
  const tables = new Map()
  const columns = new Map()
  for (const entity of logical.entities) {
    if (!tables.has(entity.table)) tables.set(entity.table, entity)
    for (const attribute of entity.attributes) columns.set(`${entity.table}.${attribute.column}`, attribute.name)
  }
  return { tables, columns }
}

const quoted = (text) => `"${text.replaceAll('"', "'")}"`

function labelOf(table, domain, names) {
  const entity = names.tables.get(table)
  if (entity === undefined) return table
  return entity.domain === domain ? entity.name : `${entity.name} [${entity.domain}]`
}

export function erDiagram(area, schema, logical) {
  const names = namesOf(logical)
  const relationships = relationshipsOf(schema.tables).filter((relationship) => area.tables.includes(relationship.child))
  const shown = [...new Set([...area.tables, ...relationships.map((relationship) => relationship.parent)])]
  const lines = ['erDiagram']
  for (const table of shown) lines.push(`    ${table}[${quoted(labelOf(table, area.domain, names))}]`)
  for (const relationship of relationships) {
    const column = relationship.columns[0]
    const label = names.columns.get(`${relationship.child}.${column}`) ?? column
    lines.push(
      `    ${relationship.parent} ${PARENT_END[relationship.parentEnd]}--${CHILD_END[relationship.childEnd]} ${relationship.child} : ${quoted(label)}`,
    )
  }
  return lines.join('\n')
}

export function withErDiagrams(markdown, schema, logical, domain) {
  const diagrams = new Map(
    logical.areas.filter((area) => area.domain === domain).map((area) => [area.name, erDiagram(area, schema, logical)]),
  )
  const output = []
  let pending = null
  let skipping = false
  for (const line of markdown.split('\n')) {
    if (skipping) {
      if (line === FENCE) skipping = false
      continue
    }
    const areaMatch = AREA_HEADING.exec(line)
    if (areaMatch) {
      pending = diagrams.get(areaMatch[1]) ?? null
      output.push(line)
      continue
    }
    if (pending !== null && line === MERMAID_FENCE) {
      output.push(MERMAID_FENCE, pending, FENCE)
      pending = null
      skipping = true
      continue
    }
    if (pending !== null && line.startsWith('### ')) {
      output.push(MERMAID_FENCE, pending, FENCE, '', line)
      pending = null
      continue
    }
    output.push(line)
  }
  return output.join('\n')
}

const cell = (text) => String(text).replace(/\s+/g, ' ').trim().replaceAll('|', '\\|')
const code = (text) => (text === null || text === undefined || text === '' ? '' : `\`${cell(text)}\``)
const row = (cells) => `| ${cells.join(' | ')} |`

function keysOf(table) {
  const keys = new Map(table.columns.map((column) => [column.name, []]))
  for (const constraint of table.constraints) {
    const mark = { p: 'PK', f: 'FK', u: 'UQ' }[constraint.kind]
    if (mark === undefined) continue
    for (const column of constraint.columns) {
      const marks = keys.get(column)
      if (!marks.includes(mark)) marks.push(mark)
    }
  }
  return keys
}

function indexDefinition(index) {
  const using = index.definition.indexOf(' USING ')
  return using === -1 ? index.definition : index.definition.slice(using + ' USING '.length)
}

function referenceLink(table, domain, names) {
  const target = names.tables.get(table)?.domain
  if (target === undefined) return code(table)
  return target === domain ? `[\`${table}\`](#${table})` : `[\`${table}\`](${target}.md#${table}) [${target}]`
}

function renderTable(table, domain, names) {
  const entity = names.tables.get(table.name)
  const keys = keysOf(table)
  const lines = [
    `#### ${table.name}`,
    '',
    `論理名: ${entity?.name ?? '(論理設計にない)'} / 主題領域: ${entity?.area ?? '-'} / 作成したマイグレーション: ${code(table.createdBy ?? '不明')}`,
    '',
    row(['#', '列', '論理名', '型', 'NULL', '既定値', 'キー']),
    row(['---:', '---', '---', '---', '---', '---', '---']),
    ...table.columns.map((column, position) =>
      row([
        String(position + 1),
        code(column.name),
        cell(names.columns.get(`${table.name}.${column.name}`) ?? ''),
        code(column.type),
        column.notNull ? 'NOT NULL' : 'NULL',
        code(column.default),
        keys.get(column.name).join(', '),
      ]),
    ),
    '',
    '制約',
    '',
    row(['名前', '種類', '参照先', '定義']),
    row(['---', '---', '---', '---']),
    ...table.constraints.map((constraint) =>
      row([
        code(constraint.name),
        CONSTRAINT_KIND[constraint.kind] ?? constraint.kind,
        constraint.references ? referenceLink(constraint.references.table, domain, names) : '',
        code(constraint.definition),
      ]),
    ),
  ]
  if (table.indexes.length > 0) {
    lines.push(
      '',
      '索引',
      '',
      row(['名前', '一意', '制約の索引', '定義']),
      row(['---', '---', '---', '---']),
      ...table.indexes.map((index) =>
        row([code(index.name), index.unique ? '一意' : '', index.constraint ? '制約' : '', code(indexDefinition(index))]),
      ),
    )
  }
  return lines.join('\n')
}

function domainOf(logical, domain) {
  return logical.domains.find((candidate) => candidate.name === domain) ?? { name: domain, title: domain, summary: '' }
}

export function renderPhysicalDesign(schema, logical, domain) {
  const names = namesOf(logical)
  const byName = new Map(schema.tables.map((table) => [table.name, table]))
  const sections = logical.areas
    .filter((area) => area.domain === domain)
    .map((area) => ({ name: area.name, tables: area.tables.filter((name) => byName.has(name)).map((name) => byName.get(name)) }))
  const tables = sections.flatMap((section) => section.tables)
  const lines = [
    PHYSICAL_HEADING,
    '',
    `この節は \`${WRITE_COMMAND}\` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には \`[ドメイン]\` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。`,
    '',
    '### 表の一覧',
    '',
    row(['表', '論理名', '主題領域', '作成したマイグレーション']),
    row(['---', '---', '---', '---']),
    ...tables.map((table) =>
      row([
        `[\`${table.name}\`](#${table.name})`,
        cell(names.tables.get(table.name)?.name ?? ''),
        cell(names.tables.get(table.name)?.area ?? ''),
        code(table.createdBy ?? '不明'),
      ]),
    ),
  ]
  for (const section of sections) {
    lines.push('', `### ${section.name} の表`)
    for (const table of section.tables) lines.push('', renderTable(table, domain, names))
  }
  return `${lines.join('\n')}\n`
}

export function withPhysicalDesign(markdown, schema, logical, domain) {
  const logicalPart = withErDiagrams(handwrittenPartOf(markdown), schema, logical, domain).trimEnd()
  return `${logicalPart}\n\n${renderPhysicalDesign(schema, logical, domain)}`
}

function domainReferences(schema, names) {
  const counts = new Map()
  for (const relationship of relationshipsOf(schema.tables)) {
    const from = names.tables.get(relationship.child)?.domain
    const to = names.tables.get(relationship.parent)?.domain
    if (from === undefined || to === undefined || from === to) continue
    const key = `${from} ${to}`
    counts.set(key, (counts.get(key) ?? 0) + 1)
  }
  return [...counts].map(([key, count]) => {
    const [from, to] = key.split(' ')
    return { from, to, count }
  })
}

export function renderIndex(indexText, schema, logical, image) {
  const names = namesOf(logical)
  const start = indexText.indexOf(`\n${GENERATED_INDEX_HEADING}\n`)
  const handwritten = start === -1 ? indexText.trimEnd() : indexText.slice(0, start).trimEnd()
  const tablesIn = (domain) => logical.entities.filter((entity) => entity.domain === domain && schema.tables.some((table) => table.name === entity.table))
  const order = (domain) => DOMAINS.indexOf(domain)
  const references = domainReferences(schema, names).sort((a, b) => order(a.from) - order(b.from) || order(a.to) - order(b.to))
  const relationships = relationshipsOf(schema.tables)
  const lines = [
    handwritten,
    '',
    GENERATED_INDEX_HEADING,
    '',
    `ここから後ろは \`${WRITE_COMMAND}\` が生成する。手で編集しない。`,
    '',
    row(['ドメイン', '内容', '表の数', '設計書']),
    row(['---', '---', '---:', '---']),
    ...DOMAINS.map((domain) => {
      const { title, summary } = domainOf(logical, domain)
      return row([
        `${cell(title)} (\`${domain}\`)`,
        cell(summary),
        String(tablesIn(domain).length),
        `[${domain}.md](${domain}.md)`,
      ])
    }),
    '',
    '## ドメインの間の参照',
    '',
    '矢印は外部キーの向き (参照する表のドメインから、参照される表のドメインへ) で、数は外部キーの数。',
    '',
    MERMAID_FENCE,
    'flowchart LR',
    ...DOMAINS.map((domain) => `    ${domain}[${quoted(`${domainOf(logical, domain).title} (${domain})`)}]`),
    ...references.map((reference) => `    ${reference.from} -->|${reference.count}| ${reference.to}`),
    FENCE,
    '',
    '## 物理設計の概要',
    '',
    row(['項目', '値']),
    row(['---', '---']),
    row(['DBMS', `PostgreSQL (${code(image)})`]),
    row(['スキーマ', code('public')]),
    row(['最新のマイグレーション', code(schema.migration ?? '')]),
    row(['表の数', String(schema.tables.length)]),
    row(['列の数', String(schema.tables.reduce((sum, table) => sum + table.columns.length, 0))]),
    row(['外部キーの数', String(relationships.length)]),
    '',
    '## 表の一覧',
    '',
    row(['表', '論理名', 'ドメイン', '主題領域', '作成したマイグレーション']),
    row(['---', '---', '---', '---', '---']),
    ...[...schema.tables]
      .sort((a, b) => a.name.localeCompare(b.name))
      .map((table) => {
        const entity = names.tables.get(table.name)
        return row([
          entity === undefined ? code(table.name) : `[\`${table.name}\`](${entity.domain}.md#${table.name})`,
          cell(entity?.name ?? ''),
          entity === undefined ? '' : `\`${entity.domain}\``,
          cell(entity?.area ?? ''),
          code(table.createdBy ?? '不明'),
        ])
      }),
  ]
  return `${lines.join('\n')}\n`
}
