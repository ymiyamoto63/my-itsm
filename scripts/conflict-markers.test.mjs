import assert from 'node:assert/strict'
import { test } from 'node:test'
import { conflictMarkers } from './conflict-markers.mjs'

test('finds the markers that a merge leaves around a conflict', () => {
  const source = ['a', '<'.repeat(7) + ' HEAD', 'b', '|'.repeat(7) + ' base', '='.repeat(7), 'c', '>'.repeat(7) + ' origin/main', 'd'].join('\n')
  assert.deepEqual(conflictMarkers('docs/a.md', source), [
    'docs/a.md:2: 衝突を解いたときの印が残っている',
    'docs/a.md:4: 衝突を解いたときの印が残っている',
    'docs/a.md:7: 衝突を解いたときの印が残っている',
  ])
})

test('accepts a Markdown heading underline and quoted arrows', () => {
  assert.deepEqual(conflictMarkers('docs/a.md', ['見出し', '='.repeat(7), '> 引用', '>>>>>>>>> 長い矢印'].join('\n')), [])
})
