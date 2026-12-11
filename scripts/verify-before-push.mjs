import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { isGitPush } from './verify-steps.mjs'
import { passedRecord, verify } from './verify.mjs'

const input = JSON.parse(readFileSync(0, 'utf8'))
const command = input.tool_input?.command ?? ''
if (!isGitPush(command)) process.exit(0)

process.chdir(execFileSync('git', ['rev-parse', '--show-toplevel'], { encoding: 'utf8' }).trim())
const head = execFileSync('git', ['rev-parse', 'HEAD^{tree}'], { encoding: 'utf8' }).trim()
const record = passedRecord()
const passedOnHead = () => existsSync(record) && readFileSync(record, 'utf8').trim() === head
if (passedOnHead()) process.exit(0)

if (!verify({ output: 2 })) {
  console.error('The push is stopped because node scripts/verify.mjs failed on the commit to be pushed.')
  process.exit(2)
}
if (!passedOnHead()) {
  console.error('The push is stopped because the checks changed files (formatting). Commit the changes and push again.')
  process.exit(2)
}
