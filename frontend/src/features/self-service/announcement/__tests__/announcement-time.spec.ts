import { describe, expect, it } from 'vitest'
import { formatPeriod, fromLocalInput, toLocalInput } from '../announcement-time'

describe('announcement time', () => {
  it('turns an instant into the value of a local date-time input and back', () => {
    const instant = '2026-12-01T00:30:00.000Z'
    expect(fromLocalInput(toLocalInput(instant))).toBe(instant)
    expect(toLocalInput(fromLocalInput('2026-03-04T05:06'))).toBe('2026-03-04T05:06')
  })

  it('leaves the end of an open period empty', () => {
    expect(formatPeriod('2026-12-01T00:30:00Z', null)).toMatch(/〜 $/)
    expect(formatPeriod('2026-12-01T00:30:00Z', '2026-12-02T00:30:00Z')).not.toMatch(/〜 $/)
  })
})
