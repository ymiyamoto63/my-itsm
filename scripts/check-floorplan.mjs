import { execFileSync } from 'node:child_process'
import { mkdirSync } from 'node:fs'
import { join } from 'node:path'
import { floorplanSkill } from './floorplan-checkout.mjs'
import { writeDbDesign } from './write-db-design.mjs'

function run(script, args) {
  return execFileSync(process.execPath, [join(skill, 'scripts', script), process.cwd(), ...args], {
    encoding: 'utf8',
    env: { ...process.env, FLOORPLAN_UNATTENDED: '1' },
    stdio: ['ignore', 'pipe', 'pipe'],
  })
}

const skill = floorplanSkill()
run('scan.mjs', [])
if (process.argv.includes('--write') || process.argv.includes('--export')) {
  process.stdout.write(run('build.mjs', []))
  const pages = ['floorplan/db.html']
  if (process.argv.includes('--export')) {
    mkdirSync('floorplan/public', { recursive: true })
    execFileSync(process.execPath, ['floorplan/serve.mjs', '--export', 'floorplan/public/index.html'], { stdio: 'inherit' })
    pages.push('floorplan/public/db.html')
  }
  const schema = await writeDbDesign(pages)
  console.log(`DB design of ${String(schema.tables.length)} tables written to ${pages.join(', ')}`)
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
      'Install the floorplan plugin (see AGENTS.md), ask it to "update the floorplan", and commit floorplan/architecture.json and floorplan/descriptions/.',
  )
  process.exit(1)
}
console.log(
  `floorplan is up to date: ${String(descriptions.files.total)} files and ${String(descriptions.routes.total)} routes described`,
)
