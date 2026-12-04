import assert from 'node:assert/strict'
import { test } from 'node:test'
import { MANUAL, completedSubphases, manualProblems, onlyImportsDiffer } from './manual.mjs'

const roadmap = (state) => `| 単位 | 内容 | 状態 |
| --- | --- | --- |
| 20-2 | 複数選択の項目 | 完了 |
| 20-3 | ユーザーの項目 | ${state} |
`

test('reads the completed subphases from the roadmap tables', () => {
  assert.deepEqual(completedSubphases(roadmap('予定')), ['20-2'])
  assert.deepEqual(completedSubphases(roadmap('完了 (PR #9)')), ['20-2', '20-3'])
})

test('asks for the manual when a subphase is completed', () => {
  const problems = manualProblems(['docs/roadmap.md'], roadmap('予定'), roadmap('完了'))
  assert.equal(problems.length, 1)
  assert.match(problems[0], /completes 20-3/)
})

test('asks for the manual when the pages or the menu change', () => {
  const files = [
    'frontend/src/features/configuration/asset/routes.ts',
    'frontend/src/app/router.ts',
    'frontend/src/app/navigation.ts',
  ]
  assert.equal(manualProblems(files, roadmap('完了'), roadmap('完了')).length, 3)
})

test('accepts the change when the manual is updated with it', () => {
  const files = ['frontend/src/app/navigation.ts', MANUAL]
  assert.deepEqual(manualProblems(files, roadmap('予定'), roadmap('完了')), [])
})

test('leaves other changes alone', () => {
  const files = ['frontend/src/features/configuration/asset/AssetsPage.vue', 'backend/pom.xml']
  assert.deepEqual(manualProblems(files, roadmap('完了'), roadmap('完了')), [])
})

test('treats a change of the import paths alone as no change of the pages', () => {
  const routes = (from) => `import { staffRoles } from '${from}'\nimport {\n  AssetsPage,\n  type Asset,\n} from './AssetsPage.vue'\n\nexport const routes = [{ path: '/assets' }]\n`
  assert.equal(onlyImportsDiffer(routes('@/features/auth'), routes('@/features/platform/auth')), true)
  assert.equal(onlyImportsDiffer(routes('@/features/auth'), routes('@/features/auth').replace('/assets', '/items')), false)
})
