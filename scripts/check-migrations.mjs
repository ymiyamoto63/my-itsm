import { execFileSync } from 'node:child_process'
import { MIGRATION_DIRECTORY, migrationProblems } from './migrations.mjs'

const git = (...args) => execFileSync('git', args, { encoding: 'utf8' })
const base = process.argv[2] ?? 'origin/main'
const head = git('rev-parse', 'HEAD').trim()
const baseCommit = git('rev-parse', base).trim()
const since = baseCommit === head ? `${head}^` : git('merge-base', base, 'HEAD').trim()

const applied = git('ls-tree', '-r', '--name-only', since, '--', MIGRATION_DIRECTORY).split('\n').filter(Boolean)
const changes = git('diff', '--name-status', '--no-renames', since, '--', MIGRATION_DIRECTORY)
  .split('\n')
  .filter(Boolean)
  .map((line) => {
    const [status, path] = line.split('\t')
    return { status: status.charAt(0), path }
  })

const problems = migrationProblems(applied, changes)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
