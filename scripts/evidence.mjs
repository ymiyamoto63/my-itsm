import { isInvariant } from './requirements.mjs'

export const EVIDENCE_KINDS = [
  { kind: 'model', label: 'モデル検査', shows: '抜き出したモデルのすべての状態とすべての順序で成り立つ' },
  { kind: 'property', label: 'プロパティテスト', shows: '乱数で作った多数の入力で、実装が独立に書いたモデルと一致する' },
  { kind: 'sweep', label: '全 API の掃討', shows: 'すべての API の口で成り立つ' },
  { kind: 'e2e', label: '画面の例 (E2E)', shows: '動いている画面で、例の場合に成り立つ' },
  { kind: 'example', label: 'API・単体の例', shows: '例の場合に成り立つ' },
]

const STATUS_LABELS = { passed: '通った', failed: '落ちた', skipped: '飛ばされた', missing: '走らなかった' }

export function evidenceKind(reference) {
  const [path] = reference.split(' > ')
  if (path.startsWith('scripts/')) return /-model\.test\.mjs$/.test(path) ? 'model' : 'example'
  if (path.startsWith('frontend/')) return 'e2e'
  const className = reference.split('#')[0]
  if (className.endsWith('PropertyTest')) return 'property'
  if (/(?:Leak|Sweep)Test$/.test(className)) return 'sweep'
  return 'example'
}

const plainName = (name) => name.replace(/[([{].*$/s, '').trim()
const simpleClassName = (className) => className.split('.').pop().split('$')[0]
const attribute = (tag, name) => new RegExp(`\\b${name}="([^"]*)"`).exec(tag)?.[1]
const unescapeXml = (text) =>
  text.replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&amp;/g, '&')

function worse(a, b) {
  const order = ['failed', 'skipped', 'passed']
  return order.indexOf(a) <= order.indexOf(b) ? a : b
}

function record(results, key, status) {
  results.set(key, results.has(key) ? worse(results.get(key), status) : status)
}

export function readSurefire(xml, results) {
  for (const match of xml.matchAll(/<testcase\b([^>]*?)(\/>|>([\s\S]*?)<\/testcase>)/g)) {
    const className = attribute(match[1], 'classname')
    const name = attribute(match[1], 'name')
    if (className === undefined || name === undefined) continue
    const body = match[3] ?? ''
    const status = /<(?:failure|error)\b/.test(body) ? 'failed' : /<skipped\b/.test(body) ? 'skipped' : 'passed'
    record(results, `${simpleClassName(className)}#${plainName(unescapeXml(name))}`, status)
  }
}

export function readPlaywright(report, results) {
  const visit = (suite) => {
    for (const spec of suite.specs ?? []) {
      for (const test of spec.tests) {
        const status = test.status === 'expected' ? 'passed' : test.status === 'skipped' ? 'skipped' : 'failed'
        record(results, `frontend/e2e/${spec.file} > ${spec.title}`, status)
      }
    }
    for (const child of suite.suites ?? []) visit(child)
  }
  for (const suite of report.suites ?? []) visit(suite)
}

export function readTestEvents(lines, results) {
  for (const line of lines.split('\n')) {
    if (line.trim() === '') continue
    const event = JSON.parse(line)
    record(results, `${event.file} > ${event.name}`, event.status)
  }
}

export function evidenceOf(declared, results) {
  const problems = []
  const requirements = declared.map((requirement) => {
    const tests = requirement.tests.map((reference) => ({
      reference,
      kind: evidenceKind(reference),
      status: results.get(reference) ?? 'missing',
    }))
    for (const test of tests.filter(({ status }) => status !== 'passed')) {
      problems.push(
        `${requirement.id}: the test "${test.reference}" ${STATUS_LABELS[test.status]} (${test.status}) in this CI run; every test of a requirement must run and pass`,
      )
    }
    const strongest = EVIDENCE_KINDS.find(({ kind }) => tests.some((test) => test.kind === kind)).kind
    return { ...requirement, tests, strongest }
  })
  return { problems, requirements }
}

const cell = (text) => text.replace(/[\\|]/g, (character) => `\\${character}`)
const labelOf = (kind) => EVIDENCE_KINDS.find((entry) => entry.kind === kind).label

export function renderEvidence({ requirements, commit, run }) {
  const sorted = requirements.toSorted((a, b) => a.id.localeCompare(b.id, 'en', { numeric: true }))
  const behaviors = sorted.filter(({ id }) => !isInvariant(id))
  const invariants = sorted.filter(({ id }) => isInvariant(id))
  const allPassed = requirements.every(({ tests }) => tests.every(({ status }) => status === 'passed'))
  const lines = [
    '# 要件と証拠',
    '',
    `- 確かめたコミット: ${commit}`,
    `- CI の実行: ${run}`,
    `- 要件: 振る舞い ${String(behaviors.length)} 件、不変条件 ${String(invariants.length)} 件`,
    `- 結果: ${allPassed ? 'すべての要件のテストが、このコミットで走って通った' : '走らなかったか落ちたテストがある'}`,
    '',
    '## 証拠の強さ',
    '',
    '要件ごとに、いちばん強い証拠の種類で数える。',
    '',
    '| 証拠の種類 | 示すこと | 要件の数 |',
    '|---|---|---|',
    ...EVIDENCE_KINDS.map(
      ({ kind, label, shows }) => `| ${label} | ${shows} | ${String(requirements.filter((r) => r.strongest === kind).length)} |`,
    ),
    '',
  ]
  for (const [title, list] of [
    ['振る舞い', behaviors],
    ['不変条件', invariants],
  ]) {
    lines.push(`## ${title}`, '', '| ID | 要件 | 証拠 |', '|---|---|---|')
    for (const requirement of list) {
      const evidence = requirement.tests
        .map((test) => `${labelOf(test.kind)}: \`${cell(test.reference)}\` (${STATUS_LABELS[test.status]})`)
        .join('<br>')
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
    '- テストが要件の違反で落ちることは、テストを先に書いて落ちたことと、ミューテーションテストで確かめている。この報告はそれを含まない',
    '',
  )
  return lines.join('\n')
}
