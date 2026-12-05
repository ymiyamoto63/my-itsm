import { describe, expect, it } from 'vitest'
import { planDraftFrom, planInputFrom } from '../plan-sla-draft'
import { planOf, planScope, requestTypeOf, typeScope } from '../sla-scope'

const untilWork = '00000000-0000-4000-8000-000000000011'
const working = '00000000-0000-4000-8000-000000000012'

const stored = {
  planId: '00000000-0000-4000-8000-000000000001',
  planName: 'プレミアム',
  serviceName: 'メール',
  aroundTheClock: true,
  goals: [
    { metricId: untilWork, priority: 'HIGH' as const, targetMinutes: 15 },
    { metricId: working, priority: 'MEDIUM' as const, targetMinutes: 120 },
  ],
}

describe('plan SLA draft', () => {
  it('shows the goals of the current metrics in hours', () => {
    const draft = planDraftFrom(stored, [untilWork, working])

    expect(draft.aroundTheClock).toBe(true)
    expect(draft.goals[untilWork]?.HIGH).toBe('0.25')
    expect(draft.goals[working]?.MEDIUM).toBe('2')
    expect(Object.keys(draft.goals)).toEqual([untilWork, working])
  })

  it('sends only the filled goals and the hours to measure in', () => {
    const draft = planDraftFrom(stored, [untilWork])
    draft.aroundTheClock = false

    expect(planInputFrom(draft)).toEqual({
      aroundTheClock: false,
      goals: [{ metricId: untilWork, priority: 'HIGH', targetMinutes: 15 }],
    })
  })
})

describe('SLA scope', () => {
  it('tells the service, a request type and a plan apart', () => {
    expect(requestTypeOf('')).toBeNull()
    expect(planOf('')).toBeNull()
    expect(requestTypeOf(typeScope('t1'))).toBe('t1')
    expect(planOf(typeScope('t1'))).toBeNull()
    expect(planOf(planScope('p1'))).toBe('p1')
    expect(requestTypeOf(planScope('p1'))).toBeNull()
  })
})
