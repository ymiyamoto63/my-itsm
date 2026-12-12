import { describe, expect, it } from 'vitest'
import { bodyOf, draftOf, emptyDraft } from '../recurring-work-draft'

describe('recurring work draft', () => {
  it('sends only the day fields that the frequency uses', () => {
    const draft = { ...emptyDraft('2026-12-12'), summary: ' {年月} の点検 ', intervalMonths: 3 }
    expect(bodyOf({ ...draft, frequency: 'DAILY' })).toMatchObject({
      summary: '{年月} の点検',
      weekday: null,
      monthDay: null,
      intervalMonths: 1,
      endsOn: null,
    })
    expect(bodyOf({ ...draft, frequency: 'WEEKLY', weekday: 'FRIDAY' })).toMatchObject({
      weekday: 'FRIDAY',
      monthDay: null,
    })
    expect(bodyOf({ ...draft, monthDay: 31, endsOn: '2027-03-31' })).toMatchObject({
      weekday: null,
      monthDay: 31,
      intervalMonths: 3,
      endsOn: '2027-03-31',
    })
  })

  it('edits a saved schedule from its own values', () => {
    const draft = draftOf({
      id: '00000000-0000-4000-8000-000000000001',
      requestTypeId: '00000000-0000-4000-8000-000000000002',
      summary: '週次の点検',
      details: '',
      reporter: { id: '00000000-0000-4000-8000-000000000003', displayName: '担当' },
      priority: 'HIGH',
      frequency: 'WEEKLY',
      weekday: 'TUESDAY',
      monthDay: null,
      intervalMonths: 1,
      time: '08:30:00',
      startsOn: '2026-12-01',
      endsOn: null,
      holidayPolicy: 'SKIP',
      enabled: false,
      nextRunAt: null,
    })
    expect(draft).toMatchObject({ weekday: 'TUESDAY', monthDay: 1, time: '08:30', endsOn: '' })
  })
})
