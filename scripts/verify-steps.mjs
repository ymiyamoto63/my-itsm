import { existsSync } from 'node:fs'
import { isE2eSpec } from './e2e-changes.mjs'
import { changedMutatedClasses } from './mutation-scope.mjs'

export const VERIFY_COMMAND = 'node scripts/verify.mjs'

const BACKEND = { name: 'backend', cwd: 'backend', command: '../scripts/quiet.sh ../scripts/fail-on-warnings.sh ./mvnw spotless:apply verify' }
const BACKEND_QUICK = {
  name: 'backend compile',
  cwd: 'backend',
  command: '../scripts/quiet.sh ../scripts/fail-on-warnings.sh ./mvnw spotless:apply test-compile',
}
const FRONTEND_INSTALL = { name: 'frontend install', cwd: 'frontend', command: '../scripts/quiet.sh npm ci' }
const FRONTEND = {
  name: 'frontend',
  cwd: 'frontend',
  command: '../scripts/quiet.sh npm run format && ../scripts/quiet.sh ../scripts/fail-on-warnings.sh npm run check',
}
const FRONTEND_QUICK = {
  name: 'frontend lint and build',
  cwd: 'frontend',
  command: '../scripts/quiet.sh npm run format && ../scripts/quiet.sh ../scripts/fail-on-warnings.sh npm run lint && ../scripts/quiet.sh npm run build',
}
const SCRIPT_TESTS = { name: 'script tests', cwd: '.', command: 'scripts/quiet.sh node --test scripts/*.test.mjs' }
const mutation = (classes) => ({
  name: 'mutation testing of the changed classes',
  cwd: '.',
  command: `node scripts/local-mutation.mjs ${classes.join(' ')}`,
})
const e2e = (specs) => ({ name: 'e2e', cwd: '.', command: `scripts/quiet.sh node scripts/local-e2e.mjs ${specs.join(' ')}` })
const CHECKS = { name: 'repository checks', cwd: '.', command: 'node scripts/run-checks.mjs' }

export function verifySteps({ changedPaths, frontendInstalled, frontendBuilt, quick = false, exists = existsSync }) {
  const all = changedPaths === null
  const touches = (prefix) => all || changedPaths.some((path) => path.startsWith(prefix))
  const steps = []
  if (touches('backend/')) steps.push(quick ? BACKEND_QUICK : BACKEND)
  const classes = all || quick ? [] : changedMutatedClasses(changedPaths, exists)
  if (classes.length > 0) steps.push(mutation(classes))
  if (!frontendInstalled) steps.push(FRONTEND_INSTALL)
  if (touches('frontend/') || !frontendBuilt) steps.push(quick ? FRONTEND_QUICK : FRONTEND)
  if (touches('scripts/')) steps.push(SCRIPT_TESTS)
  const specs = all || quick ? [] : changedPaths.filter(isE2eSpec)
  if (specs.length > 0) steps.push(e2e(specs))
  steps.push(CHECKS)
  return steps
}

export const isGitPush = (command) => /(^|[\s;&|(])git(\s+-\S+(\s+[^-\s]\S*)?)*\s+push\b/.test(command)

export function rewrittenProblem(before, after) {
  if (before === after) return null
  return `verify rewrote files (formatting or generated documents). Review the changes with git status and git diff, commit them, and run ${VERIFY_COMMAND} again`
}
