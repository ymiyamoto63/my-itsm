import { describe, expect, it } from 'vitest'
import { queueViewOf } from '../queue-view'

describe('queueViewOf', () => {
  it('reads the view from the address in any case', () => {
    expect(queueViewOf('unassigned')).toBe('UNASSIGNED')
    expect(queueViewOf('DONE')).toBe('DONE')
  })

  it('falls back to the requests assigned to me', () => {
    expect(queueViewOf(undefined)).toBe('MINE')
    expect(queueViewOf('everything')).toBe('MINE')
    expect(queueViewOf(['open'])).toBe('MINE')
  })
})
