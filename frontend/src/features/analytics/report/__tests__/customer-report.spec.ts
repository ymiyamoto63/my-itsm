import { describe, expect, it } from 'vitest'
import type { CustomerReport } from '../api'
import { currentMonth, monthPeriod, ratingAverage, totalsOf } from '../customer-report'

const contract = (
  created: number,
  sla: CustomerReport['contracts'][number]['sla'],
  ratings: number[],
  met: boolean | null = null,
): CustomerReport['contracts'][number] => ({
  id: '00000000-0000-4000-8000-000000000001',
  serviceName: '回線',
  party: { kind: 'COMPANY', id: '00000000-0000-4000-8000-000000000002', name: 'サンプル商事' },
  planName: '標準',
  created,
  resolved: created - 1,
  sla,
  ratings,
  availability: { percent: 99.95, downtimeMinutes: 22, target: met === null ? null : 99.9, met },
})

describe('monthPeriod', () => {
  it('spans the whole month, including leap days', () => {
    expect(monthPeriod('2026-12')).toEqual({ from: '2026-12-01', to: '2026-12-31' })
    expect(monthPeriod('2028-02')).toEqual({ from: '2028-02-01', to: '2028-02-29' })
    expect(monthPeriod('2026-04')).toEqual({ from: '2026-04-01', to: '2026-04-30' })
  })
})

describe('currentMonth', () => {
  it('names the month of the local date', () => {
    expect(currentMonth(new Date(2026, 0, 31))).toBe('2026-01')
    expect(currentMonth(new Date(2026, 10, 1))).toBe('2026-11')
  })
})

describe('ratingAverage', () => {
  it('weights each star by its count', () => {
    expect(ratingAverage([0, 0, 0, 1, 1])).toEqual({ count: 2, average: 4.5 })
    expect(ratingAverage([0, 0, 0, 0, 0])).toEqual({ count: 0, average: null })
  })
})

describe('totalsOf', () => {
  it('adds up the contracts and their SLA results by metric', () => {
    const totals = totalsOf({
      from: '2026-12-01',
      to: '2026-12-31',
      contracts: [
        contract(3, [{ metric: '解決までの時間', met: 2, breached: 1 }], [0, 0, 1, 0, 0], true),
        contract(
          2,
          [
            { metric: '解決までの時間', met: 1, breached: 0 },
            { metric: '初回応答', met: 2, breached: 0 },
          ],
          [0, 0, 0, 0, 2],
        ),
      ],
    })

    expect(totals.created).toBe(5)
    expect(totals.resolved).toBe(3)
    expect(totals.sla).toEqual([
      { metric: '解決までの時間', met: 3, breached: 1 },
      { metric: '初回応答', met: 2, breached: 0 },
    ])
    expect(totals.ratings).toEqual([0, 0, 1, 0, 2])
    expect(totals.availability).toEqual({ met: 1, missed: 0 })
  })

  it('counts the contracts that met and missed their availability target', () => {
    const totals = totalsOf({
      from: '2026-12-01',
      to: '2026-12-31',
      contracts: [
        contract(1, [], [0, 0, 0, 0, 0], true),
        contract(1, [], [0, 0, 0, 0, 0], false),
        contract(1, [], [0, 0, 0, 0, 0], false),
        contract(1, [], [0, 0, 0, 0, 0], null),
        { ...contract(1, [], [0, 0, 0, 0, 0]), availability: null },
      ],
    })

    expect(totals.availability).toEqual({ met: 1, missed: 2 })
  })
})
