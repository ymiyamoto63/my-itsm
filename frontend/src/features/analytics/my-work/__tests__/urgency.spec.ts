import { describe, expect, it } from 'vitest'
import { urgentFirst } from '../urgency'

describe('urgentFirst', () => {
  it('puts the request closest to its SLA goal first and those without a clock last', () => {
    const remaining = new Map([
      ['NET-1', 120],
      ['NET-2', -30],
      ['NET-4', 5],
    ])
    const requests = ['NET-1', 'NET-2', 'NET-3', 'NET-4'].map((key) => ({ key }))

    expect(
      urgentFirst(requests, (key) => remaining.get(key)).map((request) => request.key),
    ).toEqual(['NET-2', 'NET-4', 'NET-1', 'NET-3'])
  })

  it('keeps the order of requests without a clock', () => {
    const requests = ['NET-3', 'NET-1'].map((key) => ({ key }))

    expect(urgentFirst(requests, () => undefined).map((request) => request.key)).toEqual([
      'NET-3',
      'NET-1',
    ])
  })
})
