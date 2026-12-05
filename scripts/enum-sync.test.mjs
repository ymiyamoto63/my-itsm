import assert from 'node:assert/strict'
import { test } from 'node:test'
import { enumProblems, frontendLists, javaEnums } from './enum-sync.mjs'

test('reads the constants of Java enums, with or without bodies', () => {
  const source = `
    public enum Priority { LOWEST, LOW, HIGH }
    enum Area {
        USERS(1),
        SUPPORT_DESKS(2);
        private final int order;
    }`
  assert.deepEqual(javaEnums(source), [
    { name: 'Priority', constants: ['LOWEST', 'LOW', 'HIGH'] },
    { name: 'Area', constants: ['USERS', 'SUPPORT_DESKS'] },
  ])
})

test('reads frontend lists given to zod or kept as constants', () => {
  const source = `
    const priorities = ['LOW', 'HIGH'] as const
    const schema = z.object({ area: z.enum(['USERS', 'SUPPORT_DESKS']) })
    const tabs = ['a', 'b'] as const`
  assert.deepEqual(frontendLists(source), [['LOW', 'HIGH'], ['USERS', 'SUPPORT_DESKS'], ['a', 'b']])
})

test('reports a frontend list that lacks a constant of the enum it mirrors', () => {
  const enums = [{ name: 'AuditAction', constants: ['CREATED', 'CHANGED', 'DELETED'] }]
  assert.deepEqual(enumProblems(enums, [{ file: 'api.ts', values: ['CREATED', 'CHANGED'] }]), [
    'api.ts: the list mirrors the backend enum AuditAction but lacks DELETED',
  ])
})

test('accepts complete lists, lists with extra frontend values, and unrelated lists', () => {
  const enums = [{ name: 'LinkKind', constants: ['BLOCKS', 'DUPLICATES', 'RELATES'] }]
  assert.deepEqual(
    enumProblems(enums, [
      { file: 'a.ts', values: ['BLOCKS', 'DUPLICATES', 'RELATES'] },
      { file: 'b.ts', values: ['BLOCKS', 'BLOCKED_BY', 'DUPLICATES', 'RELATES'] },
      { file: 'c.ts', values: ['MINE', 'ALL', 'BLOCKS'] },
    ]),
    [],
  )
})
