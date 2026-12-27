import assert from 'node:assert/strict'
import { test } from 'node:test'
import { existsSync } from 'node:fs'
import { MOST_CHANGED_CLASSES_IN_ONE_SHARD, MOST_CHANGED_SHARDS, changedClassShards, CLASS_THAT_ALWAYS_HAS_MUTANTS, LONGEST_UNIT_SECONDS, MOST_CLASSES_IN_ONE_SHARD, MOST_SHARDS, MUTATION_LABEL, SHARD_OVERHEAD_SECONDS, excludedClassPatterns, isMutated, mutationScope, mutationShards, requestedMutationScope, targetClassesArgument, unitSecondsOfShard } from './mutation-scope.mjs'

const MAIN = 'backend/src/main/java/com/example/backend/'
const TEST = 'backend/src/test/java/com/example/backend/'

function scopeOf(changedPaths, existing = changedPaths) {
  return mutationScope(changedPaths, (path) => existing.includes(path))
}

test('skips when nothing in the backend code or its tests changed', () => {
  assert.equal(scopeOf(['frontend/src/App.vue', 'docs/roadmap.md']).scope, 'skip')
  assert.equal(scopeOf(['backend/src/main/resources/application.properties']).scope, 'skip')
})

test('mutates every class of the features whose production classes changed', () => {
  assert.deepEqual(
    scopeOf([
      `${MAIN}servicedesk/request/domain/Request.java`,
      `${MAIN}servicedesk/request/application/RequestDesk.java`,
      `${MAIN}platform/identity/domain/User.java`,
    ]).classes,
    ['com.example.backend.platform.identity.*', 'com.example.backend.servicedesk.request.*'],
  )
})

test('skips the classes that the mutation testing excludes', () => {
  assert.equal(scopeOf([`${MAIN}BackendApplication.java`]).scope, 'skip')
  assert.equal(scopeOf([`${MAIN}platform/identity/web/SecurityConfiguration.java`]).scope, 'skip')
  assert.deepEqual(scopeOf([`${MAIN}platform/identity/web/SecurityConfiguration.java`, `${MAIN}platform/identity/domain/User.java`]).classes, [
    'com.example.backend.platform.identity.*',
  ])
})

test('reads the excluded classes from the build', () => {
  const patterns = excludedClassPatterns('<excludedClasses><param>a.B</param><param>a.*Config</param></excludedClasses>')
  assert.deepEqual(
    ['a.B', 'a.BC', 'a.x.MyConfig', 'a.Configs'].map((name) => patterns.some((pattern) => pattern.test(name))),
    [true, false, true, false],
  )
  assert.equal(isMutated('com.example.backend.BackendApplication'), false)
  assert.equal(isMutated('com.example.backend.platform.identity.web.SecurityConfiguration'), false)
  assert.equal(isMutated('com.example.backend.platform.identity.domain.User'), true)
})

test('ignores deleted production classes', () => {
  assert.equal(scopeOf([`${MAIN}servicedesk/request/domain/Gone.java`], []).scope, 'skip')
})

test('mutates the class whose test changed', () => {
  const existing = [`${TEST}platform/identity/domain/UserTest.java`, `${MAIN}platform/identity/domain/User.java`]
  assert.deepEqual(scopeOf([existing[0]], existing).classes, ['com.example.backend.platform.identity.*'])
  assert.deepEqual(scopeOf([`${TEST}platform/identity/UsersTests.java`], [`${TEST}platform/identity/UsersTests.java`, `${MAIN}platform/identity/Users.java`]).classes, [
    'com.example.backend.platform.identity.*',
  ])
})

test('ignores changed tests that do not belong to one class', () => {
  assert.equal(scopeOf([`${TEST}servicedesk/request/RequestApiTest.java`, `${TEST}TestRequests.java`]).scope, 'skip')
})

test('mutates everything when a test is deleted or the build changes', () => {
  assert.equal(scopeOf([`${TEST}servicedesk/request/RequestApiTest.java`], []).scope, 'full')
  assert.equal(scopeOf(['backend/pom.xml']).scope, 'full')
  assert.equal(scopeOf(['backend/.mvn/wrapper/maven-wrapper.properties']).scope, 'full')
  assert.equal(scopeOf(['backend/mvnw']).scope, 'full')
})

