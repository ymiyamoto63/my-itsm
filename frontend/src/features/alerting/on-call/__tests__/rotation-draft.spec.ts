import { describe, expect, it } from 'vitest'
import type { RotationBody } from '../api'
import { draftOf, moved, nextMorning, problemsOf } from '../rotation-draft'

const person = (id: string) => ({ id, displayName: id })

const valid: RotationBody = {
  firstHandoff: '2026-11-30T09:00',
  shiftDays: 7,
  memberIds: ['a'],
  overrides: [],
}

describe('draftOf', () => {
  it('starts a new rotation weekly from the next morning', () => {
    expect(draftOf(null, '2026-12-01T09:00')).toEqual({
      firstHandoff: '2026-12-01T09:00',
      shiftDays: 7,
      memberIds: [],
      overrides: [],
    })
  })

  it('edits a saved rotation with times to the minute', () => {
    expect(
      draftOf(
        {
          firstHandoff: '2026-11-30T09:00:00',
          shiftDays: 1,
          members: [person('a'), person('b')],
          overrides: [
            { user: person('b'), startsAt: '2026-12-01T00:00:00', endsAt: '2026-12-02T00:00:00' },
          ],
        },
        '2026-12-01T09:00',
      ),
    ).toEqual({
      firstHandoff: '2026-11-30T09:00',
      shiftDays: 1,
      memberIds: ['a', 'b'],
      overrides: [{ userId: 'b', startsAt: '2026-12-01T00:00', endsAt: '2026-12-02T00:00' }],
    })
  })
})

describe('problemsOf', () => {
  it('accepts a complete rotation', () => {
    expect(problemsOf(valid)).toEqual([])
  })

  it('names what is missing or out of range', () => {
    expect(
      problemsOf({
        firstHandoff: '',
        shiftDays: 29,
        memberIds: [],
        overrides: [{ userId: 'a', startsAt: '2026-12-02T00:00', endsAt: '2026-12-01T00:00' }],
      }),
    ).toEqual(['noHandoff', 'shiftDays', 'noMembers', 'override'])
    expect(problemsOf({ ...valid, shiftDays: 0 })).toEqual(['shiftDays'])
    expect(problemsOf({ ...valid, shiftDays: 1.5 })).toEqual(['shiftDays'])
    expect(
      problemsOf({ ...valid, memberIds: Array.from({ length: 21 }, (_, n) => String(n)) }),
    ).toEqual(['tooManyMembers'])
    expect(
      problemsOf({
        ...valid,
        overrides: [{ userId: '', startsAt: '2026-12-01T00:00', endsAt: '2026-12-02T00:00' }],
      }),
    ).toEqual(['override'])
  })
})

describe('moved', () => {
  it('moves a member within the order and keeps the ends in place', () => {
    expect(moved(['a', 'b', 'c'], 1, -1)).toEqual(['b', 'a', 'c'])
    expect(moved(['a', 'b', 'c'], 1, 1)).toEqual(['a', 'c', 'b'])
    expect(moved(['a', 'b', 'c'], 0, -1)).toEqual(['a', 'b', 'c'])
    expect(moved(['a', 'b', 'c'], 2, 1)).toEqual(['a', 'b', 'c'])
  })
})

describe('nextMorning', () => {
  it('is nine in the morning of the next day, across the end of a month', () => {
    expect(nextMorning(new Date(2026, 10, 30, 23, 30))).toBe('2026-12-01T09:00')
  })
})
