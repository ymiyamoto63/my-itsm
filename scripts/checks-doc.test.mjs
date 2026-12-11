import assert from 'node:assert/strict'
import { test } from 'node:test'
import { checksDataProblems, renderChecksDoc } from './checks-doc.mjs'

const check = { path: 'scripts/check-a.mjs', runs: '`scripts/check-a.mjs`', title: 'A の検査', about: 'A を確かめる。' }

test('renders one line per check', () => {
  assert.match(renderChecksDoc([check]), /\n- \*\*A の検査\*\* \(`scripts\/check-a.mjs`\): A を確かめる。\n$/)
})

test('finds checks missing from the data, entries without a file and empty fields', () => {
  assert.deepEqual(checksDataProblems([check], ['check-a.mjs'], () => true), [])
  assert.deepEqual(
    checksDataProblems([{ ...check, path: 'scripts/gone.mjs', about: '' }], ['check-a.mjs'], (path) => path !== 'scripts/gone.mjs'),
    [
      'scripts/check-a.mjs is not in scripts/checks.json: add its title, how it runs and what it checks',
      'scripts/checks.json lists scripts/gone.mjs, which does not exist: remove it',
      'scripts/checks.json: scripts/gone.mjs has no about',
    ],
  )
})
