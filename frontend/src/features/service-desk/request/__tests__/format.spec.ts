import { describe, expect, it } from 'vitest'
import { formatAnswer } from '../format'

describe('formatAnswer', () => {
  it('shows a checked checkbox as yes', () => {
    expect(formatAnswer('CHECKBOX', 'true', 'はい')).toBe('はい')
  })

  it('lists the choices of a multi-select', () => {
    expect(formatAnswer('MULTI_SELECT', '東京\n大阪', 'はい')).toBe('東京、大阪')
  })

  it('shows a date as a local calendar date', () => {
    expect(formatAnswer('DATE', '2026-12-24', 'はい')).toBe('2026/12/24')
  })

  it('shows numbers and text as they were saved', () => {
    expect(formatAnswer('NUMBER', '1000.5', 'はい')).toBe('1000.5')
    expect(formatAnswer('SHORT_TEXT', 'true', 'はい')).toBe('true')
  })
})
