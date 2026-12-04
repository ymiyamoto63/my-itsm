import { describe, expect, it } from 'vitest'
import { draftOf, nextStep, problemsOf } from '../escalation-draft'

describe('escalation draft', () => {
  it('starts with the next on-call person and then waits 15 more minutes for each step', () => {
    const first = nextStep([])
    const second = nextStep([first])

    expect(first).toEqual({ afterMinutes: 15, target: 'NEXT_ON_CALL', userId: null })
    expect(second).toEqual({ afterMinutes: 30, target: 'ADMINS', userId: null })
    expect(nextStep([{ afterMinutes: 1430, target: 'ADMINS', userId: null }]).afterMinutes).toBe(
      1440,
    )
  })

  it('turns saved steps back into a draft', () => {
    expect(
      draftOf({
        steps: [
          {
            afterMinutes: 5,
            target: 'USER',
            user: { id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e', displayName: '花子' },
          },
          { afterMinutes: 20, target: 'ADMINS', user: null },
        ],
      }),
    ).toEqual([
      { afterMinutes: 5, target: 'USER', userId: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e' },
      { afterMinutes: 20, target: 'ADMINS', userId: null },
    ])
  })

  it('finds the same mistakes the server refuses', () => {
    const ok = { afterMinutes: 5, target: 'ADMINS' as const, userId: null }

    expect(problemsOf([])).toEqual([])
    expect(problemsOf([ok, { ...ok, afterMinutes: 10 }])).toEqual([])
    expect(problemsOf([{ ...ok, afterMinutes: 0 }])).toEqual(['minutes'])
    expect(problemsOf([{ ...ok, afterMinutes: 1441 }])).toEqual(['minutes'])
    expect(problemsOf([{ ...ok, afterMinutes: 1.5 }])).toEqual(['minutes'])
    expect(problemsOf([ok, ok])).toEqual(['order'])
    expect(problemsOf([{ ...ok, target: 'USER' }])).toEqual(['person'])
    expect(
      problemsOf(Array.from({ length: 6 }, (_, index) => ({ ...ok, afterMinutes: index + 1 }))),
    ).toEqual(['tooMany'])
  })
})
