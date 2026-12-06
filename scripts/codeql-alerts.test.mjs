import assert from 'node:assert/strict'
import { test } from 'node:test'
import { alertsOf } from './codeql-alerts.mjs'

const alert = (category, location, rule = 'java/sql-injection') => ({
  rule: { id: rule },
  html_url: 'https://github.com/o/r/security/code-scanning/1',
  most_recent_instance: { category, location, message: { text: 'Query built from user input.' } },
})

test('lists the open alerts of the analysed language with their file, line and rule', () => {
  assert.deepEqual(alertsOf([alert('/language:java-kotlin', { path: 'backend/src/A.java', start_line: 12 })], '/language:java-kotlin'), [
    'backend/src/A.java:12 java/sql-injection: Query built from user input. https://github.com/o/r/security/code-scanning/1',
  ])
  assert.deepEqual(alertsOf([alert('/language:actions', undefined, 'actions/untrusted-checkout')], '/language:actions'), [
    '(場所なし) actions/untrusted-checkout: Query built from user input. https://github.com/o/r/security/code-scanning/1',
  ])
})

test('leaves out the alerts of the other languages', () => {
  assert.deepEqual(alertsOf([alert('/language:java-kotlin', { path: 'A.java', start_line: 1 })], '/language:actions'), [])
  assert.deepEqual(alertsOf([], '/language:actions'), [])
})
