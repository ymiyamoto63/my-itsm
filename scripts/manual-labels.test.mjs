import assert from 'node:assert/strict'
import { test } from 'node:test'
import { unknownLabels } from './manual-labels.mjs'

test('accepts labels that a screen shows', () => {
  assert.deepEqual(unknownLabels("'「保存」を押します。'", ["save: '保存'"]), [])
})

test('reports labels that no screen shows', () => {
  assert.deepEqual(unknownLabels("'「扱うサポート窓口」で選びます。'", ["supportDesk: '受け付けるサポート窓口'"]), [
    '扱うサポート窓口',
  ])
})

test('matches a parenthesized placeholder with an interpolation', () => {
  const screens = ["wholeCompany: '{name} (企業全体)'"]
  assert.deepEqual(unknownLabels("'「(会社名) (企業全体)」と出ます。'", screens), [])
  assert.deepEqual(unknownLabels("'「(会社名) 全体」と出ます。'", screens), ['(会社名) 全体'])
})

test('accepts labels the manual page itself shows outside quotes', () => {
  assert.deepEqual(unknownLabels("intro: '「この画面を開く」から移れます。', open: 'この画面を開く'", []), [])
  assert.deepEqual(unknownLabels("intro: '「この画面を開く」から移れます。'", []), ['この画面を開く'])
})
