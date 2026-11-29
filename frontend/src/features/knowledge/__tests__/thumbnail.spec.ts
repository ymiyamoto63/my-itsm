import { describe, expect, it } from 'vitest'
import { maxThumbnailBytes, thumbnailProblem } from '../thumbnail'

function file(type: string, size: number) {
  return new File([new Uint8Array(size)], 'picture', { type })
}

describe('thumbnailProblem', () => {
  it('accepts the images the server accepts, up to 2 MB', () => {
    for (const type of ['image/png', 'image/jpeg', 'image/gif', 'image/webp']) {
      expect(thumbnailProblem(file(type, maxThumbnailBytes))).toBeNull()
    }
  })

  it('rejects other kinds of files', () => {
    expect(thumbnailProblem(file('image/svg+xml', 10))).toBe('type')
    expect(thumbnailProblem(file('application/pdf', 10))).toBe('type')
  })

  it('rejects images over 2 MB', () => {
    expect(thumbnailProblem(file('image/png', maxThumbnailBytes + 1))).toBe('size')
  })
})
