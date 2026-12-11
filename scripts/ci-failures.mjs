import { execFileSync } from 'node:child_process'
import { failureExcerpt, failuresToShow, jobIdOf, repositoryOf } from './ci-logs.mjs'

const target = process.argv[2]
if (target === undefined) {
  console.error('usage: node scripts/ci-failures.mjs <PR の番号 | コミット | ブランチ>')
  process.exit(2)
}

const api = (path) => execFileSync('gh', ['api', path], { encoding: 'utf8', maxBuffer: 1 << 30 })
const repository = repositoryOf(execFileSync('git', ['remote', 'get-url', 'origin'], { encoding: 'utf8' }))
const ref = /^\d+$/.test(target) ? JSON.parse(api(`repos/${repository}/pulls/${target}`)).head.sha : target
const runs = JSON.parse(api(`repos/${repository}/commits/${ref}/check-runs?per_page=100`)).check_runs
const failed = failuresToShow(runs, 'CI passed')
const pending = runs.filter((run) => run.status !== 'completed').length

console.log(`${ref}: ${runs.length} 件のうち失敗 ${failed.length} 件、実行中 ${pending} 件`)
for (const run of failed) {
  console.log(`\n✗ ${run.name}`)
  const job = run.app?.slug === 'github-actions' ? jobIdOf(run.details_url) : null
  console.log(job === null ? (run.output?.summary ?? run.details_url) : failureExcerpt(api(`repos/${repository}/actions/jobs/${job}/logs`)))
}
