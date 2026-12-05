import { describe, expect, it } from 'vitest'
import type { SupportDeskReport } from '../api'
import { achievement, changeSuccessRate, firstContactRate, summarize } from '../report-summary'

const empty: SupportDeskReport = {
  days: [],
  sla: [],
  customSla: [],
  changes: { changes: 0, succeeded: 0, partlySucceeded: 0, failed: 0 },
  firstContact: { resolved: 0, resolvedAtFirstContact: 0 },
  speed: { responded: 0, meanMinutesToRespond: null, resolved: 0, meanMinutesToResolve: null },
  ratings: [0, 0, 0, 0, 0],
  byAssignee: [],
  byWorkCategory: [],
  byRequestType: [],
}

describe('summarize', () => {
  it('adds up the days and finds the busiest one', () => {
    const summary = summarize({
      ...empty,
      days: [
        { date: '2026-11-01', created: 3, resolved: 1 },
        { date: '2026-11-02', created: 2, resolved: 5 },
      ],
    })

    expect(summary.created).toBe(5)
    expect(summary.resolved).toBe(6)
    expect(summary.busiestDay).toBe(5)
  })

  it('rates SLA goals over the clocks that met or missed them', () => {
    const summary = summarize({
      ...empty,
      sla: [
        { metric: 'FIRST_RESPONSE', met: 3, breached: 1 },
        { metric: 'RESOLUTION', met: 0, breached: 0 },
      ],
    })

    expect(summary.firstResponseRate).toBe(0.75)
    expect(summary.resolutionRate).toBeNull()
  })

  it('averages the ratings by their stars', () => {
    expect(summarize({ ...empty, ratings: [1, 0, 0, 1, 2] })).toMatchObject({
      ratingCount: 4,
      averageRating: 3.75,
    })
    expect(summarize(empty)).toMatchObject({
      ratingCount: 0,
      averageRating: null,
      busiestDay: 0,
      firstResponseRate: null,
    })
  })
})

describe('achievement', () => {
  it('is the share of met clocks, or null when nothing was measured', () => {
    expect(achievement({ met: 3, breached: 1 })).toBe(0.75)
    expect(achievement({ met: 0, breached: 2 })).toBe(0)
    expect(achievement({ met: 0, breached: 0 })).toBeNull()
    expect(achievement(undefined)).toBeNull()
  })
})

describe('firstContactRate', () => {
  it('is the share of resolved requests settled at the first contact', () => {
    expect(
      firstContactRate({ ...empty, firstContact: { resolved: 4, resolvedAtFirstContact: 3 } }),
    ).toBe(0.75)
    expect(firstContactRate(empty)).toBeNull()
  })
})

describe('changeSuccessRate', () => {
  it('is the share of reviewed changes that fully succeeded', () => {
    expect(
      changeSuccessRate({
        ...empty,
        changes: { changes: 5, succeeded: 2, partlySucceeded: 1, failed: 1 },
      }),
    ).toBe(0.5)
    expect(
      changeSuccessRate({
        ...empty,
        changes: { changes: 3, succeeded: 0, partlySucceeded: 0, failed: 0 },
      }),
    ).toBeNull()
  })
})
