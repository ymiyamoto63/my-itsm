import { describe, expect, it } from 'vitest'
import { passwordProblem } from '../account-setup'

describe('passwordProblem', () => {
  it('asks for at least ten characters, counting Japanese characters as one each', () => {
    expect(passwordProblem('123456789', '123456789')).toBe('tooShort')
    expect(passwordProblem('あいうえおかきくけこ', 'あいうえおかきくけこ')).toBeNull()
  })

  it('rejects passwords over 72 bytes, as the server does', () => {
    expect(passwordProblem('あ'.repeat(24), 'あ'.repeat(24))).toBeNull()
    expect(passwordProblem('あ'.repeat(24) + 'a', 'あ'.repeat(24) + 'a')).toBe('tooLong')
  })

  it('asks for the same password twice', () => {
    expect(passwordProblem('correct horse', 'correct horsf')).toBe('mismatch')
  })
})
