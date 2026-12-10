import { existsSync, readFileSync } from 'node:fs'
import { agentInstructionsProblems } from './agent-instructions.mjs'

const read = (path) => (existsSync(path) ? readFileSync(path, 'utf8') : null)
const problems = agentInstructionsProblems({ agents: read('AGENTS.md'), claude: read('CLAUDE.md') })
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
