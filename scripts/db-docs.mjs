import { relationshipsOf } from './db-relationships.mjs'

export const DB_DOCS = 'docs/db'
export const INDEX = `${DB_DOCS}/README.md`
export const WRITE_COMMAND = 'node scripts/check-db-docs.mjs --write'
export const DOMAINS_DATA = 'scripts/db-domains.json'
export const COMMENTS_MIGRATION = 'R__comments.sql'
export const DOMAINS = ['platform', 'configuration', 'selfservice', 'servicedesk', 'itsm', 'alerting', 'integration', 'analytics']
export const GENERATED_INDEX_HEADING = '## ドメインの一覧'
export const PHYSICAL_HEADING = '## 物理設計'

export const domainPath = (domain) => `${DB_DOCS}/${domain}.md`

const MERMAID_FENCE = '```mermaid'
const FENCE = '```'
const NAME_SEPARATOR = ': '
const PARENT_END = { one: '||', zeroOrOne: '|o' }
const CHILD_END = { zeroOrMany: 'o{', zeroOrOne: 'o|' }
const CONSTRAINT_KIND = { p: '主キー', u: '一意', f: '外部キー', c: '検査', x: '排他' }

export function splitComment(comment) {
  if (comment === null || comment === undefined || comment.trim() === '') return { name: null, about: '' }
  const separator = comment.indexOf(NAME_SEPARATOR)
  if (separator === -1) return { name: comment.trim(), about: '' }
  return { name: comment.slice(0, separator).trim(), about: comment.slice(separator + NAME_SEPARATOR.length).trim() }
}

export function logicalDesignOf(domains, schema) {
  const tables = new Map(schema.tables.map((table) => [table.name, table]))
  const areas = domains.flatMap((domain) =>
    (domain.areas ?? []).map((area) => ({ name: area.name, about: area.about ?? '', domain: domain.name, tables: area.tables ?? [] })),
  )
  const entities = areas.flatMap((area) =>
    area.tables.map((name) => {
      const table = tables.get(name)
      const { name: entityName, about } = splitComment(table?.comment)
      return {
        name: entityName ?? name,
        about,
        table: name,
        domain: area.domain,
        area: area.name,
        attributes: (table?.columns ?? []).map((column) => {
          const attribute = splitComment(column.comment)
          return { name: attribute.name ?? column.name, about: attribute.about, column: column.name }
        }),
      }
    }),
  )
  return {
    domains: domains.map((domain) => ({ name: domain.name, title: domain.title ?? domain.name, summary: domain.summary ?? '' })),
    areas,
    entities,
  }
}

function duplicatesOf(names) {
  return [...new Set(names.filter((name, index) => names.indexOf(name) !== index))]
}

const groupOf = (feature) => feature.split('.')[0]

export function domainFileProblems(groups, files) {
  const problems = []
  for (const group of groups.filter((name) => !DOMAINS.includes(name))) {
    problems.push(`バックエンドのグループ ${group} がドメインにない。scripts/db-docs.mjs の DOMAINS と ${DOMAINS_DATA} に足す`)
  }
  for (const domain of DOMAINS.filter((name) => !groups.includes(name))) {
    problems.push(`ドメイン ${domain} はバックエンドのグループにない。scripts/db-docs.mjs の DOMAINS と ${DOMAINS_DATA} から消す`)
  }
  for (const name of files.filter((file) => !DOMAINS.includes(file))) {
    problems.push(`${domainPath(name)} はドメインの設計書ではない。消す`)
  }
  return problems
}

