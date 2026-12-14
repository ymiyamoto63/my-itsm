import assert from 'node:assert/strict'
import { test } from 'node:test'
import { commentsOf, isAllowed } from './comments.mjs'

function found(path, source) {
  return commentsOf(path, source)
    .filter((comment) => !isAllowed(path, comment, source))
    .map((comment) => `${String(comment.line)}:${comment.text.trim().split('\n')[0]}`)
}

test('finds line and block comments in code', () => {
  assert.deepEqual(found('a.ts', 'const a = 1 // why\n/* how */\n'), ['1:why', '2:how'])
  assert.deepEqual(found('A.java', 'int a = 1; // why\n'), ['1:why'])
  assert.deepEqual(found('deploy/nginx-https.conf', '# why\nevents {\n}\n'), ['1:why'])
})

test('ignores comment markers inside strings and regular expressions', () => {
  const source = [
    "const url = 'https://example.com'",
    'const path = /\\/portal\\/IT\\/articles\\//',
    'const slash = text.match(/[/]/)',
    'const ratio = 4 / 2 / 1',
    'const list = [/a\\/\\//, `//`]',
  ].join('\n')
  assert.deepEqual(found('a.ts', source), [])
  assert.deepEqual(found('A.vue', `<script setup lang="ts">\n${source}\n</script>`), [])
})

test('reads slashes in java as division, not regular expressions', () => {
  assert.deepEqual(found('A.java', 'int a = b / c; // why\nString s = "/x/";\n'), ['1:why'])
})

test('reads all three comment styles of Alloy, and primes and differences as code', () => {
  assert.deepEqual(found('a.als', "pred p { x' = x - y }\n-- users\nsig A {} // B\n/* C\nD */\n"), ['2:users', '3:B', '4:C'])
  assert.deepEqual(found('a.als', 'fact { all a: A | a.n >= 1 } -- why: the column is at least 1\n'), [])
})

test('allows only external facts, reasons and what the tools need', () => {
  assert.deepEqual(found('a.ts', '// external: works around a library bug\n'), [])
  assert.deepEqual(found('A.java', 'lock(a); // why: always lock the older request first to avoid deadlocks\n'), [])
  assert.deepEqual(found('a.sql', '-- why: the index serves the overdue list\n'), [])
  assert.deepEqual(found('a.ts', '// reads the user\n// const old = 1\n'), ['1:reads the user', '2:const old = 1'])
  assert.deepEqual(found('a.ts', '/* why: spans\nlines */\n'), ['1:why: spans'])
  assert.deepEqual(found('a.ts', '/// <reference types="vite/client" />\n'), [])
  assert.deepEqual(found('a.sh', '#!/usr/bin/env bash\n# why\n'), ['2:why'])
  assert.deepEqual(found('a.ts', '/* external: spans\nlines */\n'), ['1:external: spans'])
})
