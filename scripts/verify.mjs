import { execFileSync, spawnSync } from 'node:child_process'
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { pathToFileURL } from 'node:url'
import { rewrittenProblem, verifySteps } from './verify-steps.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] })
const lines = (text) => text.split('\n').filter((line) => line !== '')

export function workingTree() {
  const directory = mkdtempSync(join(tmpdir(), 'verify-index-'))
  try {
    const env = { ...process.env, GIT_INDEX_FILE: join(directory, 'index') }
    execFileSync('git', ['add', '-A'], { env, stdio: 'ignore' })
    return execFileSync('git', ['write-tree'], { env, encoding: 'utf8' }).trim()
  } finally {
    rmSync(directory, { recursive: true, force: true })
  }
}

export const passedRecord = () => git('rev-parse', '--git-path', 'verify-passed').trim()

export const quickPassedRecord = () => git('rev-parse', '--git-path', 'verify-quick-passed').trim()

function changedPaths() {
  try {
    const base = git('merge-base', 'origin/main', 'HEAD').trim()
    return [...new Set([...lines(git('diff', '--name-only', base)), ...lines(git('ls-files', '--others', '--exclude-standard'))])]
  } catch {
    return null
  }
}

export function verify({ output = 1, quick = false } = {}) {
  process.chdir(git('rev-parse', '--show-toplevel').trim())
  const say = (text) => (output === 2 ? console.error(text) : console.log(text))
  const tree = workingTree()
  const steps = verifySteps({
    changedPaths: changedPaths(),
    frontendInstalled: existsSync('frontend/node_modules'),
    frontendBuilt: existsSync('frontend/dist/index.html'),
    quick,
  })
  const failed = []
  for (const step of steps) {
    say(`== ${step.name}`)
    const result = spawnSync('bash', ['-c', step.command], { cwd: step.cwd, stdio: ['ignore', output, 2] })
    if (result.status !== 0) failed.push(step.name)
  }
  if (failed.length > 0) {
    console.error(`failed: ${failed.join(', ')}. Fix the causes above and run node scripts/verify.mjs again`)
    return false
  }
  const rewritten = rewrittenProblem(tree, workingTree())
  if (rewritten !== null) {
    console.error(rewritten)
    return false
  }
  writeFileSync(quick ? quickPassedRecord() : passedRecord(), `${tree}\n`)
  say('all checks passed')
  return true
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) process.exit(verify({ quick: process.argv.includes('--quick') }) ? 0 : 1)
