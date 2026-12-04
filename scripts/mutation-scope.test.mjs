import assert from 'node:assert/strict'
import { test } from 'node:test'
import { existsSync } from 'node:fs'
import { CLASS_THAT_ALWAYS_HAS_MUTANTS, MOST_CLASSES_IN_ONE_SHARD, MUTATION_LABEL, excludedClassPatterns, isMutated, mutationScope, mutationShards, requestedMutationScope, targetClassesArgument } from './mutation-scope.mjs'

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
      `${MAIN}request/domain/Request.java`,
      `${MAIN}request/application/RequestDesk.java`,
      `${MAIN}identity/domain/User.java`,
    ]).classes,
    ['com.example.backend.identity.*', 'com.example.backend.request.*'],
  )
})

test('skips the classes that the mutation testing excludes', () => {
  assert.equal(scopeOf([`${MAIN}BackendApplication.java`]).scope, 'skip')
  assert.equal(scopeOf([`${MAIN}identity/web/SecurityConfiguration.java`]).scope, 'skip')
  assert.deepEqual(scopeOf([`${MAIN}identity/web/SecurityConfiguration.java`, `${MAIN}identity/domain/User.java`]).classes, [
    'com.example.backend.identity.*',
  ])
})

test('reads the excluded classes from the build', () => {
  const patterns = excludedClassPatterns('<excludedClasses><param>a.B</param><param>a.*Config</param></excludedClasses>')
  assert.deepEqual(
    ['a.B', 'a.BC', 'a.x.MyConfig', 'a.Configs'].map((name) => patterns.some((pattern) => pattern.test(name))),
    [true, false, true, false],
  )
  assert.equal(isMutated('com.example.backend.BackendApplication'), false)
  assert.equal(isMutated('com.example.backend.identity.web.SecurityConfiguration'), false)
  assert.equal(isMutated('com.example.backend.identity.domain.User'), true)
})

test('ignores deleted production classes', () => {
  assert.equal(scopeOf([`${MAIN}request/domain/Gone.java`], []).scope, 'skip')
})

test('mutates the class whose test changed', () => {
  const existing = [`${TEST}identity/domain/UserTest.java`, `${MAIN}identity/domain/User.java`]
  assert.deepEqual(scopeOf([existing[0]], existing).classes, ['com.example.backend.identity.*'])
  assert.deepEqual(scopeOf([`${TEST}identity/UsersTests.java`], [`${TEST}identity/UsersTests.java`, `${MAIN}identity/Users.java`]).classes, [
    'com.example.backend.identity.*',
  ])
})

test('ignores changed tests that do not belong to one class', () => {
  assert.equal(scopeOf([`${TEST}request/RequestApiTest.java`, `${TEST}TestRequests.java`]).scope, 'skip')
})

test('mutates everything when a test is deleted or the build changes', () => {
  assert.equal(scopeOf([`${TEST}request/RequestApiTest.java`], []).scope, 'full')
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
  const sources = [`${MAIN}BackendApplication.java`, `${MAIN}request/domain/A.java`, `${MAIN}request/web/B.java`, `${MAIN}shared/domain/Text.java`]
  assert.deepEqual(mutationShards({ scope: 'full' }, sources), [
    { name: 'request', targetClasses: `${always},com.example.backend.request.*` },
    { name: 'shared', targetClasses: `${always},com.example.backend.shared.*` },
  ])
  assert.deepEqual(mutationShards(scopeOf([`${MAIN}request/domain/A.java`]), sources), [
    { name: 'request', targetClasses: `${always},com.example.backend.request.*` },
  ])
  assert.deepEqual(mutationShards(scopeOf(['docs/roadmap.md']), sources), [])
})

test('splits a feature with too many classes for one shard into one shard per layer', () => {
  const always = `${CLASS_THAT_ALWAYS_HAS_MUTANTS},${CLASS_THAT_ALWAYS_HAS_MUTANTS}$*`
  const domain = Array.from({ length: MOST_CLASSES_IN_ONE_SHARD }, (_, index) => `${MAIN}request/domain/D${String(index)}.java`)
  const sources = [...domain, `${MAIN}request/web/W.java`, `${MAIN}request/Root.java`, `${MAIN}identity/domain/User.java`]
  const expected = [
    { name: 'request.Root', targetClasses: `${always},com.example.backend.request.Root,com.example.backend.request.Root$*` },
    { name: 'request.domain', targetClasses: `${always},com.example.backend.request.domain.*` },
    { name: 'request.web', targetClasses: `${always},com.example.backend.request.web.*` },
  ]
  assert.deepEqual(mutationShards(scopeOf([`${MAIN}request/web/W.java`]), sources), expected)
  assert.deepEqual(mutationShards({ scope: 'full' }, sources), [{ name: 'identity', targetClasses: `${always},com.example.backend.identity.*` }, ...expected])
  assert.deepEqual(mutationShards({ scope: 'full' }, sources.slice(2)).map((shard) => shard.name), ['identity', 'request'])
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
