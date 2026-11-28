import { describe, expect, it } from 'vitest'
import {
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
  workCategory: 'INCIDENT' as const,
  fields: [
    {
      id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d01',
      label: 'システム',
      kind: 'SELECT' as const,
      required: true,
      options: ['メール', 'Wiki'],
    },
  ],
}

describe('request type draft', () => {
  it('round-trips a stored request type, keeping field ids', () => {
    expect(toInput(draftFrom(stored))).toEqual({
      name: 'アカウント申請',
      description: '',
      workCategory: 'INCIDENT',
      fields: [stored.fields[0]],
    })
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
