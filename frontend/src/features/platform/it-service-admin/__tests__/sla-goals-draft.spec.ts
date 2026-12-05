import { describe, expect, it } from 'vitest'
import { draftFrom, goalsOf, isValidDraft, isValidHours } from '../sla-goals-draft'

const firstResponse = '00000000-0000-4000-8000-000000000001'
const resolution = '00000000-0000-4000-8000-000000000002'
const removed = '00000000-0000-4000-8000-000000000003'

const stored = [
  { metricId: firstResponse, priority: 'HIGHEST' as const, targetMinutes: 30 },
  { metricId: resolution, priority: 'MEDIUM' as const, targetMinutes: 960 },
]

describe('SLA goals draft', () => {
  it('shows the goals of each metric in hours and leaves missing ones blank', () => {
    const draft = draftFrom(stored, [firstResponse, resolution])

    expect(draft[firstResponse]).toEqual({
      HIGHEST: '0.5',
      HIGH: '',
      MEDIUM: '',
      LOW: '',
      LOWEST: '',
    })
    expect(draft[resolution]).toEqual({ HIGHEST: '', HIGH: '', MEDIUM: '16', LOW: '', LOWEST: '' })
  })

  it('round-trips the stored goals and drops goals of metrics that no longer exist', () => {
    expect(goalsOf(draftFrom(stored, [firstResponse, resolution]))).toEqual(stored)
    expect(
      goalsOf(
        draftFrom(
          [...stored, { metricId: removed, priority: 'LOW', targetMinutes: 60 }],
          [firstResponse, resolution],
        ),
      ),
    ).toEqual(stored)
  })

  it('sends hours as whole minutes and skips blanks', () => {
    const draft = draftFrom([], [firstResponse, resolution])
    const resolutionHours = draft[resolution]
    const firstResponseHours = draft[firstResponse]
    if (resolutionHours === undefined || firstResponseHours === undefined)
      throw new Error('missing')
    resolutionHours.LOW = '1.25'
    firstResponseHours.HIGH = ' '

    expect(goalsOf(draft)).toEqual([{ metricId: resolution, priority: 'LOW', targetMinutes: 75 }])
    expect(isValidDraft(draft)).toBe(true)
    resolutionHours.HIGH = '0'
    expect(isValidDraft(draft)).toBe(false)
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
