import assert from 'node:assert/strict'
import { test } from 'node:test'
import { evidenceKind, renderReport } from './evidence.mjs'

test('names the kind of evidence a test gives', () => {
  assert.equal(evidenceKind('ATest#works'), 'example')
  assert.equal(evidenceKind('BPropertyTest#holds'), 'property')
  assert.equal(evidenceKind('CustomerLeakTest#nothingLeaks'), 'sweep')
  assert.equal(evidenceKind('AnonymousSweepTest#asksToSignIn'), 'sweep')
  assert.equal(evidenceKind('frontend/e2e/a.spec.ts > a customer does it'), 'e2e')
  assert.equal(evidenceKind('scripts/a-model.test.mjs > no state is stuck'), 'model')
  assert.equal(evidenceKind('scripts/a.test.mjs > parses'), 'example')
})

const requirements = [
  { id: 'I1', behavior: '崩れない', tests: ['BPropertyTest#holds', 'scripts/a-model.test.mjs > no state is stuck'] },
  { id: 'R1-1-10', behavior: '後で足した', tests: ['ATest#later'] },
  { id: 'R1-1-2', behavior: 'A | B\\C を選べる', tests: ['ATest#works', 'frontend/e2e/a.spec.ts > a customer does it'] },
]

test('reports each requirement with its evidence, the counts by strength and what it does not show', () => {
  const report = renderReport({ requirements, commit: 'abc123', ci: { conclusion: 'success', url: 'https://example.com/runs/1' } })
  assert.match(report, /- コミット: abc123/)
  assert.match(report, /CI passed が通った。要件のテストはすべて、このコミットで走って通った \(https:\/\/example.com\/runs\/1\)/)
  assert.match(report, /振る舞い 2 件、不変条件 1 件/)
  assert.match(report, /\| モデル検査 \| [^|]+ \| 1 \|/)
  assert.match(report, /\| 画面の例 \(E2E\) \| [^|]+ \| 1 \|/)
  assert.match(report, /\| API・単体の例 \| [^|]+ \| 1 \|/)
  assert.match(report, /\| R1-1-2 \| A \\\| B\\\\C を選べる \| API・単体の例: `ATest#works`<br>画面の例 \(E2E\): `frontend\/e2e\/a.spec.ts > a customer does it` \|\n\| R1-1-10 \|/)
  assert.match(report, /## 不変条件\n\n\| ID \| 要件 \| 証拠 \|\n\|---\|---\|---\|\n\| I1 \|/)
  assert.match(report, /## この報告が示さないこと/)
})

test('says when the commit did not pass CI', () => {
  assert.match(renderReport({ requirements, commit: 'abc123', ci: { conclusion: 'failure' } }), /CI passed が落ちた/)
  assert.match(renderReport({ requirements, commit: 'abc123', ci: { conclusion: 'unknown' } }), /CI の結果を取れなかった/)
})
