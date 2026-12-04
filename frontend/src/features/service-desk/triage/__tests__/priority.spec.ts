import { describe, expect, it } from 'vitest'
import { priorityOf } from '../api'

describe('priorityOf', () => {
  it.each([
    ['HIGH', 'HIGH', 'HIGHEST'],
    ['HIGH', 'MEDIUM', 'HIGH'],
    ['HIGH', 'LOW', 'MEDIUM'],
    ['MEDIUM', 'HIGH', 'HIGH'],
    ['MEDIUM', 'MEDIUM', 'MEDIUM'],
    ['MEDIUM', 'LOW', 'LOW'],
    ['LOW', 'HIGH', 'MEDIUM'],
    ['LOW', 'MEDIUM', 'LOW'],
    ['LOW', 'LOW', 'LOWEST'],
  ] as const)(
    'impact %s and urgency %s give %s like the backend matrix',
    (impact, urgency, priority) => {
      expect(priorityOf(impact, urgency)).toBe(priority)
    },
  )
})
