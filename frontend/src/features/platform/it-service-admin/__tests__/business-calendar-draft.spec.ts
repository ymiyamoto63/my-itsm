import { describe, expect, it } from 'vitest'
import {
  draftFrom,
  type BusinessCalendarDraft,
  type DayDraft,
  newHoliday,
  problemsOf,
  timeZonesIncluding,
  toInput,
} from '../business-calendar-draft'

const stored = {
  timeZone: 'Asia/Tokyo',
  workingHours: [
    { day: 'MONDAY' as const, start: '09:00:00', end: '18:00:00' },
    { day: 'SATURDAY' as const, start: '10:00:00', end: '14:30:00' },
  ],
  holidays: [{ date: '2026-12-25', name: 'クリスマス' }],
}

function dayOf(draft: BusinessCalendarDraft, index: number): DayDraft {
  const day = draft.days[index]
  if (day === undefined) throw new Error(`no day ${String(index)}`)
  return day
}

describe('business calendar draft', () => {
  it('lists every day of the week, opening only the stored ones', () => {
    const draft = draftFrom(stored)

    expect(draft.days.map((day) => [day.day, day.open, day.start, day.end])).toEqual([
      ['MONDAY', true, '09:00', '18:00'],
      ['TUESDAY', false, '09:00', '18:00'],
      ['WEDNESDAY', false, '09:00', '18:00'],
      ['THURSDAY', false, '09:00', '18:00'],
      ['FRIDAY', false, '09:00', '18:00'],
      ['SATURDAY', true, '10:00', '14:30'],
      ['SUNDAY', false, '09:00', '18:00'],
    ])
  })

  it('sends only the open days and trimmed holiday names', () => {
    const draft = draftFrom(stored)
    dayOf(draft, 1).open = true
    draft.holidays.push({ ...newHoliday(), date: '2026-01-01', name: ' 元日 ' })

    expect(toInput(draft)).toEqual({
      timeZone: 'Asia/Tokyo',
      workingHours: [
        { day: 'MONDAY', start: '09:00', end: '18:00' },
        { day: 'TUESDAY', start: '09:00', end: '18:00' },
        { day: 'SATURDAY', start: '10:00', end: '14:30' },
      ],
      holidays: [
        { date: '2026-12-25', name: 'クリスマス' },
        { date: '2026-01-01', name: '元日' },
      ],
    })
  })

  it('finds no problems in a stored calendar', () => {
    expect(problemsOf(draftFrom(stored))).toEqual([])
  })

  it('needs a working day whose hours start before they end', () => {
    const closed = draftFrom(stored)
    closed.days.forEach((day) => (day.open = false))
    expect(problemsOf(closed)).toEqual(['noWorkingDay'])

    const reversed = draftFrom(stored)
    dayOf(reversed, 0).start = '18:00'
    dayOf(reversed, 0).end = '09:00'
    expect(problemsOf(reversed)).toEqual(['startAfterEnd'])

    const empty = draftFrom(stored)
    dayOf(empty, 0).end = ''
    expect(problemsOf(empty)).toEqual(['startAfterEnd'])

    const closedDayIgnored = draftFrom(stored)
    dayOf(closedDayIgnored, 1).start = '18:00'
    expect(problemsOf(closedDayIgnored)).toEqual([])
  })

  it('needs complete holidays on distinct dates', () => {
    const incomplete = draftFrom(stored)
    incomplete.holidays.push(newHoliday())
    expect(problemsOf(incomplete)).toEqual(['holidayIncomplete'])

    const unnamed = draftFrom(stored)
    unnamed.holidays.push({ ...newHoliday(), date: '2026-01-01', name: ' ' })
    expect(problemsOf(unnamed)).toEqual(['holidayIncomplete'])

    const duplicate = draftFrom(stored)
    duplicate.holidays.push({ ...newHoliday(), date: '2026-12-25', name: '別名' })
    expect(problemsOf(duplicate)).toEqual(['holidayDuplicate'])
  })

  it('offers the current time zone even when the browser does not know it', () => {
    expect(timeZonesIncluding('Asia/Tokyo')).toContain('Asia/Tokyo')
    expect(timeZonesIncluding('Asia/Tokyo').filter((zone) => zone === 'Asia/Tokyo')).toHaveLength(1)
    expect(timeZonesIncluding('Legacy/Zone')[0]).toBe('Legacy/Zone')
  })
})
