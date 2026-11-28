import { describe, expect, it } from 'vitest'
import {
  addDays,
  dayOf,
  fromLocalInput,
  scheduleWindow,
  toLocalInput,
  windowProblem,
} from '../change-window'

describe('change windows', () => {
  it('round-trips a local date and time through the API format', () => {
    const iso = fromLocalInput('2030-04-01T09:30')
    expect(iso).not.toBeNull()
    expect(toLocalInput(iso ?? '')).toBe('2030-04-01T09:30')
    expect(fromLocalInput('')).toBeNull()
    expect(fromLocalInput('not a date')).toBeNull()
  })

  it('accepts a change that ends after it starts within thirty days', () => {
    const start = '2030-04-01T00:00:00.000Z'
    expect(windowProblem(start, '2030-04-01T01:00:00.000Z')).toBeNull()
    expect(windowProblem(start, '2030-05-01T00:00:00.000Z')).toBeNull()
    expect(windowProblem(start, '2030-05-01T00:01:00.000Z')).toBe('tooLong')
    expect(windowProblem(start, start)).toBe('endsBeforeStart')
    expect(windowProblem(start, '2030-03-31T23:00:00.000Z')).toBe('endsBeforeStart')
    expect(windowProblem(null, start)).toBe('missing')
    expect(windowProblem(start, null)).toBe('missing')
  })

  it('shows two weeks from a local midnight and files earlier starts under the first day', () => {
    const first = new Date(2030, 3, 1)
    expect(scheduleWindow(first)).toEqual({
      from: first.toISOString(),
      to: new Date(2030, 3, 15).toISOString(),
    })
    expect(addDays(first, -14)).toEqual(new Date(2030, 2, 18))
    expect(dayOf(new Date(2030, 3, 3, 22, 15).toISOString(), first)).toEqual(new Date(2030, 3, 3))
    expect(dayOf(new Date(2030, 2, 30, 8).toISOString(), first)).toEqual(first)
  })
})
