import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { collectRequirements, fileRequirements, javaRequirements } from './requirements.mjs'

const JAVA_TESTS = 'backend/src/test/java'
const E2E_TESTS = 'frontend/e2e'

const sourcesIn = (directory, suffix) =>
  readdirSync(directory, { recursive: true })
    .filter((name) => name.endsWith(suffix))
    .map((name) => join(directory, name))

function readSources() {
  return [
    ...sourcesIn(JAVA_TESTS, '.java').map((path) => javaRequirements(readFileSync(path, 'utf8'), path)),
    ...[...sourcesIn(E2E_TESTS, '.spec.ts'), ...sourcesIn('scripts', '.test.mjs')].map((path) =>
      fileRequirements(readFileSync(path, 'utf8'), path),
    ),
  ]
}

export const readDeclarations = () => readSources().flatMap(({ declarations }) => declarations)

export function readRequirements() {
  const read = readSources()
  const collected = collectRequirements(read.flatMap(({ declarations }) => declarations))
  return { problems: [...read.flatMap(({ problems }) => problems), ...collected.problems], requirements: collected.requirements }
}
