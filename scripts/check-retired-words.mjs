import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { retiredWordProblems } from './retired-words.mjs'

const TEXT = /\.(java|ts|mts|js|mjs|vue|sql|json|css|html|yml|yaml|properties|md|xml|sh|txt|conf)$|(^|\/)(Dockerfile|\.env\.example)$/
const files = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => TEXT.test(path) && !path.endsWith('package-lock.json') && existsSync(path))
  .map((path) => ({ path, text: readFileSync(path, 'utf8') }))
const problems = retiredWordProblems(files)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
