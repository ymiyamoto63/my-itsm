import { appendFileSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { evidenceOf, readPlaywright, readSurefire, readTestEvents, renderEvidence } from './evidence.mjs'
import { readRequirements } from './requirement-sources.mjs'

const [resultsDirectory, reportPath] = process.argv.slice(2)
if (resultsDirectory === undefined || reportPath === undefined) {
  console.error('usage: node scripts/requirements-evidence.mjs <directory of test results> <report.md>')
  process.exit(2)
}

const results = new Map()
for (const name of readdirSync(resultsDirectory, { recursive: true })) {
  const path = join(resultsDirectory, name)
  if (/(^|\/)TEST-[^/]+\.xml$/.test(name)) readSurefire(readFileSync(path, 'utf8'), results)
  else if (name.endsWith('.jsonl')) readTestEvents(readFileSync(path, 'utf8'), results)
  else if (name.endsWith('.json')) readPlaywright(JSON.parse(readFileSync(path, 'utf8')), results)
}

const declared = readRequirements()
const { problems, requirements } = evidenceOf(declared.requirements, results)
problems.unshift(...declared.problems)
const server = process.env.GITHUB_SERVER_URL ?? 'https://github.com'
const run = process.env.GITHUB_RUN_ID
  ? `${server}/${process.env.GITHUB_REPOSITORY}/actions/runs/${process.env.GITHUB_RUN_ID}`
  : '(CI の外で作った)'
const report = renderEvidence({ requirements, commit: process.env.GITHUB_SHA ?? '(不明)', run })
writeFileSync(reportPath, report)
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, report)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
