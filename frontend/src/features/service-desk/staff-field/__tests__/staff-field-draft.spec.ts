import { describe, expect, it } from 'vitest'
import { draftsFrom, newDraft, problemsOf, toBodies } from '../staff-field-draft'

describe('staff field drafts', () => {
  it('keeps the ids of saved fields and the options only of select fields', () => {
    const drafts = draftsFrom([
      { id: 'a', label: '影響度', kind: 'SELECT', options: ['高', '低'] },
      { id: 'b', label: '契約番号', kind: 'SHORT_TEXT', options: [] },
    ])
    const added = {
      ...newDraft(),
      label: ' メモ ',
      kind: 'LONG_TEXT' as const,
      optionsText: '残る',
    }
    const select = drafts[0]
    if (select) select.optionsText = ' 高 \n\n中\n高'

    expect(toBodies([...drafts, added])).toEqual([
      { id: 'a', label: '影響度', kind: 'SELECT', options: ['高', '中'] },
      { id: 'b', label: '契約番号', kind: 'SHORT_TEXT', options: [] },
      { label: 'メモ', kind: 'LONG_TEXT', options: [] },
    ])
  })

  it('reports blank labels, repeated labels and select fields without options', () => {
    expect(problemsOf([{ ...newDraft(), label: '契約番号' }])).toEqual([])
    expect(
      problemsOf([
        { ...newDraft(), label: ' ' },
        { ...newDraft(), label: '影響度', kind: 'SELECT', optionsText: '\n ' },
        { ...newDraft(), label: ' 影響度' },
      ]),
    ).toEqual(['labelRequired', 'labelDuplicated', 'optionsRequired'])
  })
})
