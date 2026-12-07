import assert from 'node:assert/strict'
import { test } from 'node:test'
import { MODEL_REVIEW, modelChanges, modelReviewProblems, modelShape, reviewEntries } from './model-review.mjs'

const domain = (name) => `backend/src/main/java/com/example/backend/platform/team/domain/${name}.java`
const migration = 'backend/src/main/resources/db/migration/V113__add_sites.sql'

const changesOf = (changes, sources) => modelChanges(changes, (side, file) => sources[side][file])

const entry = (names) => `
## 2026-12-06 拠点を足す

- 変えたもの: ${names}
- 重複した概念: 組織と重ならない
- 不要な実体: なし
- 複雑さ: 増えていない
- 用語: 用語集に「拠点」を足した
`

test('the shape of a record is its components and of an enum its constants', () => {
  const source = `package a;
public record Team(TeamId id, String name) {
    public static final int LIMIT = 3;
    public String label() { return "record Fake(" + name + ")"; }
}
enum Method { MANUAL("{"), ROUND_ROBIN { int x() { return 1; } }, FEWEST_OPEN; int y() { return 0; } }`
  assert.equal(modelShape(source), 'record Team(TeamId id, String name)\nenum Method\n  MANUAL, ROUND_ROBIN, FEWEST_OPEN')
})

test('the shape of a class includes its instance fields', () => {
  assert.equal(
    modelShape('final class Image {\n    private final byte[] content;\n    private static final int MAX = 1;\n}'),
    'class Image\n  private final byte[] content',
  )
})

test('a new migration and added or removed domain types change the model', () => {
  const changes = [['A', migration], ['A', domain('Site')], ['D', domain('Branch')]]
  assert.deepEqual(changesOf(changes, {}), ['V113', 'Site', 'Branch'])
})

test('a changed method body does not change the model, but a new component does', () => {
  const before = { [domain('Team')]: 'record Team(String name) { int a() { return 1; } }' }
  const sameShape = { [domain('Team')]: 'record Team(String name) { int a() { return 2; } }' }
  const newComponent = { [domain('Team')]: 'record Team(String name, int size) {}' }
  assert.deepEqual(changesOf([['M', domain('Team')]], { before, after: sameShape }), [])
  assert.deepEqual(changesOf([['M', domain('Team')]], { before, after: newComponent }), ['Team'])
})

test('a renamed domain type changes the model under both names', () => {
  const source = 'record Team(String name) {}'
  const changes = [['R100', domain('Team'), domain('Group')]]
  assert.deepEqual(changesOf(changes, { before: { [domain('Team')]: source }, after: { [domain('Group')]: source } }), ['Team', 'Group'])
})

test('tests, other layers and edited applied migrations do not change the model', () => {
  const changes = [
    ['A', 'backend/src/test/java/com/example/backend/platform/team/domain/TeamTest.java'],
    ['A', 'backend/src/main/java/com/example/backend/platform/team/application/Teams.java'],
    ['M', migration],
  ]
  assert.deepEqual(changesOf(changes, {}), [])
})

test('reads the entries of the review log by heading', () => {
  assert.deepEqual([...reviewEntries(`# 見直し\n${entry('V113')}`).keys()], ['2026-12-06 拠点を足す'])
})

test('asks for a new entry when the model changes', () => {
  const problems = modelReviewProblems(['V113'], entry('V112'), entry('V112'))
  assert.equal(problems.length, 1)
  assert.match(problems[0], new RegExp(`${MODEL_REVIEW} has no new entry`))
})

test('the new entry covers every review item and names every change', () => {
  assert.deepEqual(modelReviewProblems(['V113', 'Site'], '', entry('V113 と Site')), [])
  const missing = modelReviewProblems(['V113', 'Site'], '', entry('V113').replace('- 用語: 用語集に「拠点」を足した\n', '- 用語:\n'))
  assert.equal(missing.length, 2)
  assert.match(missing[0], /- 用語:/)
  assert.match(missing[1], /does not name Site/)
})

test('needs nothing when the model does not change', () => {
  assert.deepEqual(modelReviewProblems([], '', ''), [])
})

test('a change must keep every past entry, even when it changes no model', () => {
  const log = `${entry('V113').replace('拠点を足す', '拠点を移す')}${entry('V112')}`
  const lost = modelReviewProblems([], log, entry('V112'))
  assert.equal(lost.length, 1)
  assert.match(lost[0], /lost the entry "2026-12-06 拠点を移す"/)
  assert.deepEqual(modelReviewProblems([], log, log), [])
})
