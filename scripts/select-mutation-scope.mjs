import { execFileSync } from 'node:child_process'
import { appendFileSync, existsSync, readFileSync } from 'node:fs'
import { MAIN_SOURCES, changedClassShards, mutationShards, requestedMutationScope } from './mutation-scope.mjs'

const git = (...args) =>
  execFileSync('git', args, { encoding: 'utf8' })
    .split('\0')
    .filter((path) => path !== '')

const request = {
  event: process.env.GITHUB_EVENT_NAME ?? '',
  labels: JSON.parse(process.env.PULL_REQUEST_LABELS || '[]') ?? [],
  changedPaths: () => git('diff', '--name-only', '-z', 'HEAD^1', 'HEAD'),
  exists: existsSync,
}
const result = requestedMutationScope(request)
const changed = changedClassShards(request)

const mainClassPaths = git('ls-files', '-z', '--', MAIN_SOURCES).filter((path) => path.endsWith('.java'))
const durations = JSON.parse(readFileSync(new URL('mutation-durations.json', import.meta.url), 'utf8'))
const shards = mutationShards(result, mainClassPaths, durations)
const summary = [
  `Mutation testing: ${result.scope} (${result.reason})`,
  ...shards.map((shard) => `- ${shard.name}`),
  `Changed classes only: ${String(changed.length)} jobs`,
].join('\n')
console.log(summary)
if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `shards=${JSON.stringify(shards)}\nchanged=${JSON.stringify(changed)}\n`)
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`)
