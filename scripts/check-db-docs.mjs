import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import {
  DOMAINS,
  INDEX,
  LOGICAL_DIRECTORY,
  PHYSICAL_DIRECTORY,
  WRITE_COMMAND,
  combineLogicalDesigns,
  domainFileProblems,
  logicalDesignProblems,
  logicalPath,
  parseLogicalDesign,
  physicalPath,
  renderIndex,
  renderPhysicalDesign,
  withErDiagrams,
} from './db-docs.mjs'
import { postgresImage, readSchema } from './db-schema.mjs'
import { createdTables, tableOwners } from './table-ownership.mjs'

const MIGRATIONS = 'backend/src/main/resources/db/migration'
const SOURCES = 'backend/src/main/java'
const GROUPS = 'backend/src/main/java/com/example/backend'

const write = process.argv.includes('--write')
const readOrEmpty = (path) => (existsSync(path) ? readFileSync(path, 'utf8') : '')
const markdownFiles = (directory) =>
  existsSync(directory) ? readdirSync(directory).filter((name) => name.endsWith('.md')).map((name) => name.slice(0, -'.md'.length)) : []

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
const logicalTexts = new Map(DOMAINS.map((domain) => [domain, readOrEmpty(logicalPath(domain))]))
const logical = combineLogicalDesigns(DOMAINS.map((domain) => parseLogicalDesign(logicalTexts.get(domain), domain)))
const problems = [
  ...domainFileProblems(groups, markdownFiles(LOGICAL_DIRECTORY)),
  ...logicalDesignProblems(schema, logical, owners),
]
const expected = new Map([[INDEX, renderIndex(readOrEmpty(INDEX), schema, logical, postgresImage())]])
for (const domain of DOMAINS) {
  if (existsSync(logicalPath(domain))) expected.set(logicalPath(domain), withErDiagrams(logicalTexts.get(domain), schema, logical, domain))
  expected.set(physicalPath(domain), renderPhysicalDesign(schema, logical, domain))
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

for (const name of markdownFiles(PHYSICAL_DIRECTORY).filter((file) => !DOMAINS.includes(file))) {
  const path = physicalPath(name)
  if (write) {
    rmSync(path)
    console.log(`${path} を消した`)
  } else {
    problems.push(`${path} はドメインの物理設計書ではない。${WRITE_COMMAND} で消す`)
  }
}

for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || schema.tables.length === 0 ? 1 : 0)
