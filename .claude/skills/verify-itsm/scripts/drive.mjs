#!/usr/bin/env node
import { execFileSync } from 'node:child_process'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join } from 'node:path'
import { journeys } from './journeys.mjs'

const name = process.argv[2]
if (!(name in journeys)) {
  console.error(`usage: drive.mjs <journey>\njourneys: ${Object.keys(journeys).join(', ')}`)
  process.exit(2)
}
const root = execFileSync('git', ['rev-parse', '--show-toplevel'], { cwd: import.meta.dirname, encoding: 'utf8' }).trim()
const state = process.env.VERIFY_ITSM_STATE ?? '/tmp/verify-itsm'
const instance = Object.fromEntries(
  readFileSync(join(state, 'instance.env'), 'utf8')
    .trim()
    .split('\n')
    .map((line) => line.split('=')),
)
const { chromium, expect } = createRequire(join(root, 'frontend', 'package.json'))('@playwright/test')

const stamp = new Date().toISOString().replace(/[:.]/g, '-')
const evidence = join(root, '.verify-evidence', `${name}-${stamp}`)
mkdirSync(evidence, { recursive: true })
const log = []
const note = (line) => {
  log.push(line)
  console.log(line)
}

const browser = await chromium.launch(
  process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE ? { executablePath: process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE } : {},
)
const context = await browser.newContext({ baseURL: instance.BASE_URL, viewport: { width: 1280, height: 900 }, locale: 'ja-JP' })
const page = await context.newPage()
const problems = []
page.on('console', (message) => {
  if (message.type() === 'error' || message.type() === 'warning') problems.push(`console ${message.type()}: ${message.text()}`)
})
page.on('pageerror', (error) => problems.push(`page error: ${error.message}`))
page.on('response', (response) => {
  if (response.status() >= 400) problems.push(`HTTP ${response.status()}: ${response.request().method()} ${response.url()}`)
})

let shots = 0
const step = async (title) => {
  shots += 1
  const file = `${String(shots).padStart(2, '0')}-${title.replace(/[^\p{L}\p{N}]+/gu, '-')}.png`
  await page.screenshot({ path: join(evidence, file), fullPage: true })
  note(`step ${shots}: ${title} (${file})`)
}
const save = (file, data) => {
  writeFileSync(join(evidence, file), JSON.stringify(data, null, 2))
  note(`saved ${file}`)
}
const signIn = async (account, path = '') => {
  await page.goto(path)
  await page.getByLabel('メールアドレス').fill(`${account}@example.com`)
  await page.getByLabel('パスワード').fill('password')
  await page.getByRole('button', { name: 'ログイン' }).click()
  await expect(page.getByRole('button', { name: 'ユーザーメニュー' })).toBeVisible()
}
const signOut = async () => {
  await page.getByRole('button', { name: 'ユーザーメニュー' }).click()
  await page.getByRole('menuitem', { name: 'ログアウト' }).click()
  await expect(page.getByRole('button', { name: 'ログイン' })).toBeVisible()
}

let failed = null
try {
  note(`journey ${name} at ${instance.BASE_URL} (commit ${instance.COMMIT})`)
  await journeys[name]({ page, expect, step, save, signIn, signOut, note })
} catch (error) {
  failed = error
  await page.screenshot({ path: join(evidence, 'failure.png'), fullPage: true }).catch(() => {})
  note(`FAILED: ${error.message}`)
}
for (const problem of problems) note(`browser problem: ${problem}`)
await browser.close()
const passed = failed === null && problems.length === 0
note(passed ? 'PASSED' : 'NOT PROVEN')
writeFileSync(join(evidence, 'log.txt'), `${log.join('\n')}\n`)
console.log(`evidence: ${evidence}`)
process.exit(passed ? 0 : 1)
