import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { e2eChangeProblems, isScreenFile } from './e2e-changes.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8' })
const base = process.argv[2] ?? 'origin/main'
const head = git('rev-parse', 'HEAD').trim()
const since = git('rev-parse', base).trim() === head ? `${head}^` : git('merge-base', base, 'HEAD').trim()

const tracked = git('diff', '--name-status', '--no-renames', since)
  .split('\n')
  .filter(Boolean)
  .map((line) => {
    const [status, path] = line.split('\t')
    return { status: status.charAt(0), path }
  })
const untracked = git('ls-files', '--others', '--exclude-standard')
  .split('\n')
  .filter(Boolean)
  .map((path) => ({ status: 'A', path }))

const contents = (change) => {
  if (!isScreenFile(change.path) || change.status !== 'M') return change
  return { ...change, before: git('show', `${since}:${change.path}`), after: existsSync(change.path) ? readFileSync(change.path, 'utf8') : null }
}

const problems = e2eChangeProblems([...tracked, ...untracked].map(contents))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
