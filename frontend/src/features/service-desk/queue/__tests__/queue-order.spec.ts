import { describe, expect, it } from 'vitest'
import { neighborIn, neighborInLastQueue, rememberQueue } from '../queue-order'

describe('neighborIn', () => {
  it('finds the request before and after one in the queue', () => {
    const keys = ['NET-3', 'NET-2', 'NET-1']
    expect(neighborIn(keys, 'NET-2', 1)).toBe('NET-1')
    expect(neighborIn(keys, 'NET-2', -1)).toBe('NET-3')
    expect(neighborIn(keys, 'NET-1', 1)).toBeNull()
    expect(neighborIn(keys, 'NET-3', -1)).toBeNull()
    expect(neighborIn(keys, 'NET-9', 1)).toBeNull()
  })

  it('reads the queue that was shown last', () => {
    rememberQueue(['NET-5', 'NET-4'])
    expect(neighborInLastQueue('NET-5', 1)).toBe('NET-4')
  })
})
