import assert from 'node:assert/strict'
import { test } from 'node:test'
import { parseTest, requirementProblems, roadmapRequirementProblems } from './requirements.mjs'

const file = (requirements) => ({ 'spec/requirements/a.json': JSON.stringify({ requirements }) })
const existing = new Set(['ATest#works', 'frontend/e2e/a.spec.ts > a customer does it'])
const testExists = (test) =>
  existing.has(test.kind === 'java' ? `${test.className}#${test.method}` : `${test.path} > ${test.title}`)
const problemsOf = (requirements) => requirementProblems(file(requirements), testExists).problems

test('accepts requirements whose acceptance tests exist', () => {
  assert.deepEqual(problemsOf([{ id: 'R1-1-1', behavior: '動く', tests: ['ATest#works', 'frontend/e2e/a.spec.ts > a customer does it'] }]), [])
})

test('rejects a requirement whose test does not exist', () => {
  assert.deepEqual(problemsOf([{ id: 'R1-1-1', behavior: '動く', tests: ['ATest#missing'] }]), [
    'spec/requirements/a.json: R1-1-1: the test "ATest#missing" does not exist; write it (failing) before the code, or fix the reference',
  ])
})

test('rejects bad ids, repeated ids, long behaviors and requirements without tests', () => {
  const problems = problemsOf([
    { id: 'R1-1', behavior: '動く', tests: ['ATest#works'] },
    { id: 'R1-1-2', behavior: 'あ'.repeat(121), tests: ['ATest#works'] },
    { id: 'R1-1-2', behavior: '動く', tests: [] },
    { id: 'R1-1-3', behavior: '動く', tests: ['somewhere'] },
  ])
  assert.equal(problems.length, 5)
  assert.match(problems[0], /R1-1: name it R<phase>-<unit>-<number>/)
  assert.match(problems[1], /at most 120 characters/)
  assert.match(problems[2], /also used in/)
  assert.match(problems[3], /list the acceptance tests/)
  assert.match(problems[4], /"somewhere" is not/)
})

test('parses Java and file test references', () => {
  assert.deepEqual(parseTest('ATest#works'), { kind: 'java', className: 'ATest', method: 'works' })
  assert.deepEqual(parseTest('frontend/src/a.spec.ts > shows it'), { kind: 'file', path: 'frontend/src/a.spec.ts', title: 'shows it' })
})

test('requires new phase designs to list known requirements', () => {
  const roadmap = [
    '## フェーズ 58-1 の設計',
    '- データ: なし',
    '## フェーズ 59-1 の設計',
    '- データ: なし',
    '## フェーズ 59-2 の設計',
    '- 要件: R59-2-1、R59-2-9',
    '## 次の節',
    '- 要件: R1-1-1',
  ].join('\n')
  assert.deepEqual(roadmapRequirementProblems(roadmap, new Set(['R59-2-1'])), [
    'docs/roadmap.md: the design of phase 59-1 has no "- 要件: R59-1-1, ..." line; add the requirements to spec/requirements/<group>.json with their acceptance tests',
    'docs/roadmap.md: the design of phase 59-2 lists R59-2-9, which is not in spec/requirements/',
  ])
})
