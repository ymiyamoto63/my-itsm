import { execFileSync } from 'node:child_process'
import { appendFileSync } from 'node:fs'
import { changeScope } from './change-scope.mjs'

const result = changeScope({
  event: process.env.GITHUB_EVENT_NAME ?? '',
  changedPaths: () =>
    execFileSync('git', ['diff', '--name-only', '-z', 'HEAD^1', 'HEAD'], { encoding: 'utf8' })
      .split('\0')
      .filter((path) => path !== ''),
})
const summary = `Code jobs: ${result.code ? 'run' : 'skip'} (${result.reason})`
console.log(summary)
if (process.env.GITHUB_OUTPUT) {
  appendFileSync(process.env.GITHUB_OUTPUT, `code=${String(result.code)}\nbrowser-coverage=${String(result.browserCoverage)}\n`)
}
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`)
