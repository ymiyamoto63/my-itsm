import assert from 'node:assert/strict'
import { test } from 'node:test'
import { changedSpecs, e2eChangeProblems, isStylingOnly } from './e2e-changes.mjs'

const change = (status, path) => ({ status, path })

test('a screen change without an E2E change fails', () => {
  const problems = e2eChangeProblems([change('M', 'frontend/src/features/request/RequestPage.vue')])
  assert.equal(problems.length, 1)
  assert.match(problems[0], /RequestPage\.vue/)
})

test('a screen change with a changed or added E2E spec passes', () => {
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('M', 'frontend/e2e/portal.spec.ts')]), [])
  assert.deepEqual(e2eChangeProblems([change('A', 'frontend/src/New.vue'), change('A', 'frontend/e2e/new.spec.ts')]), [])
})

test('a deleted spec or a changed fixture does not count as an E2E change', () => {
  assert.equal(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('D', 'frontend/e2e/old.spec.ts')]).length, 1)
  assert.equal(e2eChangeProblems([change('M', 'frontend/src/App.vue'), change('M', 'frontend/e2e/fixtures.ts')]).length, 1)
})

test('deleted screens and non-screen files need no E2E change', () => {
  assert.deepEqual(e2eChangeProblems([change('D', 'frontend/src/Old.vue')]), [])
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/app/manual-messages.ts'), change('M', 'backend/pom.xml')]), [])
  assert.deepEqual(e2eChangeProblems([change('M', 'frontend/src/App.test.ts')]), [])
})

test('changed specs leave out deleted specs and other files', () => {
  assert.deepEqual(
    changedSpecs([change('M', 'frontend/e2e/a.spec.ts'), change('D', 'frontend/e2e/b.spec.ts'), change('A', 'frontend/e2e/fixtures.ts'), change('A', 'frontend/e2e/c.spec.ts')]),
    ['frontend/e2e/a.spec.ts', 'frontend/e2e/c.spec.ts'],
  )
})

const screen = (before, after) => ({ status: 'M', path: 'frontend/src/A.vue', before, after })

test('a change only to <style> blocks or static class attributes needs no E2E change', () => {
  const before = '<template>\n  <p class="a">{{ t(\'x\') }}</p>\n</template>\n<style scoped>\n.a { color: red; }\n</style>\n'
  assert.deepEqual(e2eChangeProblems([screen(before, before.replace('color: red', 'color: blue'))]), [])
  assert.deepEqual(e2eChangeProblems([screen(before, before.replace('class="a"', 'class="a mt-2 flex"'))]), [])
  assert.deepEqual(e2eChangeProblems([screen(before, before.replace('  <p class="a">', '  <p\n    class="a"\n  >'))]), [])
})

test('a change to the template, the script or a bound class still needs an E2E change', () => {
  const before = '<script setup lang="ts">\nconst open = false\n</script>\n<template>\n  <p class="a" :class="{ b: open }">x</p>\n</template>\n'
  assert.equal(e2eChangeProblems([screen(before, before.replace('>x<', '>y<'))]).length, 1)
  assert.equal(e2eChangeProblems([screen(before, before.replace('false', 'true'))]).length, 1)
  assert.equal(e2eChangeProblems([screen(before, before.replace('{ b: open }', '{ c: open }'))]).length, 1)
  assert.equal(isStylingOnly({ before: undefined, after: before }), false)
})
