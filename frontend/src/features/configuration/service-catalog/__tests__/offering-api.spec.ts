import { describe, expect, it } from 'vitest'
import { moved, parseAvailabilityTarget } from '../offering-api'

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

describe('parseAvailabilityTarget', () => {
  it('reads a percent above 0 and up to 100 with at most three decimals', () => {
    expect(parseAvailabilityTarget('99.9')).toBe(99.9)
    expect(parseAvailabilityTarget(' 100 ')).toBe(100)
    expect(parseAvailabilityTarget('0.001')).toBe(0.001)
    expect(parseAvailabilityTarget('99.995')).toBe(99.995)
  })

  it('reads an empty text as no target', () => {
    expect(parseAvailabilityTarget('')).toBeNull()
    expect(parseAvailabilityTarget('  ')).toBeNull()
  })

  it('rejects what the server would reject', () => {
    expect(parseAvailabilityTarget('0')).toBeUndefined()
    expect(parseAvailabilityTarget('100.001')).toBeUndefined()
    expect(parseAvailabilityTarget('99.9999')).toBeUndefined()
    expect(parseAvailabilityTarget('-1')).toBeUndefined()
    expect(parseAvailabilityTarget('99,9')).toBeUndefined()
    expect(parseAvailabilityTarget('abc')).toBeUndefined()
  })
})
