import assert from 'node:assert/strict'
import { test } from 'node:test'
import { workflowProblems } from './ci-workflow.mjs'

const workflow = (jobs) => ['name: CI', '', 'on:', '  pull_request:', '', 'jobs:', ...jobs].join('\n')
const job = (name, ...lines) => [`  ${name}:`, '    runs-on: ubuntu-latest', ...lines]
const gate = (...needs) => job('ci-passed', `    needs: [${needs.join(', ')}]`)
const problemsOf = (jobs, checkScripts = [], documents = {}) => workflowProblems({ workflow: workflow(jobs), checkScripts, documents })

test('accepts a workflow whose gate waits for every job', () => {
  assert.deepEqual(problemsOf([...job('backend', '        cache: maven'), ...job('mutation', '    needs: [scope, backend]', '        cache: maven'), ...job('scope'), ...gate('backend', 'mutation', 'scope')]), [])
})

test('rejects a job that the gate does not wait for, so that its failure would not block the merge', () => {
  assert.deepEqual(problemsOf([...job('backend'), ...job('e2e'), ...gate('backend')]), ['ci-passed の needs にジョブ e2e がない (失敗してもマージを止めない)'])
  assert.deepEqual(problemsOf(job('backend')), ['ジョブ ci-passed がない'])
})

test('rejects a job that fills the Maven cache alongside the backend job', () => {
  assert.deepEqual(problemsOf([...job('backend', '        cache: maven'), ...job('mutation', '    needs: scope', '        cache: maven'), ...job('scope'), ...gate('backend', 'mutation', 'scope')]), [
    'ジョブ mutation は Maven のキャッシュを使うのに backend の後に動かない (空のキャッシュで並んで Maven Central から取り、429 で落ちる)',
  ])
  assert.deepEqual(problemsOf([...job('backend', '        cache: maven'), ...job('mutation', '    needs: backend', '        cache: maven'), ...gate('backend', 'mutation')]), [])
})

test('rejects a check script that CI does not run or the documents do not list, except the ones run only on request', () => {
  const jobs = [...job('repository', '      - run: node scripts/check-a.mjs'), ...gate('repository')]
  assert.deepEqual(problemsOf(jobs, ['check-a.mjs', 'check-b.mjs', 'check-floorplan.mjs'], { 'CLAUDE.md': 'node scripts/check-a.mjs node scripts/check-b.mjs' }), [
    'CI が scripts/check-b.mjs を実行していない',
  ])
  assert.deepEqual(problemsOf(jobs, ['check-a.mjs'], { 'README.md': '' }), ['README.md のコミット前のチェックに scripts/check-a.mjs がない'])
})
