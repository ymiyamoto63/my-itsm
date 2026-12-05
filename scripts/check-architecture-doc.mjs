import { readdirSync, readFileSync } from 'node:fs'
import { architectureDocProblems } from './architecture-doc.mjs'

function featuresByGroup(root) {
  const groups = readdirSync(root, { withFileTypes: true }).filter((entry) => entry.isDirectory() && entry.name !== 'shared')
  return Object.fromEntries(
    groups.map((group) => [
      group.name,
      readdirSync(`${root}/${group.name}`, { withFileTypes: true })
        .filter((entry) => entry.isDirectory())
        .map((entry) => entry.name),
    ]),
  )
}

const problems = architectureDocProblems(
  readFileSync('docs/architecture.md', 'utf8'),
  featuresByGroup('backend/src/main/java/com/example/backend'),
  featuresByGroup('frontend/src/features'),
)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
