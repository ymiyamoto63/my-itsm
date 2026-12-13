import { execFileSync } from 'node:child_process'
import { readFileSync, writeFileSync } from 'node:fs'
import { MAIN_SOURCES, unitSecondsOfShard } from './mutation-scope.mjs'

export const DURATIONS_PATH = new URL('mutation-durations.json', import.meta.url)
const JOB_NAME = /^Backend mutation testing \((.+?)(?:, every mutant must be killed|, at least 95% of the mutants killed)\)$/
const MUTATION_STEP = 'mutationCoverage'

export function durationsOfRun(jobs, mainClassPaths) {
  const durations = {}
  for (const job of jobs) {
    const shard = JOB_NAME.exec(job.name)?.[1]
    if (shard === undefined || job.conclusion !== 'success') continue
    const step = job.steps.find((candidate) => candidate.name.includes(MUTATION_STEP))
    if (step === undefined) continue
    const seconds = (Date.parse(step.completed_at) - Date.parse(step.started_at)) / 1000
    Object.assign(durations, unitSecondsOfShard(shard, seconds, mainClassPaths))
  }
  return durations
}

export function mergedDurations(recorded, measured) {
  const merged = { ...recorded, ...measured }
  return Object.fromEntries(Object.keys(merged).sort().map((unit) => [unit, merged[unit]]))
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const runId = process.argv[2]
  if (!/^\d+$/.test(runId ?? '')) {
    console.error('使い方: node scripts/record-mutation-durations.mjs <全件のミューテーションテストを実行した CI の run id>')
    process.exit(1)
  }
  const jobs = JSON.parse(
    execFileSync('gh', ['api', `repos/{owner}/{repo}/actions/runs/${runId}/jobs?per_page=100`], { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 }),
  ).jobs
  const mainClassPaths = execFileSync('git', ['ls-files', '-z', '--', MAIN_SOURCES], { encoding: 'utf8' })
    .split('\0')
    .filter((path) => path.endsWith('.java'))
  const recorded = JSON.parse(readFileSync(DURATIONS_PATH, 'utf8'))
  writeFileSync(DURATIONS_PATH, `${JSON.stringify(mergedDurations(recorded, durationsOfRun(jobs, mainClassPaths)), null, 2)}\n`)
}