test('targets each class with its nested classes, and a class that always has mutants so that PIT never warns that it found none', () => {
  const always = CLASS_THAT_ALWAYS_HAS_MUTANTS
  assert.equal(targetClassesArgument(['a.B', 'c.D']), `${always},${always}$*,a.B,a.B$*,c.D,c.D$*`)
  assert.equal(targetClassesArgument(['a.b.c.d.*']), `${always},${always}$*,a.b.c.d.*`)
  assert.equal(targetClassesArgument([always]), `${always},${always}$*`)
})

test('the class that always has mutants exists', () => {
  const path = `../backend/src/main/java/${CLASS_THAT_ALWAYS_HAS_MUTANTS.replaceAll('.', '/')}.java`
  assert.ok(existsSync(new URL(path, import.meta.url)))
})

test('runs one shard per feature, for every feature on main and for the changed ones on pull requests', () => {
  const always = `${CLASS_THAT_ALWAYS_HAS_MUTANTS},${CLASS_THAT_ALWAYS_HAS_MUTANTS}$*`
  const sources = [`${MAIN}BackendApplication.java`, `${MAIN}servicedesk/request/domain/A.java`, `${MAIN}servicedesk/request/web/B.java`, `${MAIN}shared/domain/Text.java`]
  assert.deepEqual(mutationShards({ scope: 'full' }, sources), [
    { name: 'servicedesk.request', targetClasses: `${always},com.example.backend.servicedesk.request.*` },
    { name: 'shared', targetClasses: `${always},com.example.backend.shared.*` },
  ])
  assert.deepEqual(mutationShards(scopeOf([`${MAIN}servicedesk/request/domain/A.java`]), sources), [
    { name: 'servicedesk.request', targetClasses: `${always},com.example.backend.servicedesk.request.*` },
  ])
  assert.deepEqual(mutationShards(scopeOf(['docs/roadmap.md']), sources), [])
})

test('splits a feature with too many classes for one shard into one shard per layer', () => {
  const always = `${CLASS_THAT_ALWAYS_HAS_MUTANTS},${CLASS_THAT_ALWAYS_HAS_MUTANTS}$*`
  const domain = Array.from({ length: MOST_CLASSES_IN_ONE_SHARD }, (_, index) => `${MAIN}servicedesk/request/domain/D${String(index)}.java`)
  const sources = [...domain, `${MAIN}servicedesk/request/web/W.java`, `${MAIN}servicedesk/request/Root.java`, `${MAIN}platform/identity/domain/User.java`]
  const expected = [
    { name: 'servicedesk.request.Root', targetClasses: `${always},com.example.backend.servicedesk.request.Root,com.example.backend.servicedesk.request.Root$*` },
    { name: 'servicedesk.request.domain', targetClasses: `${always},com.example.backend.servicedesk.request.domain.*` },
    { name: 'servicedesk.request.web', targetClasses: `${always},com.example.backend.servicedesk.request.web.*` },
  ]
  assert.deepEqual(mutationShards(scopeOf([`${MAIN}servicedesk/request/web/W.java`]), sources), expected)
  assert.deepEqual(mutationShards({ scope: 'full' }, sources), [{ name: 'platform.identity', targetClasses: `${always},com.example.backend.platform.identity.*` }, ...expected])
  assert.deepEqual(mutationShards({ scope: 'full' }, sources.slice(2), { 'servicedesk.request': LONGEST_UNIT_SECONDS }).map((shard) => shard.name), ['platform.identity', 'servicedesk.request'])
})

test('splits a feature that took too long into one shard per layer, sharing its recorded time by class count', () => {
  const sources = [`${MAIN}platform/identity/domain/User.java`, `${MAIN}platform/identity/web/A.java`, `${MAIN}platform/identity/web/B.java`, `${MAIN}shared/domain/Text.java`]
  assert.deepEqual(
    mutationShards({ scope: 'full' }, sources, { 'platform.identity': LONGEST_UNIT_SECONDS + 1 }).map((shard) => shard.name),
    ['platform.identity.domain', 'platform.identity.web', 'shared'],
  )
  assert.deepEqual(
    mutationShards({ scope: 'full' }, sources, { 'platform.identity': LONGEST_UNIT_SECONDS }).map((shard) => shard.name),
    ['platform.identity', 'shared'],
  )
})

