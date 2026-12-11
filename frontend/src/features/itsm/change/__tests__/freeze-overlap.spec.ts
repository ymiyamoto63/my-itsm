import { describe, expect, it } from 'vitest'
import { freezesOverlapping, type ChangeFreeze } from '../api'

const yearEnd: ChangeFreeze = {
  id: '0f8fad5b-d9cb-469f-a165-70867728950e',
  name: '年末年始',
  start: '2026-12-28T00:00:00Z',
  end: '2027-01-04T00:00:00Z',
}

describe('freezesOverlapping', () => {
  it('finds a freeze that shares any part of the change window', () => {
    expect(freezesOverlapping([yearEnd], '2026-12-27T22:00:00Z', '2026-12-28T00:00:01Z')).toEqual([
      yearEnd,
    ])
    expect(freezesOverlapping([yearEnd], '2027-01-03T23:59:59Z', '2027-01-05T00:00:00Z')).toEqual([
      yearEnd,
    ])
  })

  it('leaves out a freeze that only touches the window at its edge', () => {
    expect(freezesOverlapping([yearEnd], '2026-12-27T00:00:00Z', '2026-12-28T00:00:00Z')).toEqual(
      [],
    )
    expect(freezesOverlapping([yearEnd], '2027-01-04T00:00:00Z', '2027-01-05T00:00:00Z')).toEqual(
      [],
    )
  })
})
