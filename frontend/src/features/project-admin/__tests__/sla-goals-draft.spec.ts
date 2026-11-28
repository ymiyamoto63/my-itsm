import { describe, expect, it } from 'vitest'
import { draftFrom, isValidHours, toInput } from '../sla-goals-draft'

const stored = {
  goals: [
    { metric: 'FIRST_RESPONSE' as const, priority: 'HIGHEST' as const, targetMinutes: 30 },
    { metric: 'RESOLUTION' as const, priority: 'MEDIUM' as const, targetMinutes: 960 },
  ],
}

describe('SLA goals draft', () => {
  it('shows goals in hours and leaves missing ones blank', () => {
    const draft = draftFrom(stored)

    expect(draft.FIRST_RESPONSE).toEqual({
      HIGHEST: '0.5',
      HIGH: '',
      MEDIUM: '',
      LOW: '',
      LOWEST: '',
    })
    expect(draft.RESOLUTION).toEqual({ HIGHEST: '', HIGH: '', MEDIUM: '16', LOW: '', LOWEST: '' })
  })

  it('round-trips the stored goals', () => {
    expect(toInput(draftFrom(stored))).toEqual(stored)
  })

  it('sends hours as whole minutes and skips blanks', () => {
    const draft = draftFrom({ goals: [] })
    draft.RESOLUTION.LOW = '1.25'
    draft.FIRST_RESPONSE.HIGH = ' '

    expect(toInput(draft)).toEqual({
      goals: [{ metric: 'RESOLUTION', priority: 'LOW', targetMinutes: 75 }],
    })
  })

  it('accepts blanks and goals between one minute and a thousand hours', () => {
    expect(isValidHours('')).toBe(true)
    expect(isValidHours('4')).toBe(true)
    expect(isValidHours('1000')).toBe(true)
    expect(isValidHours('0.0167')).toBe(true)
    expect(isValidHours('0')).toBe(false)
    expect(isValidHours('0.001')).toBe(false)
    expect(isValidHours('1000.1')).toBe(false)
    expect(isValidHours('-1')).toBe(false)
    expect(isValidHours('abc')).toBe(false)
  })
})
