import { execFileSync } from 'node:child_process'
import { manualProblems } from './manual.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8' })
const base = process.argv[2] ?? 'origin/main'
const head = git('rev-parse', 'HEAD').trim()
const baseCommit = git('rev-parse', base).trim()
const since = baseCommit === head ? `${head}^` : git('merge-base', base, 'HEAD').trim()

const changed = git('diff', '--name-only', '--no-renames', since, 'HEAD').split('\n').filter(Boolean)
const roadmapAt = (commit) => git('show', `${commit}:docs/roadmap.md`)

const problems = manualProblems(changed, roadmapAt(since), roadmapAt('HEAD'))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
