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

test('keeps the state of a phase in line with its units', () => {
  const markdown = [
    '| フェーズ | 内容 | 状態 |',
    '| --- | --- | --- |',
    '| 7. 日々の運用 | 参加者 | 完了 |',
    '| 8. アカウント | 招待 | 進行中 |',
    '| 9. 連携 | トークン | 完了 |',
    '| 10. 添付 | ファイル | 進行中 |',
    '| 11. 当番 | 計画中 | 予定 |',
    '',
    roadmap(
      ['| 7-1 | 参加者 | 完了 |', '| 8-1 | 招待 | 完了 |', '| 9-1 | トークン | 完了 |', '| 9-2 | Webhook | 予定 |', '| 10-1 | 返信 | 完了 |', '| 10-2 | 送信 | 予定 |'],
      [
        '- [x] フェーズ 7-1 (2026-11-29)',
        '- [x] フェーズ 8-1 (2026-11-29)',
        '- [x] フェーズ 9-1 (2026-11-29)',
        '- [x] フェーズ 10-1 (2026-11-29)',
        '- [ ] フェーズ 7 の完了時の全体の点検',
        '- [ ] フェーズ 9 の完了時の全体の点検',
      ],
    ),
  ].join('\n')
  assert.deepEqual(roadmapProblems(markdown), [
    'フェーズ 8 の小フェーズはすべて完了なのに、表の状態が「進行中」のまま',
    'フェーズ 9 は完了なのに、完了していない小フェーズがある',
  ])
})

test('rejects a finished phase whose audit is done but which is still listed', () => {
  const markdown = [
    '| フェーズ | 内容 | 状態 |',
    '| --- | --- | --- |',
    '| 7. 日々の運用 | 参加者 | 完了 |',
    '| 8. アカウント | 招待 | 完了 |',
    '| 42. 管理者 | 顧客 | 見送り |',
    '',
    roadmap(['| 7-1 | 参加者 | 完了 |', '| 8-1 | 招待 | 完了 |'], ['- [x] フェーズ 7-1', '- [x] フェーズ 8-1', '- [ ] フェーズ 8 の完了時の全体の点検']),
  ].join('\n')
  assert.deepEqual(roadmapProblems(markdown), [
    'フェーズ 7 は完了なのに、「- [ ] フェーズ 7 の完了時の全体の点検」がない。点検を終えたなら、フェーズの行・内訳・設計の節・チェックの行を消す',
  ])
})

test('rejects finished work other than units left in the list', () => {
  assert.deepEqual(
    roadmapProblems(roadmap([], ['- [x] フェーズ 7 の完了時の全体の点検 (2026-11-29): 直した', '- [x] 総点検 (2026-12-10)', '- [ ] 性能の改善'])),
    [
      '終えた作業「フェーズ 7 の完了時の全体の点検 (2026-11-29): 直した」が残っている。記録は PR に書き、ロードマップからは消す',
      '終えた作業「総点検 (2026-12-10)」が残っている。記録は PR に書き、ロードマップからは消す',
    ],
  )
})
