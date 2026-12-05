import { execFileSync } from 'node:child_process'
import { MODEL_REVIEW, modelChanges, modelReviewProblems } from './model-review.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8' })
const base = process.argv[2] ?? 'origin/main'
const head = git('rev-parse', 'HEAD').trim()
const baseCommit = git('rev-parse', base).trim()
const since = baseCommit === head ? `${head}^` : git('merge-base', base, 'HEAD').trim()

const changes = git('diff', '--name-status', '-M', since, 'HEAD')
  .split('\n')
  .filter(Boolean)
  .map((line) => line.split('\t'))
const contentAt = (side, file) => git('show', `${side === 'before' ? since : 'HEAD'}:${file}`)
const logAt = (commit) => {
  try {
    return execFileSync('git', ['show', `${commit}:${MODEL_REVIEW}`], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] })
  } catch {
    return ''
  }
}

const problems = modelReviewProblems(modelChanges(changes, contentAt), logAt(since), logAt('HEAD'))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
