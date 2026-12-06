import assert from 'node:assert/strict'
import { test } from 'node:test'
import { alertsOf } from './codeql-alerts.mjs'

test('lists every alert with its file, line and rule', () => {
  const sarif = {
    runs: [
      {
        results: [
          {
            ruleId: 'java/sql-injection',
            message: { text: 'Query built from user input.' },
            locations: [{ physicalLocation: { artifactLocation: { uri: 'backend/src/A.java' }, region: { startLine: 12 } } }],
          },
          { ruleId: 'js/xss', message: { text: 'Cross-site scripting.' } },
        ],
      },
      {},
    ],
  }
  assert.deepEqual(alertsOf(sarif), ['backend/src/A.java:12 java/sql-injection: Query built from user input.', '(場所なし) js/xss: Cross-site scripting.'])
})

test('finds nothing in a run without results', () => {
  assert.deepEqual(alertsOf({ runs: [{ results: [] }, {}] }), [])
})
