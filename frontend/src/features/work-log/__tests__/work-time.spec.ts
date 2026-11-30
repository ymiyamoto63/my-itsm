import { describe, expect, it } from 'vitest'
import { formatDuration, localDate, monthStart, parseDuration, periodIsValid } from '../work-time'

describe('parseDuration', () => {
  it.each([
    ['90', 90],
    ['1h 30m', 90],
    ['1h30m', 90],
    ['1.5h', 90],
    ['2H', 120],
    ['45m', 45],
    ['1時間30分', 90],
    ['１時間 ３０分', 90],
    ['20分', 20],
    ['24h', 1440],
    [' 0.25h ', 15],
  ])('reads %s as %i minutes', (text, minutes) => {
    expect(parseDuration(text)).toBe(minutes)
  })

  it.each(['', '  ', '0', '0m', '1441', '24h 1m', 'abc', '1x', 'h', '30m extra', '-5'])(
    'rejects %s',
    (text) => {
      expect(parseDuration(text)).toBeNull()
    },
  )
})

describe('formatDuration', () => {
  it.each([
    [5, '5分'],
    [60, '1時間'],
    [90, '1時間30分'],
    [1440, '24時間'],
  ])('shows %i minutes as %s', (minutes, text) => {
    expect(formatDuration(minutes)).toBe(text)
  })
})

describe('localDate', () => {
  it('uses the local calendar date', () => {
    expect(localDate(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05')
  })
})

describe('monthStart', () => {
  it('is the first day of the local month', () => {
    expect(monthStart(new Date(2026, 10, 30, 8))).toBe('2026-11-01')
  })
})

describe('periodIsValid', () => {
  it.each([
    ['2026-11-01', '2026-11-01', true],
    ['2026-11-01', '2027-01-31', true],
    ['2026-11-01', '2027-02-01', false],
    ['2026-11-02', '2026-11-01', false],
    ['', '2026-11-01', false],
  ])('%s to %s is %s', (from, to, valid) => {
    expect(periodIsValid(from, to)).toBe(valid)
  })
})
