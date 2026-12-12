import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { sectionReferenceProblems } from './section-references.mjs'

const docs = execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard', '*.md'], { encoding: 'utf8' })
  .split('\0')
  .filter((path) => path !== '' && !path.includes('node_modules/') && existsSync(path))
  .map((path) => ({ path, text: readFileSync(path, 'utf8') }))
const problems = sectionReferenceProblems(docs)
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
