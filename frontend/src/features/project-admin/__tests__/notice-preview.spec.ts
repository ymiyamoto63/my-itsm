import { describe, expect, it } from 'vitest'
import { renderPreview, unknownPlaceholders } from '../notice-preview'

describe('customer notice preview', () => {
  it('fills placeholders once and leaves unknown ones empty', () => {
    expect(
      renderPreview('{{ key }} {{summary}} {{other}}', { key: 'IT-1', summary: '{{key}}' }),
    ).toBe('IT-1 {{key}} ')
    expect(renderPreview('{{Name}} $1', {})).toBe('{{Name}} $1')
  })

  it('names each placeholder the event does not offer once', () => {
    expect(
      unknownPlaceholders('{{status}} {{name}} {{comment}} {{status}}', ['name', 'key']),
    ).toEqual(['comment', 'status'])
    expect(unknownPlaceholders('{{name}}', ['name'])).toEqual([])
  })
})
