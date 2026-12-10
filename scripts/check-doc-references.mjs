import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync, statSync } from 'node:fs'
import { docReferenceProblems, isLivingDoc, vendoredSkills, wordsOf } from './doc-references.mjs'

const tracked = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => path !== '' && existsSync(path))
const vendored = vendoredSkills(readFileSync('.claude/skills/README.md', 'utf8'))
const docs = tracked.filter((path) => isLivingDoc(path, vendored)).map((path) => ({ path, text: readFileSync(path, 'utf8') }))
const code = tracked
  .filter((path) => !path.endsWith('.md') && !path.endsWith('package-lock.json') && statSync(path).size < 3_000_000)
  .map((path) => readFileSync(path, 'utf8'))
  .join('\n')

function isIgnored(path) {
  try {
    execFileSync('git', ['check-ignore', '-q', '--no-index', path])
    return true
  } catch {
    return false
  }
}

const problems = docReferenceProblems(docs, wordsOf(code), (path) => existsSync(path) || isIgnored(path))
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
