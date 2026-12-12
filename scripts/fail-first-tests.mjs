import { execFileSync } from 'node:child_process'
import { appendFileSync, existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { readSurefire } from './evidence.mjs'
import { failFirstOutcome, newRequirementTests, surefireSelector } from './fail-first.mjs'
import { readDeclarations } from './requirement-sources.mjs'
import { javaTestMethods } from './requirements.mjs'

const SELECTED = 'fail-first-tests.json'
const [command, argument, compiled] = process.argv.slice(2)
const git = (...args) => execFileSync('git', args, { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 })
const summarize = (text) => {
  console.log(text)
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `${text}\n`)
}

if (command === 'select' && argument !== undefined) {
  const baseTests = new Set(
    git('ls-tree', '-r', '--name-only', argument, '--', 'backend/src/test/java')
      .split('\n')
      .filter((path) => path.endsWith('.java'))
      .flatMap((path) => javaTestMethods(git('show', `${argument}:${path}`), path)),
  )
  const tests = newRequirementTests(readDeclarations(), baseTests)
  writeFileSync(SELECTED, JSON.stringify(tests))
  const files = [...new Set(tests.map(({ where }) => where))]
  if (process.env.GITHUB_OUTPUT) {
    appendFileSync(process.env.GITHUB_OUTPUT, `tests=${surefireSelector(tests)}\nfiles=${files.join(' ')}\n`)
  }
  summarize(
    tests.length === 0
      ? '要件を付けた新しいバックエンドのテストは無い'
      : `変更前のコードで落ちることを確かめる、要件を付けた新しいテスト:\n${tests.map(({ id, test }) => `- ${id} ${test}`).join('\n')}`,
  )
} else if (command === 'verify' && argument !== undefined && ['true', 'false'].includes(compiled)) {
  const results = new Map()
  if (existsSync(argument)) {
    for (const name of readdirSync(argument).filter((file) => /^TEST-.+\.xml$/.test(file))) {
      readSurefire(readFileSync(join(argument, name), 'utf8'), results)
    }
  }
  const { problems, lines } = failFirstOutcome(JSON.parse(readFileSync(SELECTED, 'utf8')), {
    compiled: compiled === 'true',
    results,
  })
  summarize(['変更前のコードでの結果:', ...lines.map((line) => `- ${line}`)].join('\n'))
  for (const problem of problems) console.error(problem)
  process.exit(problems.length > 0 ? 1 : 0)
} else {
  console.error('usage: node scripts/fail-first-tests.mjs select <base commit> | verify <surefire reports directory> <true|false: the tests compiled>')
  process.exit(2)
}
