import assert from 'node:assert/strict'
import { test } from 'node:test'
import { architectureDocProblems } from './architecture-doc.mjs'

const table = [
  '| グループ | 内容 | バックエンドの機能 | フロントエンドの機能 |',
  '| --- | --- | --- | --- |',
  '| `integration` | 自動化と連携 | automation, intake | (画面はサービスの画面にある) |',
  '| `servicedesk` / `service-desk` | 依頼 | request, sla | request, queue |',
].join('\n')

test('accepts a table that lists every feature of every group', () => {
  assert.deepEqual(
    architectureDocProblems(
      table,
      { integration: ['automation', 'intake'], servicedesk: ['request', 'sla'] },
      { 'service-desk': ['request', 'queue'] },
    ),
    [],
  )
})

test('finds renamed, missing and unknown features and groups', () => {
  assert.deepEqual(
    architectureDocProblems(
      table,
      { integration: ['automation', 'intake'], servicedesk: ['request', 'slametric'], platform: ['identity'] },
      { 'service-desk': ['request'], integration: ['rules'] },
    ),
    [
      'docs/architecture.md: the group platform is missing from the table of groups',
      'docs/architecture.md: the frontend feature integration/rules is not listed',
      'docs/architecture.md: the backend feature servicedesk/sla does not exist',
      'docs/architecture.md: the backend feature servicedesk/slametric is not listed',
      'docs/architecture.md: the frontend feature servicedesk/queue does not exist',
    ],
  )
})

test('finds a row whose group has no backend package', () => {
  assert.deepEqual(architectureDocProblems(table, { integration: ['automation', 'intake'] }, {}), [
    'docs/architecture.md: the group servicedesk has no backend package',
  ])
})
