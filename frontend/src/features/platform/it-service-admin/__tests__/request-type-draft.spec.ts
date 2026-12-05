import { describe, expect, it } from 'vitest'
import {
  conditionChoices,
  draftFrom,
  emptyDraft,
  moveField,
  newField,
  problemsOf,
  toInput,
  type RequestTypeDraft,
} from '../request-type-draft'

const stored = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e',
  name: 'アカウント申請',
  description: '',
  group: '機器',
  workCategory: 'INCIDENT' as const,
  standardChange: false,
  fields: [
    {
      id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d01',
      label: 'システム',
      kind: 'SELECT' as const,
      required: true,
      options: ['メール', 'Wiki'],
      shownWhen: null,
    },
    {
      id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d02',
      label: 'Wiki のスペース',
      kind: 'SHORT_TEXT' as const,
      required: false,
      options: [],
      shownWhen: { field: 0, option: 'Wiki' },
    },
  ],
}

describe('request type draft', () => {
  it('round-trips a stored request type, keeping field ids', () => {
    expect(toInput(draftFrom(stored))).toEqual({
      name: 'アカウント申請',
      description: '',
      group: '機器',
      workCategory: 'INCIDENT',
      standardChange: false,
      fields: stored.fields,
    })
  })

  it('keeps a standard change only for a change request type', () => {
    const change = {
      ...emptyDraft(),
      name: '証明書の更新',
      workCategory: 'CHANGE' as const,
      standardChange: true,
    }
    expect(toInput(change).standardChange).toBe(true)
    expect(toInput({ ...change, workCategory: 'INCIDENT' }).standardChange).toBe(false)
    expect(
      draftFrom({ ...stored, workCategory: 'CHANGE', standardChange: true }).standardChange,
    ).toBe(true)
  })

  it('keeps a condition on its field when the fields are reordered and reports it once it points forward', () => {
    const draft = draftFrom(stored)
    moveField(draft, 1, -1)
    expect(toInput(draft).fields[0]?.shownWhen).toEqual({ field: 1, option: 'Wiki' })
    expect(problemsOf(draft)).toEqual(['conditionBroken'])
    moveField(draft, 0, 1)
    expect(problemsOf(draft)).toEqual([])
  })

  it('reports a condition whose option was removed and offers only options of earlier fields', () => {
    const draft = draftFrom(stored)
    expect(conditionChoices(draft, 1).map((choice) => choice.option)).toEqual(['メール', 'Wiki'])
    expect(conditionChoices(draft, 0)).toEqual([])
    draft.fields = draft.fields.map((field, index) =>
      index === 0 ? { ...field, optionsText: 'メール' } : field,
    )
    expect(problemsOf(draft)).toEqual(['conditionBroken'])
  })

  it('reads one option per line and drops blanks and duplicates', () => {
    const draft = draftFrom(stored)
    draft.fields = draft.fields.map((field) => ({
      ...field,
      optionsText: ' メール \n\nWiki\nメール\n',
    }))

    expect(toInput(draft).fields[0]?.options).toEqual(['メール', 'Wiki'])
  })

  it('sends no options for a text field even if some were typed before', () => {
    const draft = draftFrom(stored)
    draft.fields = draft.fields.map((field) => ({ ...field, kind: 'LONG_TEXT' as const }))

    expect(toInput(draft).fields[0]?.options).toEqual([])
  })

  it('omits the id of a new field', () => {
    const draft: RequestTypeDraft = { ...emptyDraft(), name: 'x', fields: [newField()] }

    expect(toInput(draft).fields[0]).not.toHaveProperty('id')
  })

  it('moves a field and ignores moves past either end', () => {
    const draft: RequestTypeDraft = {
      ...emptyDraft(),
      name: 'x',
      fields: [
        { ...newField(), label: 'a' },
        { ...newField(), label: 'b' },
      ],
    }

    moveField(draft, 1, -1)
    moveField(draft, 0, -1)
    moveField(draft, 1, 1)

    expect(draft.fields.map((field) => field.label)).toEqual(['b', 'a'])
  })

  it('reports what blocks saving', () => {
    const draft: RequestTypeDraft = {
      ...emptyDraft(),
      name: ' ',
      fields: [{ ...newField(), kind: 'SELECT' }],
    }

    expect(problemsOf(draft)).toEqual(['nameRequired', 'labelRequired', 'optionsRequired'])
  })
})
