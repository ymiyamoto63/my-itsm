import { readFileSync } from 'node:fs'

export const MAIN_SOURCES = 'backend/src/main/java/'
const TEST_SOURCES = 'backend/src/test/java/'
const BUILD_FILES = ['backend/pom.xml', 'backend/mvnw', 'backend/.mvn/']
const TEST_SUFFIXES = ['Tests', 'Test']
const SHARED = 'shared'
export const CLASS_THAT_ALWAYS_HAS_MUTANTS = 'com.example.backend.shared.domain.Text'
export const MOST_CLASSES_IN_ONE_SHARD = 60

export function excludedClassPatterns(pom) {
  const block = /<excludedClasses>([\s\S]*?)<\/excludedClasses>/.exec(pom)?.[1] ?? ''
  return [...block.matchAll(/<param>([^<]+)<\/param>/g)].map(
    (match) => new RegExp(`^${match[1].trim().replaceAll('.', '\\.').replaceAll('*', '.*')}$`),
  )
}

const EXCLUDED = excludedClassPatterns(readFileSync(new URL('../backend/pom.xml', import.meta.url), 'utf8'))

export const isMutated = (className) => !EXCLUDED.some((pattern) => pattern.test(className))

function classOf(sourcePath, root) {
  return sourcePath.slice(root.length, -'.java'.length).replaceAll('/', '.')
}

function testedMainSource(testPath) {
  const withoutExtension = testPath.slice(TEST_SOURCES.length, -'.java'.length)
  const suffix = TEST_SUFFIXES.find((candidate) => withoutExtension.endsWith(candidate))
  return suffix === undefined ? null : `${MAIN_SOURCES}${withoutExtension.slice(0, -suffix.length)}.java`
}

export const MUTATION_LABEL = 'mutation-testing'

export function requestedMutationScope({ event, labels, changedPaths, exists }) {
  if (event === 'workflow_dispatch') return { scope: 'full', reason: 'started by hand at the end of a phase' }
  if (event === 'pull_request' && labels.includes(MUTATION_LABEL)) return mutationScope(changedPaths(), exists)
  return { scope: 'skip', reason: `runs only when started by hand or on a pull request labelled ${MUTATION_LABEL}` }
}

export function mutationScope(changedPaths, exists) {
  if (changedPaths.some((path) => BUILD_FILES.some((build) => path === build || (build.endsWith('/') && path.startsWith(build))))) {
    return { scope: 'full', reason: 'the backend build changed' }
  }
  const javaPaths = changedPaths.filter((path) => path.endsWith('.java'))
  const deletedTest = javaPaths.find((path) => path.startsWith(TEST_SOURCES) && !exists(path))
  if (deletedTest !== undefined) return { scope: 'full', reason: `${deletedTest} was deleted` }
  const mainSources = new Set(javaPaths.filter((path) => path.startsWith(MAIN_SOURCES) && exists(path)))
  for (const testPath of javaPaths.filter((path) => path.startsWith(TEST_SOURCES))) {
    const mainSource = testedMainSource(testPath)
    if (mainSource !== null && exists(mainSource)) mainSources.add(mainSource)
  }
  const changed = [...mainSources].map((path) => classOf(path, MAIN_SOURCES)).filter(isMutated)
  if (changed.length === 0) return { scope: 'skip', reason: 'no mutated backend production code or its tests changed' }
  const classes = [...new Set(changed.map((name) => featureOf(name)))].sort()
  return { scope: 'classes', reason: `${String(changed.length)} changed classes in ${String(classes.length)} features`, classes }
}

function featureOf(className, levelsBelowFeature = 0) {
  const parts = className.split('.')
  const depth = (parts[3] === SHARED ? 3 : 4) + levelsBelowFeature
  return parts.length > depth + 1 ? `${parts.slice(0, depth + 1).join('.')}.*` : className
}

export function targetClassesArgument(classes) {
  return [...new Set([CLASS_THAT_ALWAYS_HAS_MUTANTS, ...classes])]
    .flatMap((name) => (name.endsWith('.*') ? [name] : [name, `${name}$*`]))
    .join(',')
}

function splitByLayer(group, mainClasses) {
  if (!group.endsWith('.*')) return [group]
  const prefix = group.slice(0, -'*'.length)
  const members = mainClasses.filter((name) => name.startsWith(prefix))
  if (members.length <= MOST_CLASSES_IN_ONE_SHARD) return [group]
  return [...new Set(members.map((name) => featureOf(name, 1)))].sort()
}

export function mutationShards(result, mainClassPaths) {
  if (result.scope === 'skip') return []
  const mainClasses = mainClassPaths.map((path) => classOf(path, MAIN_SOURCES)).filter(isMutated)
  const groups = result.scope === 'full' ? [...new Set(mainClasses.map((name) => featureOf(name)))].sort() : result.classes
  return groups
    .flatMap((group) => splitByLayer(group, mainClasses))
    .map((group) => ({ name: group.replace(/^com\.example\.backend\./, '').replace(/\.\*$/, ''), targetClasses: targetClassesArgument([group]) }))
}
