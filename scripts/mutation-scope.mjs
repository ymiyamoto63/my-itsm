export const MAIN_SOURCES = 'backend/src/main/java/'
const TEST_SOURCES = 'backend/src/test/java/'
const BUILD_FILES = ['backend/pom.xml', 'backend/mvnw', 'backend/.mvn/']
const TEST_SUFFIXES = ['Tests', 'Test']
const FEATURE_DEPTH = 3
export const CLASS_THAT_ALWAYS_HAS_MUTANTS = 'com.example.backend.shared.domain.Text'

function classOf(sourcePath, root) {
  return sourcePath.slice(root.length, -'.java'.length).replaceAll('/', '.')
}

function testedMainSource(testPath) {
  const withoutExtension = testPath.slice(TEST_SOURCES.length, -'.java'.length)
  const suffix = TEST_SUFFIXES.find((candidate) => withoutExtension.endsWith(candidate))
  return suffix === undefined ? null : `${MAIN_SOURCES}${withoutExtension.slice(0, -suffix.length)}.java`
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
  if (mainSources.size === 0) return { scope: 'skip', reason: 'no backend production code or its tests changed' }
  const changed = [...mainSources].map((path) => classOf(path, MAIN_SOURCES))
  const classes = [...new Set(changed.map(featureOf))].sort()
  return { scope: 'classes', reason: `${String(changed.length)} changed classes in ${String(classes.length)} features`, classes }
}

function featureOf(className) {
  const parts = className.split('.')
  return parts.length > FEATURE_DEPTH + 1 ? `${parts.slice(0, FEATURE_DEPTH + 1).join('.')}.*` : className
}

export function targetClassesArgument(classes) {
  return [...new Set([CLASS_THAT_ALWAYS_HAS_MUTANTS, ...classes])]
    .flatMap((name) => (name.endsWith('.*') ? [name] : [name, `${name}$*`]))
    .join(',')
}

export function mutationShards(result, mainClassPaths) {
  if (result.scope === 'skip') return []
  const groups = result.scope === 'full' ? [...new Set(mainClassPaths.map((path) => featureOf(classOf(path, MAIN_SOURCES))))].sort() : result.classes
  return groups.map((group) => ({ name: group.replace(/^com\.example\.backend\./, '').replace(/\.\*$/, ''), targetClasses: targetClassesArgument([group]) }))
}
