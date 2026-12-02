import { isTenantOwnership, relationshipsOf, TENANT_COLUMN } from './db-design.mjs'

export const LOGICAL_DESIGN = 'docs/db/logical-design.md'
export const PHYSICAL_DESIGN = 'docs/db/physical-design.md'
export const WRITE_COMMAND = 'node scripts/check-db-docs.mjs --write'

const AREA_HEADING = /^## (.+)$/
const ENTITY_HEADING = /^### (.+) \(`([a-z0-9_]+)`\)$/
const ATTRIBUTE_ROW = /^\| ([^|`]+?) \| `([a-z0-9_]+)` \|(.*)\|$/
const MERMAID_FENCE = '```mermaid'
const FENCE = '```'
const COMMON_ATTRIBUTES = new Map([[TENANT_COLUMN, 'テナント']])

const CONSTRAINT_KIND = { p: '主キー', u: '一意', f: '外部キー', c: '検査', x: '排他' }
const PARENT_END = { one: '||', zeroOrOne: '|o' }
const CHILD_END = { zeroOrMany: 'o{', zeroOrOne: 'o|' }

export function parseLogicalDesign(markdown) {
  const areas = []
  const entities = []
  let area = null
  let entity = null
  for (const line of markdown.split('\n')) {
    const areaMatch = AREA_HEADING.exec(line)
    if (areaMatch) {
      area = { name: areaMatch[1], tables: [] }
      areas.push(area)
      entity = null
      continue
    }
    const entityMatch = ENTITY_HEADING.exec(line)
    if (entityMatch) {
      entity = { name: entityMatch[1], table: entityMatch[2], area: area?.name ?? null, attributes: [] }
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
  return { areas: areas.filter((candidate) => candidate.tables.length > 0), entities }
}

function duplicatesOf(names) {
  return [...new Set(names.filter((name, index) => names.indexOf(name) !== index))]
}

export function logicalDesignProblems(schema, logical) {
  const problems = []
  const tables = new Map(schema.tables.map((table) => [table.name, table]))
  const entities = new Map(logical.entities.map((entity) => [entity.table, entity]))
  for (const table of duplicatesOf(logical.entities.map((entity) => entity.table))) {
    problems.push(`${LOGICAL_DESIGN}: 表 ${table} の実体が 2 回以上ある`)
  }
  for (const entity of logical.entities) {
    if (entity.area === null) problems.push(`${LOGICAL_DESIGN}: 実体 ${entity.name} (${entity.table}) が主題領域 (## の節) の中にない`)
  }
  for (const table of schema.tables) {
    const entity = entities.get(table.name)
    if (entity === undefined) {
      problems.push(`${LOGICAL_DESIGN}: 表 ${table.name} の実体がない。### <論理名> (\`${table.name}\`) の節と属性の表を足す`)
      continue
    }
    const columns = table.columns.map((column) => column.name).filter((name) => !COMMON_ATTRIBUTES.has(name))
    const described = entity.attributes.map((attribute) => attribute.column)
    for (const column of columns.filter((name) => !described.includes(name))) {
      problems.push(`${LOGICAL_DESIGN}: 実体 ${entity.name} (${table.name}) に列 ${column} の属性がない`)
    }
    for (const column of new Set(described.filter((name) => !columns.includes(name)))) {
      problems.push(`${LOGICAL_DESIGN}: 実体 ${entity.name} (${table.name}) の属性 ${column} は表にない列`)
    }
    for (const column of duplicatesOf(described)) {
      problems.push(`${LOGICAL_DESIGN}: 実体 ${entity.name} (${table.name}) の属性 ${column} が 2 回以上ある`)
    }
  }
  for (const entity of logical.entities) {
    if (!tables.has(entity.table)) problems.push(`${LOGICAL_DESIGN}: 実体 ${entity.name} の表 ${entity.table} はマイグレーションにない`)
  }
  return problems
}

function namesOf(logical) {
  const tables = new Map()
  const columns = new Map()
  for (const entity of logical.entities) {
    tables.set(entity.table, entity)
    for (const attribute of entity.attributes) columns.set(`${entity.table}.${attribute.column}`, attribute.name)
  }
  return { tables, columns }
}

const quoted = (text) => `"${text.replaceAll('"', "'")}"`

export function erDiagram(area, schema, logical) {
  const { tables, columns } = namesOf(logical)
  const relationships = relationshipsOf(schema.tables).filter(
    (relationship) => area.tables.includes(relationship.child) && !isTenantOwnership(relationship),
  )
  const shown = [...new Set([...area.tables, ...relationships.map((relationship) => relationship.parent)])]
  const lines = ['erDiagram']
  for (const table of shown) lines.push(`    ${table}[${quoted(tables.get(table)?.name ?? table)}]`)
  for (const relationship of relationships) {
    const column = relationship.columns[0]
    const label = columns.get(`${relationship.child}.${column}`) ?? column
    lines.push(
      `    ${relationship.parent} ${PARENT_END[relationship.parentEnd]}--${CHILD_END[relationship.childEnd]} ${relationship.child} : ${quoted(label)}`,
    )
  }
  return lines.join('\n')
}

export function withErDiagrams(markdown, schema, logical) {
  const diagrams = new Map(logical.areas.map((area) => [area.name, erDiagram(area, schema, logical)]))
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

function renderTable(table, names) {
  const entity = names.tables.get(table.name)
  const keys = keysOf(table)
  const lines = [
    `### ${table.name}`,
    '',
    `論理名: ${entity?.name ?? '(論理設計書にない)'} / 主題領域: ${entity?.area ?? '-'} / 作成したマイグレーション: ${code(table.createdBy ?? '不明')}`,
    '',
    row(['#', '列', '論理名', '型', 'NULL', '既定値', 'キー']),
    row(['---:', '---', '---', '---', '---', '---', '---']),
    ...table.columns.map((column, position) =>
      row([
        String(position + 1),
        code(column.name),
        cell(names.columns.get(`${table.name}.${column.name}`) ?? COMMON_ATTRIBUTES.get(column.name) ?? ''),
        code(column.type),
        column.notNull ? 'NOT NULL' : 'NULL',
        code(column.default),
        keys.get(column.name).join(', '),
      ]),
    ),
    '',
    '制約',
    '',
    row(['名前', '種類', '定義']),
    row(['---', '---', '---']),
    ...table.constraints.map((constraint) => row([code(constraint.name), CONSTRAINT_KIND[constraint.kind] ?? constraint.kind, code(constraint.definition)])),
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

export function renderPhysicalDesign(schema, logical, image) {
  const names = namesOf(logical)
  const byName = new Map(schema.tables.map((table) => [table.name, table]))
  const sections = logical.areas.map((area) => ({
    name: area.name,
    tables: area.tables.filter((name) => byName.has(name)).map((name) => byName.get(name)),
  }))
  const placed = new Set(sections.flatMap((section) => section.tables.map((table) => table.name)))
  const unplaced = schema.tables.filter((table) => !placed.has(table.name))
  if (unplaced.length > 0) sections.push({ name: '論理設計書にない表', tables: unplaced })
  const relationships = relationshipsOf(schema.tables)
  const lines = [
    '# 物理設計書',
    '',
    `この文書は \`${WRITE_COMMAND}\` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は [論理設計書](logical-design.md) から取る。CI はマイグレーションとこの文書が食い違うと失敗する。`,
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
    row(['表', '論理名', '主題領域', '作成したマイグレーション']),
    row(['---', '---', '---', '---']),
    ...[...schema.tables]
      .sort((a, b) => a.name.localeCompare(b.name))
      .map((table) =>
        row([
          `[\`${table.name}\`](#${table.name})`,
          cell(names.tables.get(table.name)?.name ?? ''),
          cell(names.tables.get(table.name)?.area ?? ''),
          code(table.createdBy ?? '不明'),
        ]),
      ),
  ]
  for (const section of sections) {
    lines.push('', `## ${section.name}`)
    for (const table of section.tables) lines.push('', renderTable(table, names))
  }
  return `${lines.join('\n')}\n`
}
