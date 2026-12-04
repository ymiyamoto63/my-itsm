import { describe, expect, it } from 'vitest'
import { localToday, stateOn } from '../contract-state'

describe('stateOn', () => {
  const period = { startsOn: '2026-04-01', endsOn: '2027-03-31' }

  it('is upcoming before the first day and ended after the last day', () => {
    expect(stateOn(period, '2026-03-31')).toBe('UPCOMING')
    expect(stateOn(period, '2026-04-01')).toBe('ACTIVE')
    expect(stateOn(period, '2027-03-31')).toBe('ACTIVE')
    expect(stateOn(period, '2027-04-01')).toBe('ENDED')
  })

  it('never ends without an end date', () => {
    expect(stateOn({ startsOn: '2026-04-01', endsOn: null }, '2099-12-31')).toBe('ACTIVE')
  })
})

describe('localToday', () => {
  it('writes the local date as an ISO date', () => {
    expect(localToday(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05')
  })
})
