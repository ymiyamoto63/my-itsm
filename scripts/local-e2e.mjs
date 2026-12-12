import { execFileSync, spawnSync } from 'node:child_process'
import { appendFileSync, existsSync, readFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'
import { workingTree } from './verify.mjs'

const LAUNCHER = '.claude/skills/verify-itsm/scripts'
const OWN_STATE = '/tmp/verify-itsm-e2e'
const SHARED_STATE = '/tmp/verify-itsm'
const BASE_URL = 'http://localhost:5173'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()

export const specArguments = (paths) => paths.filter((path) => existsSync(path)).map((path) => path.replace(/^frontend\//, ''))

export const passKey = (spec, tree) => `${spec}\t${tree.frontend}\t${tree.backend}`

export const notYetPassed = (specs, tree, passed) => specs.filter((spec) => !passed.has(passKey(spec, tree)))

export function reusableInstance(instanceEnv, backendChangedSince) {
  if (instanceEnv === null) return false
  const fields = Object.fromEntries(instanceEnv.split('\n').filter(Boolean).map((line) => line.split('=')))
  return fields.MODE === 'dev' && fields.COMMIT !== undefined && !backendChangedSince(fields.COMMIT)
}

function run(command, args, options = {}) {
  return spawnSync(command, args, { stdio: 'inherit', ...options, env: { ...process.env, VERIFY_ITSM_STATE: OWN_STATE, ...options.env } }).status === 0
}

const readOrNull = (path) => (existsSync(path) ? readFileSync(path, 'utf8') : null)

function backendChangedSince(commit) {
  return spawnSync('git', ['diff', '--quiet', commit, '--', 'backend'], { stdio: 'ignore' }).status !== 0
}

const responds = () => spawnSync('curl', ['-fs', '-o', '/dev/null', '--max-time', '2', `${BASE_URL}/`], { stdio: 'ignore' }).status === 0

function launch() {
  if (run(`${LAUNCHER}/launch.sh`, ['dev'])) return true
  for (const part of ['backend', 'frontend']) {
    const log = readOrNull(`${OWN_STATE}/${part}.log`)
    if (log !== null) console.error(`--- last lines of ${part}.log ---\n${log.split('\n').slice(-40).join('\n')}`)
  }
  run(`${LAUNCHER}/cleanup.sh`, [])
  console.error(
    'The app for the E2E did not start. It needs JDK 25, Node 26 and a running Docker, and the ports 8080 and 5173 free (stop your own dev servers, or start the app with the verify-itsm skill: launch.sh dev, which is then reused). Logs are printed above',
  )
  return false
}

export function localE2e(paths) {
  const found = specArguments(paths)
  if (found.length === 0) return true
  const snapshot = workingTree()
  const tree = { frontend: git('rev-parse', `${snapshot}:frontend`), backend: git('rev-parse', `${snapshot}:backend`) }
  const record = git('rev-parse', '--git-path', 'e2e-passed')
  const specs = notYetPassed(found, tree, new Set((readOrNull(record) ?? '').split('\n')))
  if (specs.length === 0) {
    console.log(`the changed E2E already passed on this frontend and backend: ${found.join(' ')}`)
    return true
  }
  if (!run('npx', ['playwright', 'install', 'chromium'], { cwd: 'frontend' })) {
    console.error('Playwright could not install Chromium for the E2E (npx playwright install chromium in frontend)')
    return false
  }
  const reuse = reusableInstance(readOrNull(`${SHARED_STATE}/instance.env`), backendChangedSince) && responds()
  if (reuse) console.log(`reusing the app started by the verify-itsm skill (${SHARED_STATE})`)
  else if (!launch()) return false
  try {
    const passed = run('npx', ['playwright', 'test', ...specs], { cwd: 'frontend', env: { E2E_BASE_URL: BASE_URL } })
    if (passed) appendFileSync(record, specs.map((spec) => `${passKey(spec, tree)}\n`).join(''))
    return passed
  } finally {
    if (!reuse) run(`${LAUNCHER}/cleanup.sh`, [])
  }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) process.exit(localE2e(process.argv.slice(2)) ? 0 : 1)
