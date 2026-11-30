import assert from 'node:assert/strict'
import { test } from 'node:test'
import { invisibleCharacters } from './invisible-characters.mjs'

test('finds byte order marks and zero-width characters by line', () => {
  assert.deepEqual(invisibleCharacters('A.java', 'int a;\nString b = "\uFEFF";\nx\u200By'), [
    'A.java:2: U+FEFF is invisible; build it from its code 0xFEFF instead',
    'A.java:3: U+200B is invisible; build it from its code 0x200B instead',
  ])
})

test('accepts escapes and visible text', () => {
  assert.deepEqual(invisibleCharacters('a.ts', "const bom = '\\uFEFF'\nconst ja = '日本語　全角'\n"), [])
})
