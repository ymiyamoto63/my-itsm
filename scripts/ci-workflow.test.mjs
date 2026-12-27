import assert from 'node:assert/strict'
import { test } from 'node:test'
import { unpinnedActions, workflowProblems } from './ci-workflow.mjs'

const workflow = (jobs) => ['name: CI', '', 'on:', '  pull_request:', '', 'jobs:', ...jobs].join('\n')
const job = (name, ...lines) => [`  ${name}:`, '    runs-on: ubuntu-latest', ...lines]
const gate = (...needs) => job('ci-passed', `    needs: [${needs.join(', ')}]`)
const problemsOf = (jobs, checkScripts = [], documents = {}) => workflowProblems({ workflow: workflow(jobs), checkScripts, documents })

const warmer = ['      - uses: actions/cache@abc # v6', '          key: maven-k', '          restore-keys: maven-', '      - run: ./mvnw verify']
const restore = (key = 'maven-k', failOnMiss = true) => [
  '      - uses: actions/cache/restore@abc # v6',
  `          key: ${key}`,
  ...(failOnMiss ? ['          fail-on-cache-miss: true'] : []),
  '      - run: ./mvnw pitest',
]

test('accepts a workflow whose gate waits for every job', () => {
  assert.deepEqual(problemsOf([...job('backend', ...warmer), ...job('mutation', '    needs: [scope, backend]', ...restore()), ...job('scope'), ...gate('backend', 'mutation', 'scope')]), [])
})

test('rejects a job that the gate does not wait for, so that its failure would not block the merge', () => {
  assert.deepEqual(problemsOf([...job('backend'), ...job('e2e'), ...gate('backend')]), ['ci-passed の needs にジョブ e2e がない (失敗してもマージを止めない)'])
  assert.deepEqual(problemsOf(job('backend')), ['ジョブ ci-passed がない'])
})

test('rejects a Maven job that runs alongside the backend job instead of after it', () => {
  assert.deepEqual(problemsOf([...job('backend', ...warmer), ...job('mutation', '    needs: scope', ...restore()), ...job('scope'), ...gate('backend', 'mutation', 'scope')]), [
    'ジョブ mutation は Maven を使うのに backend の後に動かない (空のキャッシュで並んで Maven Central から取り、429 で落ちる)',
  ])
})

test('accepts a Maven job that runs alongside the backend job only when it may fail and stops without the cache', () => {
  const alongside = (failOnMiss) =>
    problemsOf([...job('backend', ...warmer), ...job('mutation', '    needs: scope', '    continue-on-error: true', ...restore('maven-k', failOnMiss)), ...job('scope'), ...gate('backend', 'mutation', 'scope')])
  assert.deepEqual(alongside(true), [])
  assert.equal(alongside(false).length, 2)
})

test('rejects an OSV-Scanner run on pom.xml, which checks only the direct dependencies that state a version', () => {
  const scan = (command) => problemsOf([...job('backend', `      - run: ${command}`), ...gate('backend')])
  assert.deepEqual(scan('scripts/osv-scanner.sh scan source --lockfile backend/pom.xml'), [
    '9 行目で OSV-Scanner に pom.xml を読ませている (推移的な依存を解決できず、版を書いた直接の依存しか調べないのに成功する)。Maven の cyclonedx-maven-plugin:makeBom で書き出した SBOM (bom.cdx.json) を渡す',
  ])
  assert.deepEqual(scan('../scripts/osv-scanner.sh scan source --lockfile target/bom.cdx.json'), [])
})

test('rejects a Maven job that does not restore exactly the cache the backend job saved', () => {
  const missing = 'ジョブ mutation は backend が保存した Maven のキャッシュを、同じキーと fail-on-cache-miss: true で戻していない'
  const withMutation = (...lines) => problemsOf([...job('backend', ...warmer), ...job('mutation', '    needs: backend', ...lines), ...gate('backend', 'mutation')])
  assert.deepEqual(withMutation('      - run: ./mvnw pitest'), [missing])
  assert.deepEqual(withMutation(...restore('maven-other')), [missing])
  assert.deepEqual(withMutation(...restore('maven-k', false)), [missing])
})

test('rejects a Maven cache of the backend job without restore-keys, so that a changed pom.xml downloads everything again', () => {
  const bare = warmer.filter((line) => !line.includes('restore-keys'))
  assert.deepEqual(problemsOf([...job('backend', ...bare), ...gate('backend')]), [
    'ジョブ backend の Maven のキャッシュに restore-keys がない (pom.xml を変えるたびに空のキャッシュで Maven Central からすべて取り、429 で落ちる)',
  ])
})

test('rejects the setup-java Maven cache, which is never saved again once its key exists', () => {
  assert.deepEqual(problemsOf([...job('backend', '        cache: maven', ...warmer), ...gate('backend')]), [
    'ジョブ backend が setup-java の cache: maven を使う (キーがあると保存し直さないので、後から取ったプラグインがキャッシュに入らない)',
  ])
})

test('rejects a check script that CI does not run, and documents that do not run every check before a commit', () => {
  const jobs = [...job('repository', '      - run: node scripts/check-a.mjs'), ...gate('repository')]
  assert.deepEqual(problemsOf(jobs, ['check-a.mjs', 'check-b.mjs'], { 'AGENTS.md': 'node scripts/verify.mjs' }), ['CI が scripts/check-b.mjs を実行していない'])
  assert.deepEqual(problemsOf(jobs, ['check-a.mjs'], { 'README.md': 'node scripts/check-a.mjs' }), [
    'README.md のコミット前のチェックに node scripts/verify.mjs がない',
  ])
})

test('rejects an action that is not pinned to a commit SHA, since a tag can be moved to other code', () => {
  const sha = 'a'.repeat(40)
  assert.deepEqual(
    unpinnedActions({
      'ci.yml': [
        `      - uses: actions/checkout@${sha} # v7`,
        "      - uses: './.github/actions/local'",
        `        uses: docker://alpine@sha256:${'b'.repeat(64)}`,
        '      - uses: actions/setup-node@v6',
        `      - uses: "github/codeql-action/init@${sha.slice(1)}"`,
      ].join('\n'),
    }),
    [
      'ci.yml:4 の actions/setup-node@v6 がコミットの SHA で固定されていない (タグは差し替えられる)',
      `ci.yml:5 の github/codeql-action/init@${sha.slice(1)} がコミットの SHA で固定されていない (タグは差し替えられる)`,
    ],
  )
})
