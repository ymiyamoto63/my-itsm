import { execFileSync } from 'node:child_process'
import { readFileSync, readdirSync } from 'node:fs'
import { join } from 'node:path'
import { collectRequirements, fileRequirements, javaRequirements } from './requirements.mjs'

const JAVA_TESTS = 'backend/src/test/java'
const E2E_TESTS = 'frontend/e2e'
const SCRIPTS = 'scripts'

export const workingTree = {
  list: (directory) => readdirSync(directory, { recursive: true }).map((name) => join(directory, name)),
  read: (path) => readFileSync(path, 'utf8'),
}

export function gitTree(commit) {
  const git = (...args) => execFileSync('git', args, { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 })
  return {
    list: (directory) => git('ls-tree', '-r', '--name-only', commit, '--', directory).split('\n').filter(Boolean),
    read: (path) => git('show', `${commit}:${path}`),
  }
}

function readSources(tree) {
  const sourcesIn = (directory, suffix) => tree.list(directory).filter((path) => path.endsWith(suffix))
  return [
    ...sourcesIn(JAVA_TESTS, '.java').map((path) => javaRequirements(tree.read(path), path)),
    ...[...sourcesIn(E2E_TESTS, '.spec.ts'), ...sourcesIn(SCRIPTS, '.test.mjs')].map((path) => fileRequirements(tree.read(path), path)),
  ]
}

export const readDeclarations = (tree = workingTree) => readSources(tree).flatMap(({ declarations }) => declarations)

export function readRequirements(tree = workingTree) {
  const read = readSources(tree)
  const collected = collectRequirements(read.flatMap(({ declarations }) => declarations))
  return { problems: [...read.flatMap(({ problems }) => problems), ...collected.problems], requirements: collected.requirements }
}
