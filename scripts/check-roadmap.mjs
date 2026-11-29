import { readFileSync } from 'node:fs'
import { roadmapProblems } from './roadmap.mjs'

const problems = roadmapProblems(readFileSync('docs/roadmap.md', 'utf8'))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
