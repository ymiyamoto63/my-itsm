import { readFileSync } from 'node:fs'
import { readRequirements } from './requirement-sources.mjs'
import { roadmapRequirementProblems } from './requirements.mjs'

const { problems, requirements } = readRequirements()
problems.push(...roadmapRequirementProblems(readFileSync('docs/roadmap.md', 'utf8'), new Set(requirements.map(({ id }) => id))))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
