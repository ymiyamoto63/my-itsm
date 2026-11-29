import { execFileSync } from 'node:child_process'
import { appendFileSync, existsSync } from 'node:fs'
import { MAIN_SOURCES, mutationScope, mutationShards } from './mutation-scope.mjs'

const git = (...args) =>
  execFileSync('git', args, { encoding: 'utf8' })
    .split('\0')
    .filter((path) => path !== '')

const diffBase = process.env.DIFF_BASE ?? ''
const result =
  diffBase === ''
    ? { scope: 'full', reason: 'not a pull request' }
    : mutationScope(git('diff', '--name-only', '-z', diffBase, 'HEAD'), existsSync)

const mainClassPaths = git('ls-files', '-z', '--', MAIN_SOURCES).filter((path) => path.endsWith('.java'))
const shards = mutationShards(result, mainClassPaths)
const summary = [
  `Mutation testing: ${result.scope} (${result.reason})`,
  ...shards.map((shard) => `- ${shard.name}`),
].join('\n')
console.log(summary)
if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `shards=${JSON.stringify(shards)}\n`)
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`)
