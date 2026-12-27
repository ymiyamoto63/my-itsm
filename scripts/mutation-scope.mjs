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

export function changedMutatedClasses(changedPaths, exists) {
  const javaPaths = changedPaths.filter((path) => path.endsWith('.java'))
  const mainSources = new Set(javaPaths.filter((path) => path.startsWith(MAIN_SOURCES) && exists(path)))
  for (const testPath of javaPaths.filter((path) => path.startsWith(TEST_SOURCES))) {
    const mainSource = testedMainSource(testPath)
    if (mainSource !== null && exists(mainSource)) mainSources.add(mainSource)
  }
  return [...mainSources].map((path) => classOf(path, MAIN_SOURCES)).filter(isMutated).sort()
}

export function mutationScope(changedPaths, exists) {
  if (changedPaths.some((path) => BUILD_FILES.some((build) => path === build || (build.endsWith('/') && path.startsWith(build))))) {
    return { scope: 'full', reason: 'the backend build changed' }
  }
  const deletedTest = changedPaths.find((path) => path.startsWith(TEST_SOURCES) && path.endsWith('.java') && !exists(path))
  if (deletedTest !== undefined) return { scope: 'full', reason: `${deletedTest} was deleted` }
  const changed = changedMutatedClasses(changedPaths, exists)
  if (changed.length === 0) return { scope: 'skip', reason: 'no mutated backend production code or its tests changed' }
  const classes = [...new Set(changed.map((name) => featureOf(name)))].sort()
  return { scope: 'classes', reason: `${String(changed.length)} changed classes in ${String(classes.length)} features`, classes }
}

export function featureOf(className, levelsBelowFeature = 0) {
  const parts = className.split('.')
  const depth = (parts[3] === SHARED ? 3 : 4) + levelsBelowFeature
  return parts.length > depth + 1 ? `${parts.slice(0, depth + 1).join('.')}.*` : className
}

export function targetClassesArgument(classes) {
  return [...new Set([CLASS_THAT_ALWAYS_HAS_MUTANTS, ...classes])]
    .flatMap((name) => (name.endsWith('.*') ? [name] : [name, `${name}$*`]))
    .join(',')
}

export const MOST_SHARDS = 16
export const LONGEST_UNIT_SECONDS = 600
export const SHARD_OVERHEAD_SECONDS = 200
export const SECONDS_PER_CLASS = 15

const shortName = (group) => group.replace(/^com\.example\.backend\./, '').replace(/\.\*$/, '')
const membersOf = (group, mainClasses) =>
  group.endsWith('.*') ? mainClasses.filter((name) => name.startsWith(group.slice(0, -'*'.length))) : [group]

function secondsOf(group, mainClasses, durations) {
  const recorded = durations[shortName(group)]
  if (recorded !== undefined) return recorded
  return membersOf(group, mainClasses).length * SECONDS_PER_CLASS
}

function splitLongUnit(group, mainClasses, durations) {
  if (!group.endsWith('.*')) return [{ group, seconds: secondsOf(group, mainClasses, durations) }]
  const members = membersOf(group, mainClasses)
  const seconds = secondsOf(group, mainClasses, durations)
  if (members.length <= MOST_CLASSES_IN_ONE_SHARD && seconds <= LONGEST_UNIT_SECONDS) return [{ group, seconds }]
  const layers = [...new Set(members.map((name) => featureOf(name, 1)))].sort()
  if (layers.length === 1) return [{ group, seconds }]
  return layers.map((layer) => {
    const recorded = durations[shortName(layer)]
    const share = membersOf(layer, mainClasses).length / members.length
    return { group: layer, seconds: recorded ?? seconds * share }
  })
}

function pack(units) {
  const ordered = [...units].sort((a, b) => b.seconds - a.seconds || a.group.localeCompare(b.group))
  const bins = Array.from({ length: Math.min(MOST_SHARDS, ordered.length) }, () => ({ groups: [], seconds: 0 }))
  for (const unit of ordered) {
    const lightest = bins.reduce((best, bin) => (bin.seconds < best.seconds ? bin : best))
    lightest.groups.push(unit.group)
    lightest.seconds += unit.seconds
  }
  return bins.map((bin) => bin.groups.sort())
}

export function mutationShards(result, mainClassPaths, durations = {}) {
  if (result.scope === 'skip') return []
  const mainClasses = mainClassPaths.map((path) => classOf(path, MAIN_SOURCES)).filter(isMutated)
  const groups = result.scope === 'full' ? [...new Set(mainClasses.map((name) => featureOf(name)))].sort() : result.classes
  const units = groups.flatMap((group) => splitLongUnit(group, mainClasses, durations))
  return pack(units)
    .map((shard) => ({ name: shard.map(shortName).join(' + '), targetClasses: targetClassesArgument(shard) }))
    .sort((a, b) => (a.name < b.name ? -1 : 1))
}

export const MOST_CHANGED_CLASSES_IN_ONE_SHARD = 12
export const MOST_CHANGED_SHARDS = 4

export function changedClassShards({ event, labels, changedPaths, exists }) {
  if (event !== 'pull_request' || labels.includes(MUTATION_LABEL)) return []
  const classes = changedMutatedClasses(changedPaths().filter((path) => path.startsWith(MAIN_SOURCES)), exists)
  const count = Math.ceil(classes.length / MOST_CHANGED_CLASSES_IN_ONE_SHARD)
  if (count > MOST_CHANGED_SHARDS) return []
  const tests = classes.some((name) => name.split('.')[3] === SHARED)
    ? 'com.example.backend.*'
    : [...new Set(classes.map((name) => featureOf(name)))].sort().join(',')
  return Array.from({ length: count }, (_, shard) => ({
    name: `${String(shard + 1)}/${String(count)}`,
    targetClasses: classes
      .filter((_name, index) => index % count === shard)
      .flatMap((name) => [name, `${name}$*`])
      .join(','),
    targetTests: tests,
  }))
}

export function unitSecondsOfShard(shardName, stepSeconds, mainClassPaths) {
  const mainClasses = mainClassPaths.map((path) => classOf(path, MAIN_SOURCES)).filter(isMutated)
  const units = shardName.split(' + ')
  const sizes = units.map((unit) => {
    const full = `com.example.backend.${unit}`
    return Math.max(1, mainClasses.filter((name) => name === full || name.startsWith(`${full}.`)).length)
  })
  const total = sizes.reduce((sum, size) => sum + size, 0)
  const work = Math.max(0, stepSeconds - SHARD_OVERHEAD_SECONDS)
  return Object.fromEntries(units.map((unit, index) => [unit, Math.round((work * sizes[index]) / total)]))
}
