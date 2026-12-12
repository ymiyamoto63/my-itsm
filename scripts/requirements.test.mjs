import assert from 'node:assert/strict'
import { test } from 'node:test'
import { collectRequirements, fileRequirements, javaRequirements, roadmapRequirementProblems } from './requirements.mjs'

const java = [
  'class ATest {',
  '    @Test',
  '    @Requirement(id = "R1-1-1", value = "お客様が依頼を出せる")',
  '    void works() {}',
  '',
  '    @Property(seed = "1", tries = 10)',
  '    @Requirement(id = "R1-1-1")',
  '    void holds(@ForAll int n) {}',
  '',
  '    @Requirement(id = "I1", value = "崩れない")',
  '    @Test',
  '    void keeps() {',
  '        helper();',
  '    }',
  '',
  '    @Requirement(id = "I2", value = "壊れない")',
  '    private void helper() {}',
  '}',
].join('\n')

test('reads the requirements that Java tests declare, and refuses them on methods that are not tests', () => {
  const { declarations, problems } = javaRequirements(java, 'backend/src/test/java/a/ATest.java')
  assert.deepEqual(
    declarations.map(({ id, behavior, test }) => [id, behavior, test]),
    [
      ['R1-1-1', 'お客様が依頼を出せる', 'ATest#works'],
      ['R1-1-1', null, 'ATest#holds'],
      ['I1', '崩れない', 'ATest#keeps'],
    ],
  )
  assert.deepEqual(problems, [
    'backend/src/test/java/a/ATest.java: helper has @Requirement but is not a test; put it on a @Test or @Property method',
  ])
})

test('refuses a @Requirement it cannot read', () => {
  const { problems } = javaRequirements('    @Test\n    @Requirement(value = "x", id = "R1-1-1")\n    void works() {}', 'ATest.java')
  assert.match(problems[0], /write each @Requirement as @Requirement\(id = "<id>", value = "<one sentence>"\)/)
})

const spec = [
  "import { expect, test } from './fixtures'",
  "import { requirement } from './requirement'",
  '',
  "test('a customer does it', requirement('R1-1-1'), async ({ page }) => {})",
  '',
  'test(',
  "  'an admin sets it',",
  '  requirement(',
  "    'R1-1-2',",
  "    '管理者が決める',",
  '  ),',
  '  async ({ page }) => {},',
  ')',
  "test('plain', async () => {})",
].join('\n')

test('refuses requirement tests that CI would not run', () => {
  const javaSource = '    @Test\n    @Requirement(id = "R1-1-1", value = "動く")\n    void works() {}'
  assert.deepEqual(javaRequirements(javaSource, 'backend/src/test/java/a/AChecks.java').problems, [
    'backend/src/test/java/a/AChecks.java: Maven runs only test classes named Test*, *Test, *Tests or *TestCase; rename AChecks so that its requirement tests run',
  ])
  for (const name of ['ATest', 'ATests', 'TestA', 'ATestCase']) {
    assert.deepEqual(javaRequirements(javaSource, `backend/src/test/java/a/${name}.java`).problems, [])
  }
  const script = "import { requirement } from './requirement.mjs'\ntest('holds', requirement('I1', '崩れない'), () => {})"
  assert.deepEqual(fileRequirements(script, 'scripts/a-model.test.mjs').problems, [])
  assert.deepEqual(fileRequirements(script, 'scripts/models/a-model.test.mjs').problems, [
    'scripts/models/a-model.test.mjs: CI runs only scripts/*.test.mjs; move the test up to scripts/ so that its requirement tests run',
  ])
})

test('reads the requirements that E2E and script tests declare', () => {
  const { declarations, problems } = fileRequirements(spec, 'frontend/e2e/a.spec.ts')
  assert.deepEqual(problems, [])
  assert.deepEqual(
    declarations.map(({ id, behavior, test }) => [id, behavior, test]),
    [
      ['R1-1-1', null, 'frontend/e2e/a.spec.ts > a customer does it'],
      ['R1-1-2', '管理者が決める', 'frontend/e2e/a.spec.ts > an admin sets it'],
    ],
  )
  assert.deepEqual(fileRequirements(spec.replace("import { requirement } from './requirement'", ''), 'a.spec.ts').declarations, [])
  assert.match(
    fileRequirements(`${spec}\nconst details = requirement('R1-1-3', 'x')`, 'frontend/e2e/a.spec.ts').problems[0],
    /write each requirement as test\('<title>', requirement/,
  )
})

const declared = (id, behavior, test) => ({ id, behavior, test, where: 'ATest.java' })

test('collects the tests of each requirement under the one sentence written for it', () => {
  const { problems, requirements } = collectRequirements([
    declared('R1-1-1', '動く', 'ATest#works'),
    declared('R1-1-1', null, 'frontend/e2e/a.spec.ts > a customer does it'),
    declared('I1', '崩れない', 'BPropertyTest#holds'),
  ])
  assert.deepEqual(problems, [])
  assert.deepEqual(requirements, [
    { id: 'R1-1-1', behavior: '動く', tests: ['ATest#works', 'frontend/e2e/a.spec.ts > a customer does it'] },
    { id: 'I1', behavior: '崩れない', tests: ['BPropertyTest#holds'] },
  ])
})

test('rejects bad ids, a sentence written twice or never, and long sentences', () => {
  const { problems } = collectRequirements([
    declared('R1-1', '動く', 'ATest#a'),
    declared('R1-1-2', '動く', 'ATest#b'),
    declared('R1-1-2', '動く', 'ATest#c'),
    declared('R1-1-3', null, 'ATest#d'),
    declared('I-1', '崩れない', 'ATest#e'),
    declared('R1-1-4', 'あ'.repeat(121), 'ATest#f'),
  ])
  assert.equal(problems.length, 5)
  assert.match(problems[0], /R1-1 \(ATest.java\): name a behavior R<phase>-<unit>-<number>/)
  assert.match(problems[1], /R1-1-2 .*exactly one of its tests \(found 2\)/)
  assert.match(problems[2], /R1-1-3 .*exactly one of its tests \(found 0\)/)
  assert.match(problems[3], /I-1 .*an invariant I<number>/)
  assert.match(problems[4], /R1-1-4 .*at most 120 characters/)
})

test('requires new phase designs to list requirements that tests declare', () => {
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
    'docs/roadmap.md: the design of phase 59-1 has no "- 要件: R59-1-1, ..." line; put the requirements on their acceptance tests and list the ids',
    'docs/roadmap.md: the design of phase 59-2 lists R59-2-9, which no test declares',
  ])
})
