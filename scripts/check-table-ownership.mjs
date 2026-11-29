import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { createdTables, tableOwnershipProblems } from './table-ownership.mjs'

const MIGRATIONS = 'backend/src/main/resources/db/migration'
const SOURCES = 'backend/src/main/java'
const tables = createdTables(readdirSync(MIGRATIONS).filter((name) => name.endsWith('.sql')).map((name) => readFileSync(join(MIGRATIONS, name), 'utf8')))
const sources = readdirSync(SOURCES, { recursive: true })
  .filter((name) => name.endsWith('.java'))
  .map((name) => join(SOURCES, name))
  .map((path) => ({ path, text: readFileSync(path, 'utf8') }))
const problems = tableOwnershipProblems(sources, tables)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 || tables.size === 0 || sources.length === 0 ? 1 : 0)
