import { describe, expectTypeOf, it } from 'vitest'
import type { Mismatch } from '../contract'

describe('the check that a screen schema fits the API', () => {
  it('finds nothing when the schema reads exactly what the API sends', () => {
    expectTypeOf<
      Mismatch<{ id: string; note: string | null }, { id: string; note: string | null }>
    >().toBeNever()
  })

  it('names a property the API may send as null that the schema does not accept', () => {
    expectTypeOf<Mismatch<{ note: string | null }, { note: string }>>().toEqualTypeOf<{
      note: 'the API may send null'
    }>()
  })

  it('names a property the schema reads that the API does not send', () => {
    expectTypeOf<Mismatch<{ id: string }, { id: string; extra: number }>>().toEqualTypeOf<{
      notInTheApi: 'extra'
    }>()
  })

  it('names a value the API may send that the schema does not accept', () => {
    expectTypeOf<Mismatch<{ type: string }, { type: 'A' | 'B' }>>().toEqualTypeOf<{
      type: { api: string; schema: 'A' | 'B' }
    }>()
  })

  it('names an enum value the API added that the schema does not accept', () => {
    expectTypeOf<
      Mismatch<{ status: 'TODO' | 'DONE' | 'BLOCKED' }, { status: 'TODO' | 'DONE' }>
    >().toEqualTypeOf<{
      status: { api: 'TODO' | 'DONE' | 'BLOCKED'; schema: 'TODO' | 'DONE' }
    }>()
  })

  it('looks inside lists', () => {
    expectTypeOf<Mismatch<{ note: string | null }[], { note: string }[]>>().toEqualTypeOf<{
      note: 'the API may send null'
    }>()
  })

  it('lets the schema leave out what it does not need and accept more than the API sends', () => {
    expectTypeOf<Mismatch<{ id: string; name: string }, { id: string | null }>>().toBeNever()
  })
})
