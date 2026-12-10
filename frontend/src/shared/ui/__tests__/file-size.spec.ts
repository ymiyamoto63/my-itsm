import { describe, expect, it } from 'vitest'
import { formatSize } from '../file-size'

describe('formatSize', () => {
  it('uses the largest unit that keeps the number readable', () => {
    expect(formatSize(512)).toBe('512 B')
    expect(formatSize(1536)).toBe('1.5 KB')
    expect(formatSize(10 * 1024 * 1024)).toBe('10 MB')
  })
})
