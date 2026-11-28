import { describe, expect, it } from 'vitest'
import { segmentsOf } from '../linkify'

describe('segmentsOf', () => {
  it('marks web addresses as links and keeps the rest as text', () => {
    expect(segmentsOf('手順:\nhttps://example.com/portal/IT/articles/1 を見てください。')).toEqual([
      { text: '手順:\n', link: false },
      { text: 'https://example.com/portal/IT/articles/1', link: true },
      { text: ' を見てください。', link: false },
    ])
  })

  it('leaves trailing punctuation out of a link', () => {
    expect(segmentsOf('http://example.com/a。')).toEqual([
      { text: 'http://example.com/a', link: true },
      { text: '。', link: false },
    ])
  })

  it('does not link other schemes', () => {
    expect(segmentsOf('javascript:alert(1) ftp://example.com')).toEqual([
      { text: 'javascript:alert(1) ftp://example.com', link: false },
    ])
  })
})
