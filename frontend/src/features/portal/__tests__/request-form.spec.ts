import { describe, expect, it } from 'vitest'
import { missingOf, SUMMARY, toAnswers, visibleFields, type FormFieldShape } from '../request-form'

const fields: FormFieldShape[] = [
  {
    key: 'app',
    label: 'アプリ',
    kind: 'SHORT_TEXT',
    required: false,
    options: [],
    shownWhen: null,
  },
  {
    key: 'impact',
    label: '影響',
    kind: 'SELECT',
    required: true,
    options: ['自分だけ', '全社'],
    shownWhen: null,
  },
]

const conditional: FormFieldShape[] = [
  {
    key: 'os',
    label: 'OS',
    kind: 'SELECT',
    required: true,
    options: ['Windows', 'Mac'],
    shownWhen: null,
  },
  {
    key: 'version',
    label: 'バージョン',
    kind: 'SELECT',
    required: true,
    options: ['14', '15'],
    shownWhen: { field: 0, option: 'Mac' },
  },
  {
    key: 'chip',
    label: 'チップ',
    kind: 'SHORT_TEXT',
    required: true,
    options: [],
    shownWhen: { field: 1, option: '15' },
  },
]

describe('visibleFields', () => {
  it('shows a field only while the earlier field it depends on is shown and answered with its option', () => {
    const keys = (answers: Record<string, string>) =>
      visibleFields(conditional, answers).map((field) => field.key)
    expect(keys({})).toEqual(['os'])
    expect(keys({ os: ' Mac ' })).toEqual(['os', 'version'])
    expect(keys({ os: 'Mac', version: '15' })).toEqual(['os', 'version', 'chip'])
    expect(keys({ os: 'Windows', version: '15' })).toEqual(['os'])
  })

  it('leaves hidden fields out of the required check and the answers', () => {
    const values = {
      summary: 'PC',
      details: '',
      answers: { os: 'Windows', version: '15', chip: 'M4' },
    }
    expect(missingOf(conditional, values).size).toBe(0)
    expect(toAnswers(conditional, values)).toEqual({ os: 'Windows' })
    expect(missingOf(conditional, { ...values, answers: { os: 'Mac' } })).toEqual(
      new Set(['version']),
    )
  })
})

describe('missingOf', () => {
  it('lists the summary and required fields left blank', () => {
    expect(missingOf(fields, { summary: ' ', details: '', answers: { impact: '  ' } })).toEqual(
      new Set([SUMMARY, 'impact']),
    )
  })

  it('is empty once the required answers are in', () => {
    expect(
      missingOf(fields, { summary: 'PC', details: '', answers: { impact: '全社' } }).size,
    ).toBe(0)
  })
})

describe('toAnswers', () => {
  it('trims answers and leaves out blank ones and fields not on the form', () => {
    expect(
      toAnswers(fields, {
        summary: 'PC',
        details: '',
        answers: { app: '  ', impact: ' 全社 ', removed: 'x' },
      }),
    ).toEqual({ impact: '全社' })
  })
})
