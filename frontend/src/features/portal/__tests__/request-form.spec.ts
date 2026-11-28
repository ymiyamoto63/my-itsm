import { describe, expect, it } from 'vitest'
import { missingOf, SUMMARY, toAnswers, type FormFieldShape } from '../request-form'

const fields: FormFieldShape[] = [
  { key: 'app', label: 'アプリ', kind: 'SHORT_TEXT', required: false, options: [] },
  { key: 'impact', label: '影響', kind: 'SELECT', required: true, options: ['自分だけ', '全社'] },
]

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
