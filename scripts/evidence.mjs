import { isInvariant } from './requirements.mjs'

export const EVIDENCE_KINDS = [
  { kind: 'model', label: 'モデル検査', shows: '抜き出したモデルのすべての状態とすべての順序で成り立つ' },
  { kind: 'property', label: 'プロパティテスト', shows: '乱数で作った多数の入力で、実装が独立に書いたモデルと一致する' },
  { kind: 'sweep', label: '全 API の掃討', shows: 'すべての API の口で成り立つ' },
  { kind: 'e2e', label: '画面の例 (E2E)', shows: '動いている画面で、例の場合に成り立つ' },
  { kind: 'example', label: 'API・単体の例', shows: '例の場合に成り立つ' },
]

const CI_OUTCOMES = {
  success: 'CI passed が通った。要件のテストはすべて、このコミットで走って通った',
  failure: 'CI passed が落ちた。このコミットでは要件が成り立つことを示せない',
  pending: 'CI がまだ終わっていない',
  unknown: 'CI の結果を取れなかった',
}

export function evidenceKind(reference) {
  const [path] = reference.split(' > ')
  if (path.startsWith('scripts/')) return /-model\.test\.mjs$/.test(path) ? 'model' : 'example'
  if (path.startsWith('frontend/')) return 'e2e'
  const className = reference.split('#')[0]
  if (className.endsWith('PropertyTest')) return 'property'
  if (/(?:Leak|Sweep)Test$/.test(className)) return 'sweep'
  return 'example'
}

const strongestKind = (tests) => EVIDENCE_KINDS.find(({ kind }) => tests.some((test) => evidenceKind(test) === kind)).kind
const cell = (text) => text.replace(/[\\|]/g, (character) => `\\${character}`)
const labelOf = (kind) => EVIDENCE_KINDS.find((entry) => entry.kind === kind).label

export function renderReport({ requirements, commit, ci }) {
  const sorted = requirements.toSorted((a, b) => a.id.localeCompare(b.id, 'en', { numeric: true }))
  const behaviors = sorted.filter(({ id }) => !isInvariant(id))
  const invariants = sorted.filter(({ id }) => isInvariant(id))
  const lines = [
    '# 要件と証拠',
    '',
    `- コミット: ${commit}`,
    `- CI: ${CI_OUTCOMES[ci.conclusion]}${ci.url ? ` (${ci.url})` : ''}`,
    `- 要件: 振る舞い ${String(behaviors.length)} 件、不変条件 ${String(invariants.length)} 件`,
    '',
    '## 証拠の強さ',
    '',
    '要件ごとに、いちばん強い証拠の種類で数える。',
    '',
    '| 証拠の種類 | 示すこと | 要件の数 |',
    '|---|---|---|',
    ...EVIDENCE_KINDS.map(
      ({ kind, label, shows }) =>
        `| ${label} | ${shows} | ${String(requirements.filter(({ tests }) => strongestKind(tests) === kind).length)} |`,
    ),
    '',
  ]
  for (const [title, list] of [
    ['振る舞い', behaviors],
    ['不変条件', invariants],
  ]) {
    lines.push(`## ${title}`, '', '| ID | 要件 | 証拠 |', '|---|---|---|')
    for (const requirement of list) {
      const evidence = requirement.tests.map((test) => `${labelOf(evidenceKind(test))}: \`${cell(test)}\``).join('<br>')
      lines.push(`| ${requirement.id} | ${cell(requirement.behavior)} | ${evidence} |`)
    }
    lines.push('')
  }
  lines.push(
    '## この報告が示さないこと',
    '',
    '- 例のテストは、その例で成り立つことだけを示す。ほかの入力で成り立つことは示さない',
    '- プロパティテストとモデル検査は、テストの中に書いたモデルとの一致を示す。モデルが要件を正しく写しているかは、人が読んで確かめる',
    '- 要件を付けていないテストと機能は、この報告の外にある',
    '',
  )
  return lines.join('\n')
}
