import { describe, expect, it } from 'vitest'
import type { ProjectReport } from '../api'
import { lastDays, summarize } from '../report-summary'

const empty: ProjectReport = {
  days: [],
  sla: [],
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

describe('lastDays', () => {
  it('ends today and counts today as one of the days', () => {
    expect(lastDays(7, new Date(2026, 0, 3))).toEqual({ from: '2025-12-28', to: '2026-01-03' })
    expect(lastDays(1, new Date(2026, 10, 29))).toEqual({ from: '2026-11-29', to: '2026-11-29' })
  })
})
