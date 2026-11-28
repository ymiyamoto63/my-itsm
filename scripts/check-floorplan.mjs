import { execFileSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const FLOORPLAN_REPOSITORY = 'https://github.com/haydenschmitty/floorplan'
const FLOORPLAN_COMMIT = '94f81b463b7617e06d873ac71323ce71644c8399'

function floorplanSkill() {
  const checkout = process.env.FLOORPLAN_HOME ?? join(tmpdir(), `floorplan-${FLOORPLAN_COMMIT}`)
  if (!existsSync(join(checkout, '.git'))) {
    execFileSync('git', ['init', '--quiet', checkout])
    execFileSync('git', ['-C', checkout, 'fetch', '--quiet', '--depth', '1', FLOORPLAN_REPOSITORY, FLOORPLAN_COMMIT])
    execFileSync('git', ['-C', checkout, 'checkout', '--quiet', 'FETCH_HEAD'])
  }
  return join(checkout, 'skills', 'floorplan')
}

function run(script, args) {
  return execFileSync(process.execPath, [join(skill, 'scripts', script), process.cwd(), ...args], {
    encoding: 'utf8',
    env: { ...process.env, FLOORPLAN_UNATTENDED: '1' },
    stdio: ['ignore', 'pipe', 'pipe'],
  })
}

const skill = floorplanSkill()
run('scan.mjs', [])
if (process.argv.includes('--write')) {
  process.stdout.write(run('build.mjs', []))
  process.exit(0)
}
let result
try {
  result = JSON.parse(run('build.mjs', ['--check', '--json']))
} catch (error) {
  result = JSON.parse(error.stdout)
}

const { descriptions } = result
const problems = [
  ...result.errors.map((error) => `error: ${typeof error === 'string' ? error : JSON.stringify(error)}`),
  ...result.warnings.map((warning) => `warning: ${typeof warning === 'string' ? warning : JSON.stringify(warning)}`),
  ...result.unassignedByDirectory.map((entry) => `not assigned to any part: ${JSON.stringify(entry)}`),
  ...result.partsToSplit.map((part) => `part should be split: ${JSON.stringify(part)}`),
  ...descriptions.modules.missing.map((module) => `part without a summary: ${module}`),
]
if (descriptions.files.described < descriptions.files.total) {
  problems.push(`files without a description: ${descriptions.files.total - descriptions.files.described}`)
}
if (descriptions.routes.described < descriptions.routes.total) {
  problems.push(`routes without a description: ${descriptions.routes.total - descriptions.routes.described}`)
}

for (const problem of problems) console.error(problem)
if (problems.length > 0) {
  console.error(
    '\nThe architecture map in floorplan/ no longer matches the code. ' +
      'Update it with the floorplan skill ("update the floorplan") and commit floorplan/architecture.json and floorplan/descriptions/.',
  )
  process.exit(1)
}
console.log(
  `floorplan is up to date: ${String(descriptions.files.total)} files and ${String(descriptions.routes.total)} routes described`,
)
