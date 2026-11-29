import { execFileSync } from 'node:child_process'
import { appendFileSync, existsSync } from 'node:fs'
import { mutationScope, targetClassesArgument } from './mutation-scope.mjs'

const diffBase = process.env.DIFF_BASE ?? ''
const result =
  diffBase === ''
    ? { scope: 'full', reason: 'not a pull request' }
    : mutationScope(
        execFileSync('git', ['diff', '--name-only', '-z', diffBase, 'HEAD'], { encoding: 'utf8' })
          .split('\0')
          .filter((path) => path !== ''),
        existsSync,
      )

const targetClasses = result.scope === 'classes' ? targetClassesArgument(result.classes) : ''
const summary = [`Mutation testing: ${result.scope} (${result.reason})`, ...(result.classes ?? []).map((name) => `- ${name}`)].join('\n')
console.log(summary)
if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `scope=${result.scope}\ntarget-classes=${targetClasses}\n`)
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${summary}\n`)
