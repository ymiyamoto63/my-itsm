import { execFileSync } from 'node:child_process'
import { isUsageFile, manualProblems, onlyImportsDiffer } from './manual.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8' })
const base = process.argv[2] ?? 'origin/main'
const head = git('rev-parse', 'HEAD').trim()
const baseCommit = git('rev-parse', base).trim()
const since = baseCommit === head ? `${head}^` : git('merge-base', base, 'HEAD').trim()

const contentAt = (commit, file) => git('show', `${commit}:${file}`)
const changes = git('diff', '--name-status', '-M', since, 'HEAD')
  .split('\n')
  .filter(Boolean)
  .map((line) => line.split('\t'))
const movedOrReimported = ([status, before, after = before]) =>
  isUsageFile(after) && /^[MR]/.test(status) && onlyImportsDiffer(contentAt(since, before), contentAt('HEAD', after))
const changed = changes.filter((change) => !movedOrReimported(change)).flatMap(([, ...files]) => files)
const roadmapAt = (commit) => git('show', `${commit}:docs/roadmap.md`)

const problems = manualProblems(changed, roadmapAt(since), roadmapAt('HEAD'))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
