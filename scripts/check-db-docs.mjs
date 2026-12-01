import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname } from 'node:path'
import {
  LOGICAL_DESIGN,
  PHYSICAL_DESIGN,
  WRITE_COMMAND,
  logicalDesignProblems,
  parseLogicalDesign,
  renderPhysicalDesign,
  withErDiagrams,
} from './db-docs.mjs'
import { postgresImage, readSchema } from './db-schema.mjs'

const write = process.argv.includes('--write')
const readOrEmpty = (path) => {
  try {
    return readFileSync(path, 'utf8')
  } catch {
    return ''
  }
}

const schema = readSchema()
const logicalText = readOrEmpty(LOGICAL_DESIGN)
const logical = parseLogicalDesign(logicalText)
const problems = logicalDesignProblems(schema, logical)
const expected = {
  [LOGICAL_DESIGN]: withErDiagrams(logicalText, schema, logical),
  [PHYSICAL_DESIGN]: renderPhysicalDesign(schema, logical, postgresImage()),
}

for (const [path, text] of Object.entries(expected)) {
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