test('packs the units into at most the shard limit, putting the longest ones first into the least loaded shard', () => {
  const features = Array.from({ length: MOST_SHARDS + 2 }, (_, index) => `f${String(index).padStart(2, '0')}`)
  const sources = features.map((feature) => `${MAIN}platform/${feature}/A.java`)
  const durations = Object.fromEntries(features.map((feature, index) => [`platform.${feature}`, index < MOST_SHARDS ? 100 + index : 1]))
  const shards = mutationShards({ scope: 'full' }, sources, durations)
  assert.equal(shards.length, MOST_SHARDS)
  assert.deepEqual(
    shards.filter((shard) => shard.name.includes(' + ')).map((shard) => shard.name),
    ['platform.f00 + platform.f16', 'platform.f01 + platform.f17'],
  )
  assert.equal(
    shards.find((shard) => shard.name === 'platform.f00 + platform.f16')?.targetClasses,
    `${CLASS_THAT_ALWAYS_HAS_MUTANTS},${CLASS_THAT_ALWAYS_HAS_MUTANTS}$*,com.example.backend.platform.f00.*,com.example.backend.platform.f16.*`,
  )
})

test('keeps one shard per feature while there are no more features than the shard limit', () => {
  const sources = [`${MAIN}platform/a/A.java`, `${MAIN}platform/b/B.java`]
  assert.deepEqual(
    mutationShards({ scope: 'full' }, sources, { 'platform.a': 1, 'platform.b': 1000 }).map((shard) => shard.name),
    ['platform.a', 'platform.b'],
  )
})

test('shares the time of a shard without its fixed overhead among its units by class count', () => {
  const sources = [`${MAIN}platform/a/A.java`, `${MAIN}platform/b/B.java`, `${MAIN}platform/b/C.java`, `${MAIN}servicedesk/request/Root.java`]
  assert.deepEqual(unitSecondsOfShard('platform.a + platform.b', SHARD_OVERHEAD_SECONDS + 300, sources), { 'platform.a': 100, 'platform.b': 200 })
  assert.deepEqual(unitSecondsOfShard('servicedesk.request.Root', SHARD_OVERHEAD_SECONDS - 10, sources), { 'servicedesk.request.Root': 0 })
})

test('mutates only when started by hand or asked for by a label on the pull request', () => {
  const changed = ['backend/src/main/java/com/example/backend/foo/Foo.java']
  const scopeOf = (event, labels) => requestedMutationScope({ event, labels, changedPaths: () => changed, exists: () => true }).scope
  assert.equal(scopeOf('workflow_dispatch', []), 'full')
  assert.equal(scopeOf('pull_request', [MUTATION_LABEL]), 'classes')
  assert.equal(scopeOf('pull_request', []), 'skip')
  assert.equal(scopeOf('pull_request', ['documentation']), 'skip')
  assert.equal(scopeOf('push', []), 'skip')
})

const changedOn = (paths, { event = 'pull_request', labels = [] } = {}) =>
  changedClassShards({ event, labels, changedPaths: () => paths, exists: () => true })

test('an ordinary pull request mutates only the changed classes with the tests of their features', () => {
  assert.deepEqual(changedOn([`${MAIN}servicedesk/request/domain/Request.java`, `${TEST}platform/identity/domain/UserTest.java`]), [
    {
      name: '1/1',
      targetClasses: 'com.example.backend.servicedesk.request.domain.Request,com.example.backend.servicedesk.request.domain.Request$*',
      targetTests: 'com.example.backend.servicedesk.request.*',
    },
  ])
  assert.equal(changedOn([`${MAIN}shared/domain/Text.java`])[0].targetTests, 'com.example.backend.*')
})

test('an ordinary pull request mutates nothing without changed production classes, or when the label mutates the whole features', () => {
  const path = `${MAIN}servicedesk/request/domain/Request.java`
  assert.deepEqual(changedOn(['frontend/src/App.vue']), [])
  assert.deepEqual(changedOn([path], { labels: [MUTATION_LABEL] }), [])
  assert.deepEqual(changedOn([path], { event: 'push' }), [])
})

test('many changed classes are split into jobs, and too many are left to the label', () => {
  const classes = (count) => Array.from({ length: count }, (_, i) => `${MAIN}servicedesk/request/domain/C${String(i)}.java`)
  const shards = changedOn(classes(MOST_CHANGED_CLASSES_IN_ONE_SHARD + 1))
  assert.equal(shards.length, 2)
  assert.equal(new Set(shards.flatMap((shard) => shard.targetClasses.split(','))).size, 2 * (MOST_CHANGED_CLASSES_IN_ONE_SHARD + 1))
  assert.deepEqual(changedOn(classes(MOST_CHANGED_CLASSES_IN_ONE_SHARD * MOST_CHANGED_SHARDS + 1)), [])
})
