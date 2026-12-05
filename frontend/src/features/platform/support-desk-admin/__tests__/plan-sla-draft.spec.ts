import { describe, expect, it } from 'vitest'
import { planDraftFrom, planInputFrom } from '../plan-sla-draft'
import { planOf, planScope, requestTypeOf, typeScope } from '../sla-scope'

const stored = {
  planId: '00000000-0000-4000-8000-000000000001',
  planName: 'プレミアム',
  serviceName: 'メール',
  aroundTheClock: true,
  goals: [{ metric: 'RESOLUTION' as const, priority: 'MEDIUM' as const, targetMinutes: 120 }],
  metricGoals: [
    { metric: '作業開始まで', priority: 'HIGH' as const, targetMinutes: 15 },
    { metric: '消えた指標', priority: 'HIGH' as const, targetMinutes: 30 },
  ],
}

describe('plan SLA draft', () => {
  it('shows the goals of the current metrics in hours', () => {
    const draft = planDraftFrom(stored, ['作業開始まで', '作業時間'])

    expect(draft.aroundTheClock).toBe(true)
    expect(draft.goals.RESOLUTION.MEDIUM).toBe('2')
    expect(draft.metricGoals['作業開始まで']?.HIGH).toBe('0.25')
    expect(draft.metricGoals['作業時間']?.HIGH).toBe('')
    expect(Object.keys(draft.metricGoals)).toEqual(['作業開始まで', '作業時間'])
  })

  it('sends only the filled goals and drops goals of metrics that no longer exist', () => {
    const draft = planDraftFrom(stored, ['作業開始まで'])
    draft.aroundTheClock = false
    draft.goals.FIRST_RESPONSE.HIGHEST = '0.5'

    expect(planInputFrom(draft)).toEqual({
      aroundTheClock: false,
      goals: [
        { metric: 'FIRST_RESPONSE', priority: 'HIGHEST', targetMinutes: 30 },
        { metric: 'RESOLUTION', priority: 'MEDIUM', targetMinutes: 120 },
      ],
      metricGoals: [{ metric: '作業開始まで', priority: 'HIGH', targetMinutes: 15 }],
    })
  })
})

describe('SLA scope', () => {
  it('tells the support desk, a request type and a plan apart', () => {
    expect(requestTypeOf('')).toBeNull()
    expect(planOf('')).toBeNull()
    expect(requestTypeOf(typeScope('t1'))).toBe('t1')
    expect(planOf(typeScope('t1'))).toBeNull()
    expect(planOf(planScope('p1'))).toBe('p1')
    expect(requestTypeOf(planScope('p1'))).toBeNull()
  })
})
