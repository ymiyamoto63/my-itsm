import { existsSync, readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { REQUIREMENTS_DIRECTORY, requirementProblems, roadmapRequirementProblems } from './requirements.mjs'

const JAVA_TESTS = 'backend/src/test/java'
const javaSources = new Map(
  readdirSync(JAVA_TESTS, { recursive: true })
    .filter((name) => name.endsWith('.java'))
    .map((name) => [name.split('/').pop().replace(/\.java$/, ''), join(JAVA_TESTS, name)]),
)
const quoted = (title) => ["'", '"', '`'].map((quote) => `${quote}${title}${quote}`)

function testExists(test) {
  if (test.kind === 'java') {
    const path = javaSources.get(test.className)
    return path !== undefined && new RegExp(`\\bvoid ${test.method}\\(`).test(readFileSync(path, 'utf8'))
  }
  if (!existsSync(test.path)) return false
  const source = readFileSync(test.path, 'utf8')
  return quoted(test.title).some((title) => source.includes(title))
}

const files = Object.fromEntries(
  readdirSync(REQUIREMENTS_DIRECTORY)
    .filter((name) => name.endsWith('.json'))
    .map((name) => [`${REQUIREMENTS_DIRECTORY}/${name}`, readFileSync(join(REQUIREMENTS_DIRECTORY, name), 'utf8')]),
)
const { problems, ids } = requirementProblems(files, testExists)
problems.push(...roadmapRequirementProblems(readFileSync('docs/roadmap.md', 'utf8'), ids))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
