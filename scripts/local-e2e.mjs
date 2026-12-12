import { spawnSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'

const LAUNCHER = '.claude/skills/verify-itsm/scripts'
const STATE = '/tmp/verify-itsm-e2e'

export const specArguments = (paths) => paths.filter((path) => existsSync(path)).map((path) => path.replace(/^frontend\//, ''))

function run(command, args, options = {}) {
  return spawnSync(command, args, { stdio: 'inherit', ...options, env: { ...process.env, VERIFY_ITSM_STATE: STATE, ...options.env } }).status === 0
}

export function localE2e(paths) {
  const specs = specArguments(paths)
  if (specs.length === 0) return true
  if (!run('npx', ['playwright', 'install', 'chromium'], { cwd: 'frontend' })) {
    console.error('Playwright could not install Chromium for the E2E (npx playwright install chromium in frontend)')
    return false
  }
  if (!run(`${LAUNCHER}/launch.sh`, ['dev'])) {
    for (const part of ['backend', 'frontend']) {
      const log = `${STATE}/${part}.log`
      if (existsSync(log)) console.error(`--- last lines of ${part}.log ---\n${readFileSync(log, 'utf8').split('\n').slice(-40).join('\n')}`)
    }
    run(`${LAUNCHER}/cleanup.sh`, [])
    console.error(
      'The app for the E2E did not start. It needs JDK 25, Node 26 and a running Docker, and the ports 8080 and 5173 free (stop your own dev servers). Logs are printed above',
    )
    return false
  }
  try {
    return run('npx', ['playwright', 'test', ...specs], { cwd: 'frontend', env: { E2E_BASE_URL: 'http://localhost:5173' } })
  } finally {
    run(`${LAUNCHER}/cleanup.sh`, [])
  }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) process.exit(localE2e(process.argv.slice(2)) ? 0 : 1)
