import { readdirSync, readFileSync } from 'node:fs'
import { workflowProblems } from './ci-workflow.mjs'

const problems = workflowProblems({
  workflow: readFileSync('.github/workflows/ci.yml', 'utf8'),
  checkScripts: readdirSync('scripts').filter((name) => /^check-.+\.mjs$/.test(name)),
  documents: Object.fromEntries(['AGENTS.md', 'README.md'].map((path) => [path, readFileSync(path, 'utf8')])),
})
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
