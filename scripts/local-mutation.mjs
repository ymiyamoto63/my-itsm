import { spawnSync } from 'node:child_process'
import { pathToFileURL } from 'node:url'
import { featureOf, targetClassesArgument } from './mutation-scope.mjs'

const SHARED_PACKAGE = 'com.example.backend.shared.'

const EVERY_MUTANT = ['-Dpitest.mutationThreshold=100', '-Dpitest.maxSurviving=0']

const classPatterns = (classes) => classes.flatMap((name) => [name, `${name}$*`]).join(',')

export function quickTargetTests(classes) {
  if (classes.some((name) => name.startsWith(SHARED_PACKAGE))) return null
  return [...new Set(classes.map((name) => featureOf(name)))].sort().join(',')
}

export function mutationRuns(classes) {
  const full = { name: 'all tests', properties: [`-DtargetClasses=${targetClassesArgument(classes)}`, ...EVERY_MUTANT] }
  const tests = quickTargetTests(classes)
  if (tests === null) return [full]
  return [{ name: 'tests of the same features', properties: [`-DtargetClasses=${classPatterns(classes)}`, `-DtargetTests=${tests}`, '-DfailWhenNoMutations=false', ...EVERY_MUTANT] }, full]
}

function pit(run) {
  console.log(`mutation testing with ${run.name}`)
  const args = ['../scripts/fail-on-warnings.sh', './mvnw', '-B', 'test-compile', 'org.pitest:pitest-maven:mutationCoverage', ...run.properties]
  return spawnSync('../scripts/quiet.sh', args, { cwd: 'backend', stdio: 'inherit' }).status === 0
}

export function localMutation(classes) {
  const [first, ...rest] = mutationRuns(classes)
  if (pit(first)) return true
  for (const run of rest) {
    console.log('some mutants survived the tests of the same features; trying again with every test')
    if (pit(run)) return true
  }
  console.error(
    'Mutants survived in the changed classes: add or sharpen tests so that each one is killed (backend/target/pit-reports/mutations.xml lists them). ' +
      'A mutant that no test can kill (the mutated code behaves the same) is excluded by annotating its method with @DoNotMutate("why it is equivalent")',
  )
  return false
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) process.exit(localMutation(process.argv.slice(2)) ? 0 : 1)
