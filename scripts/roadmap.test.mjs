import assert from 'node:assert/strict'
import { test } from 'node:test'
import { roadmapProblems } from './roadmap.mjs'

const roadmap = (rows, items) =>
  ['| 単位 | 内容 | 状態 |', '| --- | --- | --- |', ...rows, '', '## 進行中・予定の作業', '', ...items].join('\n')

test('accepts finished units that are checked off and open units that are not', () => {
  assert.deepEqual(
    roadmapProblems(
      roadmap(
        ['| 7-1 | 参加者 | 完了 |', '| 2-1 | 自動化 | 完了 (PR #15) |', '| 7-2 | 関連付け | 未着手 |'],
        ['- [x] フェーズ 7-1 (2026-11-29)', '- [x] フェーズ 2-1 (2026-11-28)', '- [ ] フェーズ 7-2', '- [ ] フェーズ 7 の完了時の全体の点検'],
      ),
    ),
    [],
  )
})

test('rejects a finished unit left unchecked or missing from the list', () => {
  assert.deepEqual(
    roadmapProblems(
      roadmap(['| 7-2 | 関連付け | 完了 |', '| 7-3 | 一括 | 完了 |'], ['- [x] フェーズ 7-2 (2026-11-29)', '- [ ] フェーズ 7-2']),
    ),
    [
      'フェーズ 7-2 は完了なのに、未チェックの「- [ ] フェーズ 7-2」が残っている',
      'フェーズ 7-3 は完了なのに、「- [x] フェーズ 7-3」がない',
    ],
  )
})

test('rejects a checked unit whose row is not finished', () => {
  assert.deepEqual(roadmapProblems(roadmap(['| 7-4 | 通知 | 進行中 |'], ['- [x] フェーズ 7-4 (2026-11-29)'])), [
    'フェーズ 7-4 はチェック済みなのに、表の状態が「進行中」のまま',
  ])
})
