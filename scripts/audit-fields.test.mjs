import assert from 'node:assert/strict'
import { test } from 'node:test'
import { auditFieldProblems, labelledFields, recordedFields } from './audit-fields.mjs'

test('reads the fields the backend records, also across lines', () => {
  const source = `
    new SettingChange("name", before, after);
    SettingChange.differences(
            new SettingChange(
                    "zone", a, b));`
  assert.deepEqual(recordedFields(source), ['name', 'zone'])
})

test('reads the labels of the audit log fields only', () => {
  const messages = `
    actions: { CREATED: '作成' },
    fields: {
      name: '名前',
      sla: '{metric} ({priority})',
      zone: 'タイムゾーン',
    },
    values: { none: 'なし' },`
  assert.deepEqual(labelledFields(messages), ['name', 'sla', 'zone'])
})

test('reports a recorded field without a label once', () => {
  assert.deepEqual(auditFieldProblems(['name', 'shiftDays', 'shiftDays'], ['name']), [
    'the audit log records the field "shiftDays" but frontend/src/features/analytics/audit-log/messages.ts has no auditLog.fields.shiftDays',
  ])
})
