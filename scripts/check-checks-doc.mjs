import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { checkScripts } from './checks.mjs'
import { CHECKS_DATA, CHECKS_DOC, WRITE_COMMAND, checksDataProblems, renderChecksDoc } from './checks-doc.mjs'

const { checks } = JSON.parse(readFileSync(CHECKS_DATA, 'utf8'))
const problems = checksDataProblems(checks, checkScripts(readdirSync('scripts')), existsSync)
const expected = renderChecksDoc(checks)
const actual = existsSync(CHECKS_DOC) ? readFileSync(CHECKS_DOC, 'utf8') : ''
if (actual !== expected) {
  if (process.argv.includes('--write')) {
    writeFileSync(CHECKS_DOC, expected)
    console.log(`${CHECKS_DOC} を書き直した`)
  } else {
    problems.push(`${CHECKS_DOC} is not made from ${CHECKS_DATA}: run ${WRITE_COMMAND} (edit ${CHECKS_DATA}, not ${CHECKS_DOC})`)
  }
}
for (const problem of problems) console.error(problem)
process.exit(problems.length > 0 ? 1 : 0)
