import { readFileSync } from 'node:fs'
import { redMainOf } from './main-runs.mjs'

const problems = redMainOf(JSON.parse(readFileSync(0, 'utf8')))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
