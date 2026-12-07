import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { snowflakeProblems } from './snowflake.mjs'

const directory = 'snowflake/setup'
const files = readdirSync(directory)
  .filter((name) => name.endsWith('.sql'))
  .sort()
  .map((name) => ({ path: join(directory, name), sql: readFileSync(join(directory, name), 'utf8') }))
const problems = snowflakeProblems(files)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