export function logicalDesignProblems(schema, domains, owners = new Map()) {
  const problems = []
  const tables = new Map(schema.tables.map((table) => [table.name, table]))
  const names = domains.map((domain) => domain.name)
  for (const domain of DOMAINS.filter((name) => !names.includes(name))) {
    problems.push(`${DOMAINS_DATA} にドメイン ${domain} がない。名前 (title)・説明 (summary)・主題領域 (areas) を足す`)
  }
  for (const name of names.filter((candidate) => !DOMAINS.includes(candidate))) {
    problems.push(`${DOMAINS_DATA} のドメイン ${name} はバックエンドのグループにない`)
  }
  for (const domain of domains) {
    if (!domain.title || !domain.summary) problems.push(`${DOMAINS_DATA}: ドメイン ${domain.name} に名前 (title) か説明 (summary) がない`)
    for (const area of domain.areas ?? []) {
      if (!area.about || (area.tables ?? []).length === 0) problems.push(`${DOMAINS_DATA}: 主題領域 ${area.name} に説明 (about) か表 (tables) がない`)
    }
  }
  const placed = domains.flatMap((domain) => (domain.areas ?? []).flatMap((area) => (area.tables ?? []).map((table) => ({ table, domain: domain.name }))))
  for (const table of duplicatesOf(placed.map((entry) => entry.table))) {
    problems.push(`${DOMAINS_DATA}: 表 ${table} が 2 つ以上の主題領域にある`)
  }
  const domainOfTable = new Map(placed.toReversed().map((entry) => [entry.table, entry.domain]))
  for (const table of schema.tables) {
    const owner = owners.get(table.name)
    const domain = domainOfTable.get(table.name)
    if (domain === undefined) {
      const where = owner === undefined ? 'どれかのドメイン' : `ドメイン ${groupOf(owner)} `
      problems.push(`表 ${table.name} がどの主題領域にもない。${DOMAINS_DATA} の${where}の主題領域 (areas[].tables) に足す`)
    } else if (owner !== undefined && groupOf(owner) !== domain) {
      problems.push(`${DOMAINS_DATA}: 表 ${table.name} に行を足す機能 ${owner} はグループ ${groupOf(owner)} にある。表をドメイン ${groupOf(owner)} の主題領域に移す`)
    }
    if (splitComment(table.comment).name === null) {
      problems.push(`表 ${table.name} に論理名がない。${COMMENTS_MIGRATION} に COMMENT ON TABLE ${table.name} IS '<論理名>: <説明>'; を足す`)
    }
    for (const column of table.columns.filter((candidate) => splitComment(candidate.comment).name === null)) {
      problems.push(`列 ${table.name}.${column.name} に論理名がない。${COMMENTS_MIGRATION} に COMMENT ON COLUMN ${table.name}.${column.name} IS '<論理名>: <説明>'; を足す`)
    }
  }
  for (const entry of placed.filter((candidate) => !tables.has(candidate.table))) {
    problems.push(`${DOMAINS_DATA}: ドメイン ${entry.domain} の表 ${entry.table} はマイグレーションにない`)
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

const ABOUT_THE_FILE = `前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。`

const GENERATED_NOTICE = `このファイルは \`${WRITE_COMMAND}\` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション \`${COMMENTS_MIGRATION}\` の \`COMMENT ON\` (\`<論理名>: <説明>\`)、ドメインと主題領域は \`${DOMAINS_DATA}\` に書く。`

function attributeRow(attribute) {
  const about = cell(attribute.about)
  return `| ${cell(attribute.name)} | \`${attribute.column}\` |${about === '' ? ' ' : ` ${about} `}|`
}

export function renderLogicalDesign(schema, logical, domain) {
  const { title, summary } = domainOf(logical, domain)
  const lines = [`# ${title} (\`${domain}\`)`, '', summary, '', ABOUT_THE_FILE, '', GENERATED_NOTICE]
  for (const area of logical.areas.filter((candidate) => candidate.domain === domain)) {
    lines.push('', `## ${area.name}`, '', area.about, '', MERMAID_FENCE, erDiagram(area, schema, logical), FENCE)
    for (const entity of logical.entities.filter((candidate) => candidate.domain === domain && candidate.area === area.name)) {
      lines.push('', `### ${entity.name} (\`${entity.table}\`)`)
      if (entity.about !== '') lines.push('', entity.about)
      lines.push('', row(['属性', '列', '説明']), row(['---', '---', '---']), ...entity.attributes.map(attributeRow))
    }
  }
  return lines.join('\n')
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


export function renderDomain(schema, logical, domain) {
  return `${renderLogicalDesign(schema, logical, domain)}\n\n${renderPhysicalDesign(schema, logical, domain)}`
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
