import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import {
  DOMAINS,
  DB_DOCS,
  INDEX,
  WRITE_COMMAND,
  combineLogicalDesigns,
  domainFileProblems,
  domainPath,
  logicalDesignProblems,
  parseLogicalDesign,
  renderIndex,
  withPhysicalDesign,
} from './db-docs.mjs'
import { postgresImage, readSchema } from './db-schema.mjs'
import { createdTables, tableOwners } from './table-ownership.mjs'

const MIGRATIONS = 'backend/src/main/resources/db/migration'
const SOURCES = 'backend/src/main/java'
const GROUPS = 'backend/src/main/java/com/example/backend'

const write = process.argv.includes('--write')
const readOrEmpty = (path) => (existsSync(path) ? readFileSync(path, 'utf8') : '')
const domainFiles = readdirSync(DB_DOCS, { withFileTypes: true })
  .filter((entry) => entry.isFile() && entry.name.endsWith('.md') && `${DB_DOCS}/${entry.name}` !== INDEX)
  .map((entry) => entry.name.slice(0, -'.md'.length))
const strayEntries = readdirSync(DB_DOCS, { withFileTypes: true })
  .filter((entry) => !entry.isFile() || !entry.name.endsWith('.md'))
  .map((entry) => `${DB_DOCS}/${entry.name}`)

const groups = readdirSync(GROUPS, { withFileTypes: true })
  .filter((entry) => entry.isDirectory() && entry.name !== 'shared')
  .map((entry) => entry.name)
const migrationTables = createdTables(
  readdirSync(MIGRATIONS)
    .filter((name) => name.endsWith('.sql'))
    .map((name) => readFileSync(join(MIGRATIONS, name), 'utf8')),
)
const owners = new Map(
  [
    ...tableOwners(
      readdirSync(SOURCES, { recursive: true })
        .filter((name) => name.endsWith('.java'))
        .map((name) => join(SOURCES, name))
        .map((path) => ({ path, text: readFileSync(path, 'utf8') })),
      migrationTables,
    ),
  ].map(([table, features]) => [table, features[0]]),
)

const schema = readSchema()
const texts = new Map(DOMAINS.map((domain) => [domain, readOrEmpty(domainPath(domain))]))
const logical = combineLogicalDesigns(DOMAINS.map((domain) => parseLogicalDesign(texts.get(domain), domain)))
const problems = [
  ...domainFileProblems(groups, domainFiles),
  ...strayEntries.map((path) => `${path} はドメインの設計書ではない。${DB_DOCS} には README.md と <ドメイン>.md だけを置く`),
  ...logicalDesignProblems(schema, logical, owners),
]
const expected = new Map([[INDEX, renderIndex(readOrEmpty(INDEX), schema, logical, postgresImage())]])
for (const domain of DOMAINS) {
  if (existsSync(domainPath(domain))) expected.set(domainPath(domain), withPhysicalDesign(texts.get(domain), schema, logical, domain))
}

for (const [path, text] of expected) {
  if (readOrEmpty(path) === text) continue
  if (write) {
    mkdirSync(dirname(path), { recursive: true })
    writeFileSync(path, text)
    console.log(`${path} を書き直した`)
  } else {
    problems.push(`${path} がマイグレーションと合わない。${WRITE_COMMAND} で作り直す`)
  }
}

for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || schema.tables.length === 0 ? 1 : 0)
