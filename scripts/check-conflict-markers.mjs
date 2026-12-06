import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { conflictMarkers } from './conflict-markers.mjs'

const TEXT = /\.(java|ts|mts|js|mjs|vue|sql|json|css|html|yml|yaml|properties|md)$/
const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => TEXT.test(path) && !path.startsWith('.claude/') && existsSync(path))
const problems = files.flatMap((path) => conflictMarkers(path, readFileSync(path, 'utf8')))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
