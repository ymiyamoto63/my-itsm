import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { basename } from 'node:path'
import { commentsOf, isAllowed } from './comments.mjs'

const VENDORED_DIRECTORIES = ['.claude']
const VENDORED_NAMES = new Set(['mvnw', 'mvnw.cmd', 'package-lock.json'])
const APPLIED_MIGRATIONS_THAT_CANNOT_CHANGE = new Set(['backend/src/main/resources/db/migration/V1__init.sql'])

const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => path !== '' && existsSync(path))
const problems = []
const unknown = []
for (const path of files) {
  const vendored = VENDORED_DIRECTORIES.some((dir) => path.startsWith(`${dir}/`)) || VENDORED_NAMES.has(basename(path))
  if (vendored || APPLIED_MIGRATIONS_THAT_CANNOT_CHANGE.has(path)) continue
  const source = readFileSync(path, 'utf8')
  const comments = commentsOf(path, source)
  if (comments === null) {
    unknown.push(path)
    continue
  }
  for (const comment of comments) {
    if (!isAllowed(path, comment, source)) problems.push(`${path}:${comment.line}: ${comment.text.trim().split('\n')[0]}`)
  }
}

for (const path of unknown) console.error(`${path}: no comment syntax is known for this file type; add it to scripts/check-no-comments.mjs`)
for (const problem of problems) console.error(problem)
if (problems.length > 0) {
  console.error(
    `\n${problems.length} comment(s) found. Express the intent with names, types and tests instead. ` +
      'A one-line comment may start with "external:" for an outside fact the code cannot show (such as a library bug), ' +
      'or with "why:" for a reason the code cannot show (such as why the locks are taken in this order).',
  )
}
process.exit(problems.length > 0 || unknown.length > 0 ? 1 : 0)
