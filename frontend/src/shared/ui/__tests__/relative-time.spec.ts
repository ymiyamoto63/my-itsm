import { describe, expect, it } from 'vitest'
import { relativeTime } from '../relative-time'

const now = new Date(2026, 11, 7, 12).getTime()
const ago = (milliseconds: number) => new Date(now - milliseconds).toISOString()

describe('relativeTime', () => {
  it('says now within a minute', () => {
    expect(relativeTime(ago(30_000), now)).toBe('今')
  })

  it('counts minutes, hours and days for the last week', () => {
    expect(relativeTime(ago(5 * 60_000), now)).toBe('5 分前')
    expect(relativeTime(ago(3 * 3_600_000), now)).toBe('3 時間前')
    expect(relativeTime(ago(24 * 3_600_000), now)).toBe('昨日')
    expect(relativeTime(ago(6 * 86_400_000), now)).toBe('6 日前')
  })

  it('shows the date after a week', () => {
    expect(relativeTime(ago(8 * 86_400_000), now)).toBe('2026/11/29')
  })
})
