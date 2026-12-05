import { describe, expect, it } from 'vitest'
import { moved } from '../offering-api'

describe('moved', () => {
  it('swaps a plan with its neighbour', () => {
    expect(moved(['a', 'b', 'c'], 1, 1)).toEqual(['a', 'c', 'b'])
    expect(moved(['a', 'b', 'c'], 1, -1)).toEqual(['b', 'a', 'c'])
  })

  it('keeps the order when there is no neighbour', () => {
    expect(moved(['a', 'b'], 0, -1)).toEqual(['a', 'b'])
    expect(moved(['a', 'b'], 1, 1)).toEqual(['a', 'b'])
  })
})
