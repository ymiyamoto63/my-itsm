import { describe, expect, it } from 'vitest'
import { logoProblem } from '../logo-file'

function file(type: string, bytes: number) {
  return new File([new Uint8Array(bytes)], 'logo', { type })
}

describe('logoProblem', () => {
  it('accepts an image up to 512 KB', () => {
    expect(logoProblem(file('image/png', 512 * 1024))).toBeNull()
    expect(logoProblem(file('image/webp', 1))).toBeNull()
  })

  it('rejects other kinds of files and larger images', () => {
    expect(logoProblem(file('image/svg+xml', 10))).toBe('type')
    expect(logoProblem(file('image/png', 512 * 1024 + 1))).toBe('size')
  })
})
